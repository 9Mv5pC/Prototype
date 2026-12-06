package com.prototype.browser.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSegmentedControl
import com.prototype.browser.core.ui.components.PrototypeSwitch
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode

@Composable
fun OnboardingScreen(
    themeMode: ThemeMode,
    accentIndex: Int,
    appLockEnabled: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (Int) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var step by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .size(width = if (idx == step) 20.dp else 8.dp, height = 8.dp)
                            .clip(RoundedCornerShape(PrototypeRadii.pill))
                            .background(if (idx == step) colors.accent else colors.surface3),
                    )
                }
            }
            PrototypeButton(
                text = "Skip",
                onClick = onComplete,
                style = PrototypeButtonStyle.SECONDARY,
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        when (step) {
            0 -> {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.successSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    PrototypeIcon(
                        iconRes = PrototypeIcons.Shield,
                        contentDescription = null,
                        tint = colors.success,
                        size = 34.dp,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Private by design",
                    style = PrototypeTheme.typography.display,
                    color = colors.text1,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Prototype blocks trackers locally, encrypts your database with Android Keystore, and never sends analytics or browsing history off your device.",
                    style = PrototypeTheme.typography.body,
                    color = colors.text2,
                    textAlign = TextAlign.Center,
                )
            }

            1 -> {
                Text(
                    text = "Make it yours",
                    style = PrototypeTheme.typography.display,
                    color = colors.text1,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Choose your theme and accent color. You can change this anytime in Settings.",
                    style = PrototypeTheme.typography.body,
                    color = colors.text2,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        PrototypeSegmentedControl(
                            options = listOf(
                                ThemeMode.LIGHT to "Light",
                                ThemeMode.DARK to "Dark",
                                ThemeMode.SYSTEM to "System",
                            ),
                            selected = themeMode,
                            onSelect = onSelectTheme,
                        )
                        AccentSwatchRow(
                            selectedIndex = accentIndex,
                            onSelect = onSelectAccent,
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = "Set up defaults",
                    style = PrototypeTheme.typography.display,
                    color = colors.text1,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Optional system integration and local lock. Nothing is enabled without your choice.",
                    style = PrototypeTheme.typography.body,
                    color = colors.text2,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        PrototypeButton(
                            text = "Make default browser",
                            onClick = onRequestDefaultBrowser,
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "App Lock", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                                Text(
                                    text = "Require biometrics or device PIN to open Prototype",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                )
                            }
                            PrototypeSwitch(checked = appLockEnabled, onCheckedChange = onToggleAppLock)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step > 0) {
                PrototypeButton(
                    text = "Back",
                    onClick = { step-- },
                    style = PrototypeButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
            }
            PrototypeButton(
                text = if (step < 2) "Next" else "Get started",
                onClick = {
                    if (step < 2) step++ else onComplete()
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
