package com.prototype.browser.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSegmentedControl
import com.prototype.browser.core.ui.components.PrototypeSwitch
import com.prototype.browser.core.ui.components.SkeletonBox
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme

@Composable
fun DownloadAnythingScreen(
    uiState: DownloadAnythingUiState,
    activeDownloadsCount: Int,
    onUrlChange: (String) -> Unit,
    onClear: () -> Unit,
    onAnalyze: () -> Unit,
    onSelectSegment: (DownloadSegment) -> Unit,
    onSelectVideo: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onImageFormatFilter: (String) -> Unit,
    onToggleImage: (String) -> Unit,
    onSelectAllImages: () -> Unit,
    onToggleGroup: (MediaKind, Boolean) -> Unit,
    onUpdateTemplate: (String) -> Unit,
    onUpdateZipName: (String) -> Unit,
    onPackAsZipChange: (Boolean) -> Unit,
    onResetCustomize: () -> Unit,
    onStartDownload: () -> Unit,
    onAcceptNotice: () -> Unit,
    onDismissNotice: () -> Unit,
    onConfirmRisky: () -> Unit,
    onDismissRisky: () -> Unit,
    onOpenDownloadsManager: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val clipboard = LocalClipboardManager.current
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val selected = uiState.selectedItems
    val totalBytes = selected.sumOf { it.sizeBytes }
    val sizeText = if (totalBytes > 0L) formatSizeLabel(totalBytes) else "Unknown size"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header (.hd2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrototypeIconButton(iconRes = PrototypeIcons.Back, contentDescription = "Back", onClick = onBack)
                Text(
                    text = "Download Anything",
                    style = PrototypeTheme.typography.h2,
                    color = colors.text1,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    PrototypeIconButton(
                        iconRes = PrototypeIcons.Dl,
                        contentDescription = "Downloads",
                        onClick = onOpenDownloadsManager,
                    )
                    if (activeDownloadsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = activeDownloadsCount.toString(),
                                style = PrototypeTheme.typography.caption,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 110.dp),
            ) {
                // Input card
                PrototypeCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface2)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            if (uiState.urlInput.isEmpty()) {
                                Text(
                                    text = "Paste a video, audio, image or page link",
                                    style = PrototypeTheme.typography.body,
                                    color = colors.text3,
                                )
                            }
                            BasicTextField(
                                value = uiState.urlInput,
                                onValueChange = onUrlChange,
                                maxLines = 2,
                                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        val hostChip = uiState.urlInput.trim()
                            .substringAfter("://", "")
                            .substringBefore('/')
                            .takeIf { it.contains('.') }
                        if (hostChip != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PrototypeRadii.pill))
                                    .background(colors.accentSoft)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PrototypeIcon(iconRes = PrototypeIcons.Globe, contentDescription = null, tint = colors.accent, size = 16.dp)
                                Text(
                                    text = hostChip,
                                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrototypeButton(
                                text = "Paste",
                                onClick = {
                                    val clipText = clipboard.getText()?.text.orEmpty()
                                    if (clipText.isNotBlank()) onUrlChange(clipText)
                                },
                                style = PrototypeButtonStyle.SECONDARY,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                            )
                            PrototypeButton(
                                text = "Clear",
                                onClick = onClear,
                                style = PrototypeButtonStyle.SECONDARY,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                            )
                            PrototypeButton(
                                text = "Analyze",
                                onClick = onAnalyze,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.analyzing) {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SkeletonBox(modifier = Modifier.size(96.dp, 64.dp), cornerRadius = PrototypeRadii.r12)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
                                SkeletonBox(modifier = Modifier.fillMaxWidth(0.6f).height(12.dp))
                            }
                        }
                    }
                } else if (uiState.error != null) {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = uiState.error,
                            style = PrototypeTheme.typography.body,
                            color = colors.danger,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else if (uiState.bundle != null) {
                    val bundle = uiState.bundle
                    if (bundle.drmDetected) {
                        PrototypeCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            Text(
                                text = "DRM-protected stream markers detected. Protected streams cannot be saved.",
                                style = PrototypeTheme.typography.subtitle,
                                color = colors.warning,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }

                    // Preview card (.pv)
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp, 64.dp)
                                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                                    .background(Brush.linearGradient(listOf(Color(0xFF3B5B8C), Color(0xFF6C94C9)))),
                                contentAlignment = Alignment.Center,
                            ) {
                                PrototypeIcon(iconRes = PrototypeIcons.Play, contentDescription = null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bundle.pageTitle,
                                    style = PrototypeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.text1,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${bundle.host} · ${bundle.items.size} items found",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    PrototypeSegmentedControl(
                        options = listOf(
                            DownloadSegment.Video to "Video",
                            DownloadSegment.Audio to "Audio",
                            DownloadSegment.Images to "Images",
                            DownloadSegment.Everything to "Everything",
                        ),
                        selected = uiState.selectedSegment,
                        onSelect = onSelectSegment,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    when (uiState.selectedSegment) {
                        DownloadSegment.Video -> {
                            val videos = bundle.items.filter { it.kind == MediaKind.VIDEO }
                            if (videos.isEmpty()) {
                                EmptySegmentNotice("No video streams found on this URL")
                            } else {
                                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                                    videos.forEach { v ->
                                        MediaRadioRow(
                                            selected = v.id == uiState.selectedVideoId,
                                            title = v.qualityLabel,
                                            badge = v.formatLabel,
                                            size = formatSizeLabel(v.sizeBytes),
                                            onClick = { onSelectVideo(v.id) },
                                        )
                                    }
                                }
                            }
                        }

                        DownloadSegment.Audio -> {
                            val audios = bundle.items.filter { it.kind == MediaKind.AUDIO }
                            if (audios.isEmpty()) {
                                EmptySegmentNotice("No audio streams found on this URL")
                            } else {
                                PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                                    audios.forEach { a ->
                                        MediaRadioRow(
                                            selected = a.id == uiState.selectedAudioId,
                                            title = a.title,
                                            badge = a.formatLabel,
                                            size = formatSizeLabel(a.sizeBytes),
                                            onClick = { onSelectAudio(a.id) },
                                        )
                                    }
                                }
                            }
                        }

                        DownloadSegment.Images -> {
                            val allImgs = bundle.items.filter { it.kind == MediaKind.IMAGE }
                            val visibleImgs = allImgs.filter {
                                uiState.imageFormatFilter == "All" || it.formatLabel.equals(uiState.imageFormatFilter, true)
                            }
                            if (allImgs.isEmpty()) {
                                EmptySegmentNotice("No images found on this URL")
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf("All", "JPG", "PNG", "WebP").forEach { fmt ->
                                        val on = fmt == uiState.imageFormatFilter
                                        Text(
                                            text = fmt,
                                            style = PrototypeTheme.typography.subtitle.copy(
                                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (on) colors.accent else colors.text2,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(PrototypeRadii.pill))
                                                .background(if (on) colors.accentSoft else colors.surface2)
                                                .clickable { onImageFormatFilter(fmt) }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                    Text(
                                        text = "Select all",
                                        style = PrototypeTheme.typography.subtitle,
                                        color = colors.text2,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PrototypeRadii.pill))
                                            .background(colors.surface2)
                                            .clickable(onClick = onSelectAllImages)
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                visibleImgs.chunked(3).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEachIndexed { colIdx, img ->
                                            val isSel = img.id in uiState.selectedImageIds
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(
                                                                Color(0xFF4A73A8 + colIdx * 0x101000L),
                                                                Color(0xFF2E496B),
                                                            ),
                                                        ),
                                                    )
                                                    .then(
                                                        if (isSel) Modifier.border(3.dp, colors.accent, RoundedCornerShape(PrototypeRadii.r12))
                                                        else Modifier,
                                                    )
                                                    .clickable { onToggleImage(img.id) }
                                                    .padding(8.dp),
                                                contentAlignment = Alignment.BottomStart,
                                            ) {
                                                Text(
                                                    text = img.formatLabel,
                                                    style = PrototypeTheme.typography.caption,
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                                Text(
                                    text = "${uiState.selectedImageIds.size} selected",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                )
                            }
                        }

                        DownloadSegment.Everything -> {
                            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                                MediaKind.entries.forEach { kind ->
                                    val groupItems = bundle.items.filter { it.kind == kind }
                                    if (groupItems.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onToggleGroup(kind, kind !in uiState.selectedGroups) }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Checkbox(
                                                checked = kind in uiState.selectedGroups,
                                                onCheckedChange = { onToggleGroup(kind, it) },
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = kind.groupLabel, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                                                Text(
                                                    text = "${groupItems.size} items · ${groupItems.first().title}",
                                                    style = PrototypeTheme.typography.subtitle,
                                                    color = colors.text2,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    PrototypeButton(
                        text = "Customize download",
                        onClick = { showCustomizeDialog = true },
                        style = PrototypeButtonStyle.SECONDARY,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Sticky bottom download bar (.bar)
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = colors.bg.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, colors.border),
        ) {
            val count = selected.size
            val zipSuffix = if (uiState.settings.zipByDefault && count > 1) " · ZIP" else ""
            PrototypeButton(
                text = "Download ($count ${if (count == 1) "item" else "items"} · $sizeText)$zipSuffix",
                enabled = uiState.bundle != null && count > 0,
                onClick = onStartDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    }

    if (showCustomizeDialog) {
        val sample = selected.firstOrNull()
        val previewName = FilenameTemplateEngine.render(
            template = uiState.filenameTemplate,
            title = sample?.title ?: uiState.bundle?.pageTitle ?: "file",
            quality = sample?.qualityLabel ?: "Original",
            ext = sample?.formatLabel ?: "mp4",
        )
        Dialog(onDismissRequest = { showCustomizeDialog = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "Customize download", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(text = "FILE NAME TEMPLATE", style = PrototypeTheme.typography.caption, color = colors.text3)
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
                            value = uiState.filenameTemplate,
                            onValueChange = onUpdateTemplate,
                            singleLine = true,
                            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(text = previewName, style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Text(text = "Save to: Downloads/Prototype", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Pack as ZIP", style = PrototypeTheme.typography.body, color = colors.text1)
                        PrototypeSwitch(checked = uiState.settings.zipByDefault, onCheckedChange = onPackAsZipChange)
                    }
                    if (uiState.settings.zipByDefault) {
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
                                value = uiState.zipName,
                                onValueChange = onUpdateZipName,
                                singleLine = true,
                                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Reset",
                            onClick = onResetCustomize,
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "Done",
                            onClick = { showCustomizeDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (uiState.showResponsibilityNotice) {
        Dialog(onDismissRequest = onDismissNotice) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Before you download", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(
                        text = "You are responsible for ensuring you have the right or permission to save content from this site. Prototype never bypasses DRM or access controls.",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Cancel",
                            onClick = onDismissNotice,
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "I understand",
                            onClick = onAcceptNotice,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    uiState.pendingRiskPrompt?.let { (assessment, _) ->
        Dialog(onDismissRequest = onDismissRisky) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Download security warning", style = PrototypeTheme.typography.h2, color = colors.danger)
                    Text(
                        text = "${assessment.sanitizedFileName}: ${assessment.reason}",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Cancel",
                            onClick = onDismissRisky,
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "Download anyway",
                            onClick = onConfirmRisky,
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
private fun EmptySegmentNotice(text: String) {
    val colors = PrototypeTheme.colors
    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
        Text(text = text, style = PrototypeTheme.typography.subtitle, color = colors.text2, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun MediaRadioRow(
    selected: Boolean,
    title: String,
    badge: String,
    size: String,
    onClick: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(if (selected) 6.dp else 2.dp, if (selected) colors.accent else colors.borderStrong, CircleShape),
        )
        Text(
            text = title,
            style = PrototypeTheme.typography.body,
            color = colors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = badge,
            style = PrototypeTheme.typography.caption,
            color = colors.text2,
            modifier = Modifier
                .clip(RoundedCornerShape(PrototypeRadii.pill))
                .background(colors.surface2)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Text(
            text = size,
            style = PrototypeTheme.typography.subtitle.copy(fontFeatureSettings = "tnum"),
            color = colors.text2,
        )
    }
}

internal fun formatSizeLabel(bytes: Long): String {
    if (bytes <= 0L) return "Unknown"
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        mb >= 1000 -> String.format("%.1f GB", mb / 1000.0)
        mb >= 10 -> "${mb.toInt()} MB"
        mb >= 0.1 -> String.format("%.1f MB", mb)
        else -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
