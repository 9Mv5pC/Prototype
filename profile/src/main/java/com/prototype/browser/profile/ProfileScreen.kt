package com.prototype.browser.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.AccentSwatches
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.security.SecurityPosture

private val PRESET_STATUSES = listOf("Focus", "Working", "Studying", "Traveling", "Off")

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onSaveName: (String) -> Boolean,
    onSaveStatus: (String) -> Unit,
    onSelectAvatarColor: (Int) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onRemoveAvatarPhoto: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onApplyQuickFix: (String) -> Unit,
    onExportProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
    onAppLockShortcut: () -> Unit,
    onRequireAuthForEdit: ((() -> Unit) -> Unit),
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(uiState.profile.displayName) { mutableStateOf(uiState.profile.displayName) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var draftStatus by remember(uiState.profile.statusText) { mutableStateOf(uiState.profile.statusText) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val swatch = AccentSwatches.getOrElse(uiState.profile.avatarColorIndex) { AccentSwatches.first() }
    val avatarColor = if (colors.isDark) swatch.darkColor else swatch.lightColor
    val avatarBmp = remember(uiState.profile.avatarPhotoPath) {
        uiState.profile.avatarPhotoPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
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
            Text(text = "Profile", style = PrototypeTheme.typography.h2, color = colors.text1)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Local-only privacy banner
            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrototypeIcon(iconRes = PrototypeIcons.Lock, contentDescription = null, tint = colors.success)
                    Text(
                        text = "Everything stays on this device — no cloud account or sync required.",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                    )
                }
            }

            // Avatar & Name card
            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(avatarColor, Color(0xFF6B8BB8)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarBmp != null) {
                            Image(
                                bitmap = avatarBmp.asImageBitmap(),
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val liveInitials = if (editingName) ProfileViewModel.computeInitials(draftName) else uiState.initials
                            Text(
                                text = liveInitials,
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrototypeButton(
                            text = "Choose photo",
                            onClick = { onRequireAuthForEdit(onPickAvatarPhoto) },
                            style = PrototypeButtonStyle.SECONDARY,
                        )
                        if (avatarBmp != null) {
                            PrototypeButton(
                                text = "Remove",
                                onClick = { onRequireAuthForEdit(onRemoveAvatarPhoto) },
                                style = PrototypeButtonStyle.DANGER,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentSwatches.forEachIndexed { idx, sw ->
                            val swColor = if (colors.isDark) sw.darkColor else sw.lightColor
                            val selected = idx == uiState.profile.avatarColorIndex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .then(if (selected) Modifier.border(2.dp, swColor, CircleShape).padding(3.dp) else Modifier)
                                    .clip(CircleShape)
                                    .background(swColor)
                                    .clickable { onRequireAuthForEdit { onSelectAvatarColor(idx) } },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    if (editingName) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface2)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = draftName,
                                onValueChange = {
                                    draftName = it
                                    nameError = null
                                },
                                singleLine = true,
                                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        nameError?.let { err ->
                            Text(text = err, style = PrototypeTheme.typography.subtitle, color = colors.danger)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PrototypeButton(
                                text = "Cancel",
                                onClick = {
                                    draftName = uiState.profile.displayName
                                    nameError = null
                                    editingName = false
                                },
                                style = PrototypeButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            PrototypeButton(
                                text = "Save",
                                onClick = {
                                    val t = draftName.trim()
                                    if (t.isEmpty() || t.length > 40) {
                                        nameError = "Name must be 1–40 characters"
                                    } else {
                                        onSaveName(t)
                                        editingName = false
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Text(
                            text = uiState.profile.displayName,
                            style = PrototypeTheme.typography.h1,
                            color = colors.text1,
                        )
                        if (uiState.profile.statusText.isNotBlank()) {
                            Text(text = uiState.profile.statusText, style = PrototypeTheme.typography.subtitle, color = colors.text2)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        PrototypeButton(
                            text = "Edit name",
                            onClick = { onRequireAuthForEdit { editingName = true } },
                            style = PrototypeButtonStyle.SECONDARY,
                        )
                    }
                }
            }

            // Status line card
            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "STATUS LINE", style = PrototypeTheme.typography.caption, color = colors.text3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PRESET_STATUSES.forEach { preset ->
                            val value = if (preset == "Off") "" else preset
                            val active = uiState.profile.statusText == value
                            Text(
                                text = preset,
                                style = PrototypeTheme.typography.subtitle,
                                color = if (active) colors.accent else colors.text2,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PrototypeRadii.pill))
                                    .background(if (active) colors.accentSoft else colors.surface2)
                                    .clickable {
                                        onRequireAuthForEdit {
                                            draftStatus = value
                                            onSaveStatus(value)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface2)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draftStatus.isEmpty()) {
                                Text(text = "Custom status (max 60 chars)", style = PrototypeTheme.typography.subtitle, color = colors.text3)
                            }
                            BasicTextField(
                                value = draftStatus,
                                onValueChange = { if (it.length <= 60) draftStatus = it },
                                singleLine = true,
                                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        PrototypeButton(
                            text = "Set",
                            onClick = { onRequireAuthForEdit { onSaveStatus(draftStatus) } },
                            style = PrototypeButtonStyle.SECONDARY,
                        )
                    }
                }
            }

            // Live security status card
            val postureColor = when (uiState.securityPosture) {
                SecurityPosture.PROTECTED -> colors.success
                SecurityPosture.NEEDS_ATTENTION -> colors.warning
                SecurityPosture.AT_RISK -> colors.danger
            }
            PrototypeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSecurityCenter),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(text = "Security status", style = PrototypeTheme.typography.h2, color = colors.text1)
                            Text(
                                text = "${uiState.securityPosture.label} · ${uiState.securityScore}/100",
                                style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                color = postureColor,
                            )
                        }
                        PrototypeIcon(iconRes = PrototypeIcons.Chev, contentDescription = "Open Security Center", tint = colors.text3)
                    }
                    uiState.topIssues.forEach { issue ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = "• ${issue.title}", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                            issue.fixLabel?.let { fix ->
                                Text(
                                    text = fix,
                                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                    modifier = Modifier.clickable { onApplyQuickFix(issue.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Profile data controls
            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    ProfileActionRow("App Lock", if (uiState.appLockEnabled) "Enabled" else "Off", onAppLockShortcut)
                    ProfileActionRow("Export my profile data", "Encrypted file", onExportProfile)
                    ProfileActionRow("Delete profile data", "Reset local name, status, and photo", { showDeleteConfirm = true }, isDanger = true)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        Dialog(onDismissRequest = { showDeleteConfirm = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Delete profile data?", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(text = "Resets your local profile name, status, and photo.", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(text = "Cancel", onClick = { showDeleteConfirm = false }, style = PrototypeButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                        PrototypeButton(
                            text = "Delete",
                            onClick = { showDeleteConfirm = false; onDeleteProfile() },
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
private fun ProfileActionRow(title: String, subtitle: String, onClick: () -> Unit, isDanger: Boolean = false) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PrototypeRadii.r12))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = PrototypeTheme.typography.bodyMedium, color = if (isDanger) colors.danger else colors.text1)
            Text(text = subtitle, style = PrototypeTheme.typography.subtitle, color = colors.text2)
        }
        PrototypeIcon(iconRes = PrototypeIcons.Chev, contentDescription = null, tint = colors.text3)
    }
}
