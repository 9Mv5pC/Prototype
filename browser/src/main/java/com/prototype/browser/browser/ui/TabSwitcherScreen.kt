package com.prototype.browser.browser.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSegmentedControl
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TabSwitcherScreen(
    normalTabs: List<BrowserTabState>,
    incognitoTabs: List<BrowserTabState>,
    isIncognitoSelected: Boolean,
    activeNormalId: String?,
    activeIncognitoId: String?,
    showIncognitoBanner: Boolean,
    hasUndoAvailable: Boolean,
    onDismissIncognitoBanner: () -> Unit,
    onSelectMode: (Boolean) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAllTabs: (Boolean) -> Unit,
    onCloseOtherTabs: (String, Boolean) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onShareTab: (BrowserTabState) -> Unit,
    onReorderTabs: (Boolean, Int, Int) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onUndoClose: () -> Unit,
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val columns = if (config.screenWidthDp >= 600) 3 else 2

    val visibleTabs = if (isIncognitoSelected) incognitoTabs else normalTabs
    val activeTabId = if (isIncognitoSelected) activeIncognitoId else activeNormalId
    val gridState = rememberLazyGridState()
    var showOverflow by remember { mutableStateOf(false) }
    var showCloseAllConfirm by remember { mutableStateOf(false) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedX by remember { mutableFloatStateOf(0f) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isIncognitoSelected, activeTabId) {
        val idx = visibleTabs.indexOfFirst { it.tabId == activeTabId }
        if (idx >= 0) {
            gridState.scrollToItem(idx)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky header (.hd2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrototypeIconButton(
                    iconRes = PrototypeIcons.Back,
                    contentDescription = "Close tab switcher",
                    onClick = onBack,
                )
                Text(
                    text = if (isIncognitoSelected) "Incognito · ${visibleTabs.size}" else "Tabs · ${visibleTabs.size}",
                    style = PrototypeTheme.typography.h2,
                    color = colors.text1,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    PrototypeIconButton(
                        iconRes = PrototypeIcons.More,
                        contentDescription = "Tab options",
                        onClick = { showOverflow = true },
                    )
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false },
                        containerColor = colors.surface1,
                    ) {
                        val activeTab = visibleTabs.firstOrNull { it.tabId == activeTabId } ?: visibleTabs.firstOrNull()
                        if (activeTab != null) {
                            DropdownMenuItem(
                                text = { Text("Duplicate tab", color = colors.text1) },
                                onClick = {
                                    showOverflow = false
                                    onDuplicateTab(activeTab.tabId)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share tab link", color = colors.text1) },
                                onClick = {
                                    showOverflow = false
                                    onShareTab(activeTab)
                                },
                            )
                            if (visibleTabs.size > 1) {
                                DropdownMenuItem(
                                    text = { Text("Close other tabs", color = colors.text1) },
                                    onClick = {
                                        showOverflow = false
                                        onCloseOtherTabs(activeTab.tabId, isIncognitoSelected)
                                    },
                                )
                            }
                        }
                        if (visibleTabs.isNotEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isIncognitoSelected) "Close all incognito tabs" else "Close all tabs",
                                        color = colors.danger,
                                    )
                                },
                                onClick = {
                                    showOverflow = false
                                    showCloseAllConfirm = true
                                },
                            )
                        }
                    }
                }
            }

            // Normal | Incognito segmented control
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                PrototypeSegmentedControl(
                    options = listOf(false to "Normal", true to "Incognito"),
                    selected = isIncognitoSelected,
                    onSelect = onSelectMode,
                )
            }

            if (isIncognitoSelected && showIncognitoBanner) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(PrototypeRadii.r16),
                    color = Color(0xFF1E252E),
                    border = BorderStroke(1.dp, Color(0x22FFFFFF)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrototypeIcon(
                            iconRes = PrototypeIcons.Mask,
                            contentDescription = null,
                            tint = Color(0xFFE8ECF2),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Incognito tabs leave no history, snapshots, or persistent site data when closed.",
                            style = PrototypeTheme.typography.subtitle,
                            color = Color(0xFFA3ADBA),
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeIconButton(
                            iconRes = PrototypeIcons.X,
                            contentDescription = "Dismiss",
                            tint = Color(0xFFA3ADBA),
                            onClick = onDismissIncognitoBanner,
                        )
                    }
                }
            }

            if (visibleTabs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PrototypeIcon(
                            iconRes = if (isIncognitoSelected) PrototypeIcons.Mask else PrototypeIcons.Tabs,
                            contentDescription = null,
                            tint = colors.text3,
                            size = 36.dp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isIncognitoSelected) "No incognito tabs" else "No open tabs",
                            style = PrototypeTheme.typography.h2,
                            color = colors.text1,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap New tab to start browsing",
                            style = PrototypeTheme.typography.subtitle,
                            color = colors.text2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(visibleTabs, key = { _, tab -> tab.tabId }) { index, tab ->
                        val isActive = tab.tabId == activeTabId
                        val swipeOffsetX = remember(tab.tabId) { Animatable(0f) }
                        val swipeOffsetY = remember(tab.tabId) { Animatable(0f) }
                        val isDragging = draggingIndex == index

                        val sharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null && isActive) {
                            with(sharedTransitionScope) {
                                Modifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "tab-${tab.tabId}"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = { _, _ ->
                                        tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)
                                    },
                                )
                            }
                        } else {
                            Modifier
                        }

                        TabCardItem(
                            tab = tab,
                            isActive = isActive,
                            isIncognito = isIncognitoSelected,
                            isDragging = isDragging,
                            onClick = { onSelectTab(tab.tabId) },
                            onClose = { onCloseTab(tab.tabId) },
                            modifier = sharedMod
                                .zIndex(if (isDragging) 10f else 0f)
                                .offset {
                                    if (isDragging) {
                                        IntOffset(dragAccumulatedX.roundToInt(), dragAccumulatedY.roundToInt())
                                    } else {
                                        IntOffset(swipeOffsetX.value.roundToInt(), swipeOffsetY.value.roundToInt())
                                    }
                                }
                                .alpha(
                                    (1f - (abs(swipeOffsetX.value) + abs(-swipeOffsetY.value.coerceAtMost(0f))) / 450f)
                                        .coerceIn(0.25f, 1f),
                                )
                                .pointerInput(tab.tabId, index, visibleTabs.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingIndex = index
                                            dragAccumulatedX = 0f
                                            dragAccumulatedY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumulatedX += dragAmount.x
                                            dragAccumulatedY += dragAmount.y
                                            val threshold = 140f
                                            val targetDelta = when {
                                                dragAccumulatedX > threshold -> 1
                                                dragAccumulatedX < -threshold -> -1
                                                dragAccumulatedY > threshold -> columns
                                                dragAccumulatedY < -threshold -> -columns
                                                else -> 0
                                            }
                                            if (targetDelta != 0) {
                                                val dest = (draggingIndex + targetDelta).coerceIn(0, visibleTabs.lastIndex)
                                                if (dest != draggingIndex) {
                                                    onReorderTabs(isIncognitoSelected, draggingIndex, dest)
                                                    draggingIndex = dest
                                                    dragAccumulatedX = 0f
                                                    dragAccumulatedY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draggingIndex = -1
                                            dragAccumulatedX = 0f
                                            dragAccumulatedY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIndex = -1
                                            dragAccumulatedX = 0f
                                            dragAccumulatedY = 0f
                                        },
                                    )
                                }
                                .pointerInput(tab.tabId) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            scope.launch {
                                                swipeOffsetX.snapTo(swipeOffsetX.value + dragAmount.x)
                                                swipeOffsetY.snapTo((swipeOffsetY.value + dragAmount.y).coerceAtMost(40f))
                                            }
                                        },
                                        onDragEnd = {
                                            scope.launch {
                                                if (abs(swipeOffsetX.value) > 160f || swipeOffsetY.value < -150f) {
                                                    swipeOffsetX.animateTo(
                                                        if (swipeOffsetX.value >= 0) 600f else -600f,
                                                        tween(180),
                                                    )
                                                    onCloseTab(tab.tabId)
                                                } else {
                                                    swipeOffsetX.animateTo(0f, tween(200))
                                                    swipeOffsetY.animateTo(0f, tween(200))
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                swipeOffsetX.animateTo(0f, tween(200))
                                                swipeOffsetY.animateTo(0f, tween(200))
                                            }
                                        },
                                    )
                                },
                        )
                    }
                }
            }
        }

        // Undo snackbar (~5s)
        if (hasUndoAvailable) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 20.dp, end = 20.dp, bottom = 92.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(PrototypeRadii.pill),
                color = colors.text1,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Tab closed",
                        style = PrototypeTheme.typography.body,
                        color = colors.bg,
                    )
                    Text(
                        text = "Undo",
                        style = PrototypeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(PrototypeRadii.pill))
                            .clickable(onClick = onUndoClose)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Sticky bottom action bar (.bar)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.bg.copy(alpha = 0.92f))
                .border(BorderStroke(1.dp, colors.border))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrototypeButton(
                text = "New tab",
                onClick = { onNewTab(false) },
                style = PrototypeButtonStyle.PRIMARY,
                modifier = Modifier.weight(1f),
            )
            PrototypeButton(
                text = "Incognito",
                onClick = { onNewTab(true) },
                style = PrototypeButtonStyle.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showCloseAllConfirm) {
        Dialog(onDismissRequest = { showCloseAllConfirm = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = if (isIncognitoSelected) "Close all incognito tabs?" else "Close all tabs?",
                        style = PrototypeTheme.typography.h2,
                        color = colors.text1,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You can undo closing normal tabs from the snackbar.",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Cancel",
                            onClick = { showCloseAllConfirm = false },
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "Close all",
                            onClick = {
                                showCloseAllConfirm = false
                                onCloseAllTabs(isIncognitoSelected)
                            },
                            style = PrototypeButtonStyle.DANGER,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCardItem(
    tab: BrowserTabState,
    isActive: Boolean,
    isIncognito: Boolean,
    isDragging: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val cardBg = if (isIncognito) Color(0xFF1E252E) else colors.surface1
    val cardText = if (isIncognito) Color(0xFFE8ECF2) else colors.text1
    val thumbBg = if (isIncognito) Color(0xFF28313C) else colors.surface2
    val borderColor = if (isActive) colors.accent else colors.border
    val borderWidth = if (isActive) 2.dp else 1.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(if (isDragging) 1.03f else 1f),
        shape = RoundedCornerShape(PrototypeRadii.r20),
        color = cardBg,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isDragging) 12.dp else 2.dp,
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(PrototypeRadii.r12))
                        .background(thumbBg),
                ) {
                    val bmp = tab.snapshot
                    if (bmp != null && !isIncognito) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = tab.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val lineColor = if (isIncognito) Color(0x33FFFFFF) else colors.surface3
                            Box(Modifier.fillMaxWidth(0.5f).height(8.dp).clip(RoundedCornerShape(6.dp)).background(lineColor))
                            Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(6.dp)).background(lineColor))
                            Box(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(RoundedCornerShape(6.dp)).background(lineColor))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 36.dp),
                ) {
                    PrototypeIcon(
                        iconRes = if (isIncognito) PrototypeIcons.Mask else PrototypeIcons.Globe,
                        contentDescription = null,
                        tint = cardText,
                        size = 18.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.title,
                        style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = cardText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PrototypeIconButton(
                iconRes = PrototypeIcons.X,
                contentDescription = "Close tab ${tab.title}",
                tint = cardText,
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 2.dp),
            )
        }
    }
}
