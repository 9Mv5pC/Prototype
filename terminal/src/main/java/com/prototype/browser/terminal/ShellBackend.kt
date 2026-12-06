package com.prototype.browser.terminal

enum class TerminalColorRole {
    TEXT,
    PROMPT_GREEN,
    PATH_BLUE,
    ERROR,
    WARN,
    DIM,
}

data class TerminalSpan(
    val text: String,
    val colorRole: TerminalColorRole = TerminalColorRole.TEXT,
    val bold: Boolean = false,
)

data class TerminalLine(
    val id: Long,
    val spans: List<TerminalSpan>,
) {
    fun plainText(): String = spans.joinToString(separator = "") { it.text }

    companion object {
        fun text(id: Long, content: String, role: TerminalColorRole = TerminalColorRole.TEXT): TerminalLine {
            return TerminalLine(id = id, spans = listOf(TerminalSpan(content, role)))
        }
    }
}

sealed interface TabCompletionResult {
    data class ReplaceInput(val newInput: String) : TabCompletionResult
    data class Candidates(val options: List<String>) : TabCompletionResult
    data object NoMatch : TabCompletionResult
}

data class ShellSessionInfo(
    val sessionId: Int,
    val pathDisplay: String,
    val initialLines: List<TerminalLine>,
)

interface ShellBackend {
    val backendLabel: String
    val isSimulated: Boolean

    fun createSession(sessionId: Int): ShellSessionInfo

    suspend fun execute(
        sessionId: Int,
        line: String,
        emit: suspend (TerminalLine) -> Unit,
        onClear: () -> Unit,
        onExit: () -> Unit,
        onPathChanged: (String) -> Unit,
    )

    fun interrupt(sessionId: Int)

    fun tabComplete(sessionId: Int, input: String): TabCompletionResult

    fun currentPathDisplay(sessionId: Int): String

    fun destroySession(sessionId: Int)
}
