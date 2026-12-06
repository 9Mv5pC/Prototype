package com.prototype.browser.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

data class FumuxSessionUiState(
    val id: Int,
    val number: Int,
    val pathDisplay: String = "~",
    val lines: List<TerminalLine> = emptyList(),
    val history: List<String> = emptyList(),
    val historyIndex: Int = 0,
    val inputText: String = "",
    val cursorPos: Int = 0,
    val isRunningCommand: Boolean = false,
)

data class FumuxUiState(
    val sessions: List<FumuxSessionUiState> = emptyList(),
    val activeIndex: Int = 0,
    val fontSizeSp: Int = 13,
    val ctrlActive: Boolean = false,
    val altActive: Boolean = false,
    val isSimulatedBackend: Boolean = true,
) {
    val activeSession: FumuxSessionUiState?
        get() = sessions.getOrNull(activeIndex)
}

@HiltViewModel
class FumuxViewModel @Inject constructor(
    private val backend: ShellBackend,
) : ViewModel() {

    private val sessionIdGen = AtomicInteger(1)
    private val localLineIdGen = AtomicLong(100_000L)
    private val runningJobs = ConcurrentHashMap<Int, Job>()

    private val _uiState = MutableStateFlow(FumuxUiState(isSimulatedBackend = backend.isSimulated))
    val uiState: StateFlow<FumuxUiState> = _uiState.asStateFlow()

    private val _closeScreenEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val closeScreenEvents: SharedFlow<Unit> = _closeScreenEvents.asSharedFlow()

    init {
        newSession()
    }

    fun selectSession(index: Int) {
        _uiState.update { state ->
            if (index in state.sessions.indices) state.copy(activeIndex = index) else state
        }
    }

    fun newSession() {
        val nextId = sessionIdGen.getAndIncrement()
        val info = backend.createSession(nextId)
        _uiState.update { state ->
            val nextNum = (state.sessions.maxOfOrNull { it.number } ?: 0) + 1
            val created = FumuxSessionUiState(
                id = nextId,
                number = nextNum,
                pathDisplay = info.pathDisplay,
                lines = info.initialLines,
            )
            val updated = state.sessions + created
            state.copy(
                sessions = updated,
                activeIndex = updated.lastIndex,
            )
        }
    }

    fun closeActiveSession() {
        val state = _uiState.value
        val active = state.activeSession ?: return
        if (state.sessions.size <= 1) {
            _closeScreenEvents.tryEmit(Unit)
            return
        }
        runningJobs.remove(active.id)?.cancel()
        backend.destroySession(active.id)
        _uiState.update { cur ->
            val remaining = cur.sessions.filterNot { it.id == active.id }
            val nextIdx = cur.activeIndex.coerceAtMost(remaining.lastIndex).coerceAtLeast(0)
            cur.copy(sessions = remaining, activeIndex = nextIdx)
        }
    }

    fun adjustFontSize(delta: Int) {
        _uiState.update { state ->
            state.copy(fontSizeSp = (state.fontSizeSp + delta).coerceIn(11, 18))
        }
    }

    fun updateInput(newText: String, newCursor: Int = newText.length) {
        val curState = _uiState.value
        val active = curState.activeSession ?: return

        // Intercept sticky CTRL single-key chords typed via soft keyboard (e.g. 'c', 'l')
        if (curState.ctrlActive && newText.length == active.inputText.length + 1) {
            val insertedChar = findInsertedChar(active.inputText, newText)
            if (insertedChar == 'c' || insertedChar == 'C') {
                ctrlC()
                return
            } else if (insertedChar == 'l' || insertedChar == 'L') {
                clearOutput()
                _uiState.update { it.copy(ctrlActive = false) }
                return
            }
        }

        val clampedCursor = newCursor.coerceIn(0, newText.length)
        updateActiveSession { s ->
            s.copy(inputText = newText, cursorPos = clampedCursor)
        }
        if (curState.ctrlActive || curState.altActive) {
            _uiState.update { it.copy(ctrlActive = false, altActive = false) }
        }
    }

    fun submitInput() {
        val session = _uiState.value.activeSession ?: return
        val rawLine = session.inputText
        val promptLine = buildPromptLine(session.pathDisplay, rawLine)
        val trimmed = rawLine.trim()

        updateActiveSession { s ->
            val newHist = if (trimmed.isNotEmpty()) s.history + trimmed else s.history
            s.copy(
                lines = appendWithScrollback(s.lines, promptLine),
                history = newHist,
                historyIndex = newHist.size,
                inputText = "",
                cursorPos = 0,
                isRunningCommand = trimmed.isNotEmpty(),
            )
        }
        _uiState.update { it.copy(ctrlActive = false, altActive = false) }

        if (trimmed.isEmpty()) {
            return
        }

        runningJobs[session.id]?.cancel()
        val job = viewModelScope.launch {
            try {
                backend.execute(
                    sessionId = session.id,
                    line = rawLine,
                    emit = { line ->
                        updateSessionById(session.id) { s ->
                            s.copy(lines = appendWithScrollback(s.lines, line))
                        }
                    },
                    onClear = {
                        updateSessionById(session.id) { s ->
                            s.copy(lines = emptyList())
                        }
                    },
                    onExit = {
                        _closeScreenEvents.tryEmit(Unit)
                    },
                    onPathChanged = { newPath ->
                        updateSessionById(session.id) { s ->
                            s.copy(pathDisplay = newPath)
                        }
                    },
                )
            } finally {
                updateSessionById(session.id) { s ->
                    s.copy(isRunningCommand = false)
                }
            }
        }
        runningJobs[session.id] = job
    }

    fun ctrlC() {
        val session = _uiState.value.activeSession ?: return
        backend.interrupt(session.id)
        runningJobs.remove(session.id)?.cancel()
        val line = buildPromptLine(session.pathDisplay, session.inputText + "^C")
        updateSessionById(session.id) { s ->
            s.copy(
                lines = appendWithScrollback(s.lines, line),
                inputText = "",
                cursorPos = 0,
                isRunningCommand = false,
            )
        }
        _uiState.update { it.copy(ctrlActive = false, altActive = false) }
    }

    fun navigateHistory(delta: Int) {
        updateActiveSession { s ->
            if (s.history.isEmpty()) return@updateActiveSession s
            val nextIdx = (s.historyIndex + delta).coerceIn(0, s.history.size)
            val text = s.history.getOrNull(nextIdx).orEmpty()
            s.copy(
                historyIndex = nextIdx,
                inputText = text,
                cursorPos = text.length,
            )
        }
    }

    fun pressTab() {
        val session = _uiState.value.activeSession ?: return
        when (val result = backend.tabComplete(session.id, session.inputText)) {
            is TabCompletionResult.ReplaceInput -> {
                updateSessionById(session.id) { s ->
                    s.copy(inputText = result.newInput, cursorPos = result.newInput.length)
                }
            }
            is TabCompletionResult.Candidates -> {
                val candLine = TerminalLine.text(
                    id = localLineIdGen.getAndIncrement(),
                    content = result.options.joinToString("  "),
                    role = TerminalColorRole.DIM,
                )
                updateSessionById(session.id) { s ->
                    s.copy(lines = appendWithScrollback(s.lines, candLine))
                }
            }
            TabCompletionResult.NoMatch -> Unit
        }
    }

    fun pressEsc() {
        updateActiveSession { s ->
            s.copy(inputText = "", cursorPos = 0)
        }
        _uiState.update { it.copy(ctrlActive = false, altActive = false) }
    }

    fun moveCursor(delta: Int) {
        updateActiveSession { s ->
            s.copy(cursorPos = (s.cursorPos + delta).coerceIn(0, s.inputText.length))
        }
    }

    fun insertSymbol(symbol: String) {
        updateActiveSession { s ->
            val pos = s.cursorPos.coerceIn(0, s.inputText.length)
            val updated = s.inputText.substring(0, pos) + symbol + s.inputText.substring(pos)
            s.copy(inputText = updated, cursorPos = pos + symbol.length)
        }
    }

    fun toggleCtrl() {
        _uiState.update { it.copy(ctrlActive = !it.ctrlActive) }
    }

    fun toggleAlt() {
        _uiState.update { it.copy(altActive = !it.altActive) }
    }

    fun clearOutput() {
        updateActiveSession { s -> s.copy(lines = emptyList()) }
    }

    fun pasteText(text: String) {
        if (text.isEmpty()) return
        val sanitized = text.replace("\r\n", "\n").replace("\n", " ")
        insertSymbol(sanitized)
    }

    fun getActiveOutputText(): String {
        val session = _uiState.value.activeSession ?: return ""
        return session.lines.joinToString("\n") { it.plainText() }
    }

    private fun buildPromptLine(pathDisplay: String, commandText: String): TerminalLine {
        return TerminalLine(
            id = localLineIdGen.getAndIncrement(),
            spans = listOf(
                TerminalSpan("user@fumux", TerminalColorRole.PROMPT_GREEN),
                TerminalSpan(":", TerminalColorRole.TEXT),
                TerminalSpan(pathDisplay, TerminalColorRole.PATH_BLUE),
                TerminalSpan("$ ", TerminalColorRole.TEXT),
                TerminalSpan(commandText, TerminalColorRole.TEXT),
            ),
        )
    }

    private fun updateActiveSession(transform: (FumuxSessionUiState) -> FumuxSessionUiState) {
        _uiState.update { state ->
            val idx = state.activeIndex
            if (idx !in state.sessions.indices) return@update state
            val copy = state.sessions.toMutableList()
            copy[idx] = transform(copy[idx])
            state.copy(sessions = copy)
        }
    }

    private fun updateSessionById(sessionId: Int, transform: (FumuxSessionUiState) -> FumuxSessionUiState) {
        _uiState.update { state ->
            val idx = state.sessions.indexOfFirst { it.id == sessionId }
            if (idx < 0) return@update state
            val copy = state.sessions.toMutableList()
            copy[idx] = transform(copy[idx])
            state.copy(sessions = copy)
        }
    }

    private fun appendWithScrollback(lines: List<TerminalLine>, newLine: TerminalLine): List<TerminalLine> {
        val updated = lines + newLine
        return if (updated.size > MAX_SCROLLBACK_LINES) {
            updated.takeLast(MAX_SCROLLBACK_LINES)
        } else {
            updated
        }
    }

    private fun findInsertedChar(oldText: String, newText: String): Char? {
        for (i in oldText.indices) {
            if (oldText[i] != newText[i]) return newText[i]
        }
        return newText.lastOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        runningJobs.values.forEach { it.cancel() }
        runningJobs.clear()
        _uiState.value.sessions.forEach { backend.destroySession(it.id) }
    }

    companion object {
        private const val MAX_SCROLLBACK_LINES = 1000
    }
}
