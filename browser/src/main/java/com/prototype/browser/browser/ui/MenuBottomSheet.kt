package com.prototype.browser.browser.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSegmentedControl
import com.prototype.browser.core.ui.theme.AccentSwatches
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import kotlin.math.roundToInt

enum class MenuAction {
    DOWNLOAD_ANYTHING,
    NEW_TAB,
    NEW_INCOGNITO_TAB,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    FUMUX,
    SETTINGS,
    SHARE,
    FIRE_BUTTON,
}

private data class MenuTile(
    @DrawableRes val icon: Int,
    val label: String,
    val action: MenuAction,
    val highlighted: Boolean = false,
    val isFire: Boolean = false,
)

private val MENU_TILES = listOf(
    MenuTile(PrototypeIcons.Dl, "Download Anything", MenuAction.DOWNLOAD_ANYTHING, highlighted = true),
    MenuTile(PrototypeIcons.Plus, "New tab", MenuAction.NEW_TAB),
    MenuTile(PrototypeIcons.Mask, "New incognito tab", MenuAction.NEW_INCOGNITO_TAB),
    MenuTile(PrototypeIcons.Mark, "Bookmarks", MenuAction.BOOKMARKS),
    MenuTile(PrototypeIcons.Hist, "History", MenuAction.HISTORY),
    MenuTile(PrototypeIcons.Dl, "Downloads", MenuAction.DOWNLOADS),
    MenuTile(PrototypeIcons.Term, "Fumux", MenuAction.FUMUX),
    MenuTile(PrototypeIcons.Gear, "Settings", MenuAction.SETTINGS),
    MenuTile(PrototypeIcons.Share, "Share", MenuAction.SHARE),
    MenuTile(PrototypeIcons.Flame, "Fire Button", MenuAction.FIRE_BUTTON, isFire = true),
)

@Composable
fun MenuBottomSheet(
    visible: Boolean,
    themeMode: ThemeMode,
    accentIndex: Int,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (Int) -> Unit,
    onAction: (MenuAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var dragY by remember(visible) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(PrototypeMotion.durationMs)),
        exit = fadeOut(tween(PrototypeMotion.durationMs)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x73080C14))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { it },
                exit = slideOutVertically(tween(PrototypeMotion.durationMs)) { it },
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, dragY.roundToInt()) }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, delta ->
                                    dragY = (dragY + delta).coerceAtLeast(0f)
                                },
                                onDragEnd = {
                                    if (dragY > 150f) {
                                        onDismiss()
                                    } else {
                                        dragY = 0f
                                    }
                                },
                                onDragCancel = { dragY = 0f },
                            )
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(topStart = PrototypeRadii.r28, topEnd = PrototypeRadii.r28),
                    color = colors.surface1.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, colors.border),
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        // Drag handle (.hdl)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 14.dp)
                                .size(width = 40.dp, height = 5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.borderStrong),
                        )

                        // 4-column grid (.mg)
                        val rows = MENU_TILES.chunked(4)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        val bg = when {
                                            item.highlighted -> colors.accentSoft
                                            item.isFire -> colors.dangerSoft
                                            else -> Color.Transparent
                                        }
                                        val fg = when {
                                            item.highlighted -> colors.accent
                                            item.isFire -> colors.danger
                                            else -> colors.text1
                                        }
                                        val iconTint = when {
                                            item.highlighted -> colors.accent
                                            item.isFire -> colors.danger
                                            else -> colors.text2
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 76.dp)
                                                .clip(RoundedCornerShape(PrototypeRadii.r16))
                                                .background(bg)
                                                .clickable(role = Role.Button) { onAction(item.action) }
                                                .padding(horizontal = 4.dp, vertical = 12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            PrototypeIcon(
                                                iconRes = item.icon,
                                                contentDescription = item.label,
                                                tint = iconTint,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = item.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (item.highlighted) FontWeight.SemiBold else FontWeight.Normal,
                                                color = fg,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 14.sp,
                                            )
                                        }
                                    }
                                    repeat(4 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        PrototypeSegmentedControl(
                            options = listOf(
                                ThemeMode.LIGHT to "Light",
                                ThemeMode.DARK to "Dark",
                                ThemeMode.SYSTEM to "System",
                            ),
                            selected = themeMode,
                            onSelect = onSelectTheme,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        AccentSwatchRow(
                            selectedIndex = accentIndex,
                            onSelect = onSelectAccent,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AccentSwatchRow(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        AccentSwatches.forEachIndexed { index, swatch ->
            val swatchColor = if (colors.isDark) swatch.darkColor else swatch.lightColor
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .then(
                        if (selected) {
                            Modifier
                                .border(2.dp, swatchColor, CircleShape)
                                .padding(3.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clip(CircleShape)
                    .background(swatchColor)
                    .clickable(role = Role.RadioButton) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    PrototypeIcon(
                        iconRes = PrototypeIcons.Check,
                        contentDescription = "${swatch.name} selected",
                        tint = Color.White,
                        size = 18.dp,
                    )
                }
            }
        }
    }
}
