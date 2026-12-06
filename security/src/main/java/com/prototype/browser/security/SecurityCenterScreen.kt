package com.prototype.browser.security

import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme

@Composable
fun SecurityCenterScreen(
    uiState: SecurityCenterUiState,
    onRunCheckup: () -> Unit,
    onApplyFix: (String) -> Unit,
    onOpenVault: () -> Unit,
    onOpenPermissions: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val ringProgress by animateFloatAsState(
        targetValue = uiState.score / 100f,
        animationSpec = tween(durationMillis = 700, easing = PrototypeMotion.ease),
        label = "secScore",
    )
    val postureColor = when (uiState.posture) {
        SecurityPosture.PROTECTED -> colors.success
        SecurityPosture.NEEDS_ATTENTION -> colors.warning
        SecurityPosture.AT_RISK -> colors.danger
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrototypeIconButton(iconRes = PrototypeIcons.Back, contentDescription = "Back", onClick = onBack)
            Text(
                text = "Security Center",
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = colors.surface3
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                drawArc(
                                    color = postureColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * ringProgress,
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${uiState.score}",
                                    style = PrototypeTheme.typography.display.copy(fontFeatureSettings = "tnum"),
                                    color = colors.text1,
                                )
                                Text(
                                    text = "/ 100",
                                    style = PrototypeTheme.typography.caption,
                                    color = colors.text3,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.posture.label,
                            style = PrototypeTheme.typography.h2,
                            color = postureColor,
                        )
                        val checkedLabel = if (uiState.lastCheckedAt > 0L) {
                            "Last checked " + DateUtils.getRelativeTimeSpanString(
                                uiState.lastCheckedAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                                DateUtils.FORMAT_ABBREV_RELATIVE,
                            )
                        } else {
                            "Run a checkup to verify live protections"
                        }
                        Text(
                            text = checkedLabel,
                            style = PrototypeTheme.typography.subtitle,
                            color = colors.text2,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        PrototypeButton(
                            text = if (uiState.checking) "Checking protections…" else "Run security checkup",
                            enabled = !uiState.checking,
                            onClick = onRunCheckup,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrototypeCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenVault),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            PrototypeIcon(iconRes = PrototypeIcons.Lock, contentDescription = null, tint = colors.accent)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Passwords Vault", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Text(text = "Keystore encrypted", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                        }
                    }
                    PrototypeCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenPermissions),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            PrototypeIcon(iconRes = PrototypeIcons.Shield, contentDescription = null, tint = colors.success)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Permissions", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Text(text = "Camera, mic, location", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "PROTECTION CHECKLIST",
                    style = PrototypeTheme.typography.caption,
                    color = colors.text3,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            items(uiState.checks, key = { it.id }) { item ->
                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(PrototypeRadii.r12))
                                .background(if (item.passed) colors.successSoft else colors.dangerSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            PrototypeIcon(
                                iconRes = if (item.passed) PrototypeIcons.Check else PrototypeIcons.Shield,
                                contentDescription = null,
                                tint = if (item.passed) colors.success else colors.danger,
                                size = 18.dp,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.title, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Text(text = item.subtitle, style = PrototypeTheme.typography.subtitle, color = colors.text2)
                        }
                        if (!item.passed && item.fixLabel != null) {
                            Text(
                                text = item.fixLabel,
                                style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PrototypeRadii.pill))
                                    .background(colors.accentSoft)
                                    .clickable { onApplyFix(item.id) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "7-DAY LOCAL SECURITY LOG",
                        style = PrototypeTheme.typography.caption,
                        color = colors.text3,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Export",
                            style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            modifier = Modifier.clickable(onClick = onExportLogs),
                        )
                        Text(
                            text = "Clear",
                            style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.danger,
                            modifier = Modifier.clickable(onClick = onClearLogs),
                        )
                    }
                }
            }

            if (uiState.logs.isEmpty()) {
                item {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No blocked threats or security events in the last 7 days. Logs stay strictly on this device.",
                            style = PrototypeTheme.typography.subtitle,
                            color = colors.text2,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(uiState.logs.take(50), key = { it.id }) { log ->
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.category} · ${log.domain.ifBlank { "local" }}",
                                    style = PrototypeTheme.typography.bodyMedium,
                                    color = colors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = log.detail,
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
