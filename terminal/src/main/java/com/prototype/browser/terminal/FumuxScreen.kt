package com.prototype.browser.terminal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.FumuxColors
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeSizes
import kotlinx.coroutines.delay

@Composable
fun FumuxScreen(
    uiState: FumuxUiState,
    onSelectSession: (Int) -> Unit,
    onNewSession: () -> Unit,
    onCloseSession: () -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onUpdateInput: (String, Int) -> Unit,
    onSubmitInput: () -> Unit,
    onCtrlC: () -> Unit,
    onHistory: (Int) -> Unit,
    onTab: () -> Unit,
    onEsc: () -> Unit,
    onMoveCursor: (Int) -> Unit,
    onInsertSymbol: (String) -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onClearOutput: () -> Unit,
    onPaste: (String) -> Unit,
    onCopyToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSession = uiState.activeSession
    val clipboard = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }
    val outputScroll = rememberScrollState()
    var cursorVisible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(530)
            cursorVisible = !cursorVisible
        }
    }

    // Auto-scroll to bottom on output change or active input change
    LaunchedEffect(
        activeSession?.id,
        activeSession?.lines?.size,
        activeSession?.inputText,
    ) {
        outputScroll.animateScrollTo(outputScroll.maxValue)
    }

    LaunchedEffect(activeSession?.id) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FumuxColors.bg)
            .imePadding(),
    ) {
        // 1. Always-dark top bar (.tbar): Back, "Fumux", Session tabs, +, X
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FumuxColors.bg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(PrototypeSizes.minTouch)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Back,
                    contentDescription = "Back",
                    tint = FumuxColors.text,
                    size = 20.dp,
                )
            }
            Text(
                text = "Fumux",
                color = FumuxColors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 2.dp, end = 8.dp),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.sessions.forEachIndexed { idx, ses ->
                    val selected = idx == uiState.activeIndex
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(PrototypeRadii.r8))
                            .clickable { onSelectSession(idx) },
                        shape = RoundedCornerShape(PrototypeRadii.r8),
                        color = if (selected) FumuxColors.surface else Color.Transparent,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) FumuxColors.pathBlue.copy(alpha = 0.5f) else FumuxColors.border,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Session ${ses.number}",
                                color = if (selected) FumuxColors.text else FumuxColors.dim,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(PrototypeSizes.minTouch)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .clickable(onClick = onNewSession),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Plus,
                    contentDescription = "New session",
                    tint = FumuxColors.text,
                    size = 18.dp,
                )
            }
            Box(
                modifier = Modifier
                    .size(PrototypeSizes.minTouch)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .clickable(onClick = onCloseSession),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.X,
                    contentDescription = "Close session",
                    tint = FumuxColors.text,
                    size = 18.dp,
                )
            }
        }

        // 2. Toolbar row (.tools): A-, A+, Copy, Paste, Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = FumuxColors.border)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FumuxToolChip("A-") { onAdjustFontSize(-1) }
            FumuxToolChip("A+") { onAdjustFontSize(1) }
            FumuxToolChip("Copy") {
                val text = activeSession?.lines?.joinToString("\n") { it.plainText() }.orEmpty()
                if (text.isNotEmpty()) {
                    clipboard.setText(AnnotatedString(text))
                    onCopyToast("Copied terminal output")
                } else {
                    onCopyToast("Terminal output is empty")
                }
            }
            FumuxToolChip("Paste") {
                val pasted = clipboard.getText()?.text.orEmpty()
                if (pasted.isNotEmpty()) {
                    onPaste(pasted)
                } else {
                    onCopyToast("Clipboard empty")
                }
            }
            FumuxToolChip("Clear") { onClearOutput() }
        }

        // 3. Monospace output area (#tout) + hidden BasicTextField input
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    runCatching { focusRequester.requestFocus() }
                },
        ) {
            val fontSize = uiState.fontSizeSp.sp
            val lineHeight = (uiState.fontSizeSp * 1.5f).sp
            val monoStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = fontSize,
                lineHeight = lineHeight,
                color = FumuxColors.text,
            )

            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(outputScroll)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    activeSession?.lines?.forEach { line ->
                        Text(
                            text = line.toAnnotatedString(),
                            style = monoStyle,
                        )
                    }

                    // Active command line + blinking block cursor (#tin)
                    if (activeSession != null) {
                        val before = activeSession.inputText.take(activeSession.cursorPos)
                        val atCursor = activeSession.inputText.getOrNull(activeSession.cursorPos)?.toString() ?: " "
                        val after = if (activeSession.cursorPos < activeSession.inputText.length) {
                            activeSession.inputText.substring(activeSession.cursorPos + 1)
                        } else {
                            ""
                        }

                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = FumuxColors.promptGreen)) {
                                    append("user@fumux")
                                }
                                append(":")
                                withStyle(SpanStyle(color = FumuxColors.pathBlue)) {
                                    append(activeSession.pathDisplay)
                                }
                                append("$ ")
                                append(before)
                                withStyle(
                                    SpanStyle(
                                        background = if (cursorVisible) FumuxColors.promptGreen else Color.Transparent,
                                        color = if (cursorVisible) FumuxColors.bg else FumuxColors.text,
                                    ),
                                ) {
                                    append(atCursor)
                                }
                                append(after)
                            },
                            style = monoStyle,
                        )
                    }
                }
            }

            // Soft/hardware keyboard input receiver
            val inputText = activeSession?.inputText.orEmpty()
            val cursorPos = (activeSession?.cursorPos ?: 0).coerceIn(0, inputText.length)
            BasicTextField(
                value = TextFieldValue(
                    text = inputText,
                    selection = TextRange(cursorPos),
                ),
                onValueChange = { value ->
                    onUpdateInput(value.text, value.selection.start)
                },
                modifier = Modifier
                    .size(1.dp)
                    .alpha(0f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            event.isCtrlPressed && event.key == Key.C -> {
                                onCtrlC()
                                true
                            }
                            event.isCtrlPressed && event.key == Key.L -> {
                                onClearOutput()
                                true
                            }
                            event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                                onSubmitInput()
                                true
                            }
                            event.key == Key.DirectionUp -> {
                                onHistory(-1)
                                true
                            }
                            event.key == Key.DirectionDown -> {
                                onHistory(1)
                                true
                            }
                            event.key == Key.Tab -> {
                                onTab()
                                true
                            }
                            event.key == Key.Escape -> {
                                onEsc()
                                true
                            }
                            else -> false
                        }
                    },
                singleLine = true,
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(
                    onSend = { onSubmitInput() },
                    onDone = { onSubmitInput() },
                ),
            )
        }

        // 4. Extra-keys row (.xk): ESC TAB CTRL ALT ← ↑ ↓ → - / |
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(FumuxColors.bg)
                .border(width = 1.dp, color = FumuxColors.border)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FumuxExtraKey("ESC", active = false) { onEsc() }
            FumuxExtraKey("TAB", active = false) { onTab() }
            FumuxExtraKey("CTRL", active = uiState.ctrlActive) { onToggleCtrl() }
            FumuxExtraKey("ALT", active = uiState.altActive) { onToggleAlt() }
            FumuxExtraKey("←", active = false) { onMoveCursor(-1) }
            FumuxExtraKey("↑", active = false) { onHistory(-1) }
            FumuxExtraKey("↓", active = false) { onHistory(1) }
            FumuxExtraKey("→", active = false) { onMoveCursor(1) }
            FumuxExtraKey("-", active = false) { onInsertSymbol("-") }
            FumuxExtraKey("/", active = false) { onInsertSymbol("/") }
            FumuxExtraKey("|", active = false) { onInsertSymbol("|") }
        }

        // 5. Honest footer banner (.fnote)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(FumuxColors.bg)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (uiState.isSimulatedBackend) {
                    "Commands are simulated · Real PTY backend deferred"
                } else {
                    "Local PTY shell session"
                },
                color = FumuxColors.dim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FumuxToolChip(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(PrototypeRadii.r8))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(PrototypeRadii.r8),
        color = FumuxColors.surface,
        border = BorderStroke(1.dp, FumuxColors.border),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = FumuxColors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun FumuxExtraKey(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = PrototypeSizes.minTouch)
            .clip(RoundedCornerShape(PrototypeRadii.r8))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(PrototypeRadii.r8),
        color = if (active) FumuxColors.pathBlue.copy(alpha = 0.24f) else FumuxColors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) FumuxColors.pathBlue else FumuxColors.border,
        ),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (active) FumuxColors.pathBlue else FumuxColors.text,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun TerminalLine.toAnnotatedString(): AnnotatedString {
    return buildAnnotatedString {
        spans.forEach { span ->
            val color = when (span.colorRole) {
                TerminalColorRole.TEXT -> FumuxColors.text
                TerminalColorRole.PROMPT_GREEN -> FumuxColors.promptGreen
                TerminalColorRole.PATH_BLUE -> FumuxColors.pathBlue
                TerminalColorRole.ERROR -> FumuxColors.error
                TerminalColorRole.WARN -> FumuxColors.warn
                TerminalColorRole.DIM -> FumuxColors.dim
            }
            withStyle(
                SpanStyle(
                    color = color,
                    fontWeight = if (span.bold) FontWeight.Bold else FontWeight.Normal,
                ),
            ) {
                append(span.text)
            }
        }
    }
}
