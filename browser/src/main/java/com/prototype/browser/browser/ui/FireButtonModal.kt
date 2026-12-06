package com.prototype.browser.browser.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.privacy.FireClearSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FireButtonModal(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirmBurn: (FireClearSelection) -> Unit,
) {
    if (!visible) return
    val colors = PrototypeTheme.colors
    var tabs by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf(true) }
    var cookies by remember { mutableStateOf(true) }
    var siteData by remember { mutableStateOf(true) }
    var downloadsList by remember { mutableStateOf(true) }
    var burning by remember { mutableStateOf(false) }

    val anySelected = tabs || history || cookies || siteData || downloadsList

    Dialog(
        onDismissRequest = { if (!burning) onDismiss() },
    ) {
        Surface(
            shape = RoundedCornerShape(PrototypeRadii.r24),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (burning) {
                val scale = remember { Animatable(0.6f) }
                val riseY = remember { Animatable(8f) }
                val alpha = remember { Animatable(0f) }

                LaunchedEffect(Unit) {
                    launch { scale.animateTo(1.5f, tween(900)) }
                    launch { riseY.animateTo(-14f, tween(900)) }
                    launch {
                        alpha.animateTo(1f, tween(360))
                        alpha.animateTo(0f, tween(540))
                    }
                    delay(900)
                    onConfirmBurn(
                        FireClearSelection(
                            clearTabs = tabs,
                            clearHistory = history,
                            clearCookies = cookies,
                            clearSiteData = siteData,
                            clearDownloadsList = downloadsList,
                        ),
                    )
                }

                Column(
                    modifier = Modifier.padding(vertical = 44.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.dangerSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        PrototypeIcon(
                            iconRes = PrototypeIcons.Flame,
                            contentDescription = null,
                            tint = colors.danger,
                            size = 30.dp,
                            modifier = Modifier
                                .scale(scale.value)
                                .offset(y = riseY.value.dp)
                                .alpha(alpha.value),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Burning…", style = PrototypeTheme.typography.h2, color = colors.text1)
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.dangerSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        PrototypeIcon(
                            iconRes = PrototypeIcons.Flame,
                            contentDescription = null,
                            tint = colors.danger,
                            size = 30.dp,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Clear all browsing data?",
                        style = PrototypeTheme.typography.h2,
                        color = colors.text1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Closes all tabs and clears history, cookies and site data.",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    FireCheckRow("Tabs", tabs) { tabs = it }
                    FireCheckRow("History", history) { history = it }
                    FireCheckRow("Cookies", cookies) { cookies = it }
                    FireCheckRow("Site data", siteData) { siteData = it }
                    FireCheckRow("Downloads list", downloadsList) { downloadsList = it }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Cancel",
                            onClick = onDismiss,
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "Burn",
                            enabled = anySelected,
                            onClick = { burning = true },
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
private fun FireCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = colors.accent),
        )
        Text(text = label, style = PrototypeTheme.typography.body, color = colors.text1)
    }
}
