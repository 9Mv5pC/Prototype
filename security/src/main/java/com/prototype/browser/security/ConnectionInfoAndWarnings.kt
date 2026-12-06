package com.prototype.browser.security

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSwitch
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.privacy.DomainUtils

@Composable
fun ConnectionInfoSheet(
    visible: Boolean,
    url: String,
    isSecure: Boolean,
    issuer: String,
    validFrom: String,
    validUntil: String,
    isSiteAllowlisted: Boolean,
    onToggleAllowlist: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val colors = PrototypeTheme.colors
    val host = DomainUtils.extractHost(url).orEmpty()
    val regDomain = DomainUtils.registrableDomain(host)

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
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = PrototypeRadii.r28, topEnd = PrototypeRadii.r28),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 40.dp, height = 5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.borderStrong),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(PrototypeRadii.r12))
                            .background(if (isSecure) colors.successSoft else colors.dangerSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        PrototypeIcon(
                            iconRes = if (isSecure) PrototypeIcons.Lock else PrototypeIcons.Shield,
                            contentDescription = null,
                            tint = if (isSecure) colors.success else colors.danger,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSecure) "Connection is secure" else "Connection is not secure",
                            style = PrototypeTheme.typography.h2,
                            color = colors.text1,
                        )
                        val annotatedHost = buildAnnotatedString {
                            val prefixEnd = host.length - regDomain.length
                            if (prefixEnd > 0 && host.endsWith(regDomain)) {
                                withStyle(SpanStyle(color = colors.text3)) { append(host.substring(0, prefixEnd)) }
                                withStyle(SpanStyle(color = colors.text1, fontWeight = FontWeight.SemiBold)) { append(regDomain) }
                            } else {
                                withStyle(SpanStyle(color = colors.text1, fontWeight = FontWeight.SemiBold)) { append(host) }
                            }
                        }
                        Text(text = annotatedHost, style = PrototypeTheme.typography.subtitle)
                    }
                }

                if (isSecure) {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = "Certificate details", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            if (issuer.isNotBlank()) {
                                Text(text = "Issued by: $issuer", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                            }
                            if (validFrom.isNotBlank() && validUntil.isNotBlank()) {
                                Text(text = "Valid: $validFrom – $validUntil", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Information sent over HTTP is unencrypted and can be viewed or modified in transit.",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.danger,
                    )
                }

                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Tracker protection for this site", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Text(
                                text = if (isSiteAllowlisted) "Paused for $regDomain" else "Blocking trackers on $regDomain",
                                style = PrototypeTheme.typography.subtitle,
                                color = colors.text2,
                            )
                        }
                        PrototypeSwitch(
                            checked = !isSiteAllowlisted,
                            onCheckedChange = { enabled -> onToggleAllowlist(!enabled) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SafeBrowsingWarningScreen(
    title: String,
    url: String,
    reason: String,
    allowBypass: Boolean,
    onBackToSafety: () -> Unit,
    onProceedAnyway: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var showDetails by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PrototypeCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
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
                        iconRes = PrototypeIcons.Shield,
                        contentDescription = null,
                        tint = colors.danger,
                        size = 30.dp,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = title, style = PrototypeTheme.typography.h1, color = colors.danger)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = reason, style = PrototypeTheme.typography.body, color = colors.text2)
                Spacer(modifier = Modifier.height(20.dp))

                PrototypeButton(
                    text = "Back to safety",
                    onClick = onBackToSafety,
                    style = PrototypeButtonStyle.PRIMARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (showDetails) "Hide details" else "Details",
                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text2,
                    modifier = Modifier
                        .clickable { showDetails = !showDetails }
                        .padding(8.dp),
                )
                if (showDetails) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "URL: $url", style = PrototypeTheme.typography.subtitle, color = colors.text3)
                    if (allowBypass) {
                        Spacer(modifier = Modifier.height(10.dp))
                        PrototypeButton(
                            text = "Visit anyway (unsafe)",
                            onClick = onProceedAnyway,
                            style = PrototypeButtonStyle.DANGER,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
