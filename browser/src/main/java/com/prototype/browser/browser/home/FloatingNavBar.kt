package com.prototype.browser.browser.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeSizes
import com.prototype.browser.core.ui.theme.PrototypeTheme
import kotlinx.coroutines.delay

@Composable
fun FloatingNavBar(
    visible: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isOnHome: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var badgeBump by remember { mutableStateOf(false) }
    LaunchedEffect(tabCount) {
        badgeBump = true
        delay(160)
        badgeBump = false
    }
    val badgeScale by animateFloatAsState(
        targetValue = if (badgeBump) 1.18f else 1f,
        animationSpec = tween(PrototypeMotion.fastMs, easing = PrototypeMotion.ease),
        label = "badgeBump",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(PrototypeMotion.slowMs)) + slideInVertically { it },
        exit = fadeOut(tween(PrototypeMotion.slowMs)) + slideOutVertically { it },
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PrototypeSizes.navMargin, vertical = 16.dp)
                .height(PrototypeSizes.navHeight),
            shape = RoundedCornerShape(PrototypeRadii.r32),
            color = colors.surface1.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = if (colors.isDark) 8.dp else 12.dp,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val itemWidth = maxWidth / 5f
                val indicatorOffset by animateDpAsState(
                    targetValue = if (isOnHome) itemWidth * 2f else 0.dp,
                    animationSpec = tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease),
                    label = "navIndicator",
                )
                val indicatorAlpha by animateFloatAsState(
                    targetValue = if (isOnHome) 1f else 0f,
                    animationSpec = tween(PrototypeMotion.durationMs),
                    label = "navIndicatorAlpha",
                )

                // Animated active indicator (.ind)
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp, vertical = 8.dp)
                        .alpha(indicatorAlpha)
                        .clip(RoundedCornerShape(PrototypeRadii.pill))
                        .background(colors.accentSoft),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    NavButton(
                        iconRes = PrototypeIcons.Back,
                        contentDescription = "Back",
                        enabled = canGoBack,
                        active = false,
                        onClick = onBack,
                        modifier = Modifier.weight(1f),
                    )
                    NavButton(
                        iconRes = PrototypeIcons.Fwd,
                        contentDescription = "Forward",
                        enabled = canGoForward,
                        active = false,
                        onClick = onForward,
                        modifier = Modifier.weight(1f),
                    )
                    NavButton(
                        iconRes = PrototypeIcons.Home,
                        contentDescription = "Home",
                        enabled = true,
                        active = isOnHome,
                        onClick = onHome,
                        modifier = Modifier.weight(1f),
                    )
                    // Tabs with live count badge (.cnt)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Button, onClick = onTabs),
                        contentAlignment = Alignment.Center,
                    ) {
                        PrototypeIcon(
                            iconRes = PrototypeIcons.Tabs,
                            contentDescription = "Tabs",
                            tint = colors.text2,
                        )
                        val countLabel = if (tabCount > 99) "99+" else tabCount.toString()
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp, start = 20.dp)
                                .scale(badgeScale)
                                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.accent)
                                .padding(horizontal = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = countLabel,
                                color = colors.onAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 14.sp,
                            )
                        }
                    }
                    NavButton(
                        iconRes = PrototypeIcons.Menu,
                        contentDescription = "Menu",
                        enabled = true,
                        active = false,
                        onClick = onMenu,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    Box(
        modifier = modifier
            .fillMaxHeight()
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PrototypeIcon(
            iconRes = iconRes,
            contentDescription = contentDescription,
            tint = if (active) colors.accent else colors.text2,
        )
    }
}
