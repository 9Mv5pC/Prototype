package com.prototype.browser.downloads

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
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
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.data.db.DownloadEntity

@Composable
fun DownloadsManagerScreen(
    downloads: List<DownloadEntity>,
    telemetry: Map<Long, ActiveTransferTelemetry>,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onOpen: (DownloadEntity) -> Unit,
    onShare: (DownloadEntity) -> Unit,
    onRename: (DownloadEntity, String) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var filter by remember { mutableStateOf("All") }
    var actionTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<DownloadEntity?>(null) }

    val filtered = remember(downloads, filter) {
        if (filter == "All") downloads else downloads.filter { it.mediaType.equals(filter, true) }
    }
    val active = filtered.filter { it.status != "DONE" }
    val completed = filtered.filter { it.status == "DONE" }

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
            Text(text = "Downloads", style = PrototypeTheme.typography.h2, color = colors.text1)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Video", "Audio", "Images", "ZIP").forEach { chip ->
                val on = chip == filter
                Text(
                    text = chip,
                    style = PrototypeTheme.typography.subtitle.copy(
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (on) colors.accent else colors.text2,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PrototypeRadii.pill))
                        .background(if (on) colors.accentSoft else colors.surface2)
                        .clickable { filter = chip }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (active.isNotEmpty()) {
                item {
                    Text(text = "ACTIVE", style = PrototypeTheme.typography.caption, color = colors.text3)
                }
                items(active, key = { it.id }) { item ->
                    val tel = telemetry[item.id]
                    val pct = if (item.totalBytes > 0L) (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f) else 0.1f
                    val subtitle = when (item.status) {
                        "PAUSED" -> "Paused"
                        "FAILED" -> "Failed · tap play to retry"
                        else -> {
                            val speedLabel = tel?.let { "${formatSizeLabel(it.bytesPerSecond)}/s" } ?: "Starting…"
                            val etaLabel = tel?.takeIf { it.etaSeconds > 0 }?.let { " · ETA ${it.etaSeconds}s" }.orEmpty()
                            "$speedLabel$etaLabel"
                        }
                    }

                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(PrototypeRadii.r12))
                                        .background(colors.surface2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PrototypeIcon(iconRes = iconForMediaType(item.mediaType), contentDescription = null, tint = colors.text2)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = PrototypeTheme.typography.bodyMedium,
                                        color = colors.text1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = PrototypeTheme.typography.subtitle.copy(fontFeatureSettings = "tnum"),
                                        color = colors.text2,
                                    )
                                }
                                PrototypeIconButton(
                                    iconRes = if (item.status == "ACTIVE") PrototypeIcons.Pause else PrototypeIcons.Play,
                                    contentDescription = if (item.status == "ACTIVE") "Pause" else "Resume",
                                    onClick = { if (item.status == "ACTIVE") onPause(item.id) else onResume(item.id) },
                                )
                                PrototypeIconButton(
                                    iconRes = PrototypeIcons.X,
                                    contentDescription = "Cancel",
                                    onClick = { onCancel(item.id) },
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.surface3),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .height(6.dp)
                                        .background(colors.accent),
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "COMPLETED",
                    style = PrototypeTheme.typography.caption,
                    color = colors.text3,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (completed.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PrototypeIcon(iconRes = PrototypeIcons.Dl, contentDescription = null, tint = colors.text3, size = 34.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "No downloads yet", style = PrototypeTheme.typography.h2, color = colors.text1)
                        }
                    }
                }
            } else {
                items(completed, key = { it.id }) { item ->
                    val dateLabel = DateUtils.getRelativeTimeSpanString(
                        item.createdAt,
                        System.currentTimeMillis(),
                        DateUtils.DAY_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE,
                    ).toString()

                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(item) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                                    .background(colors.surface2),
                                contentAlignment = Alignment.Center,
                            ) {
                                PrototypeIcon(iconRes = iconForMediaType(item.mediaType), contentDescription = null, tint = colors.text2)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.fileName,
                                    style = PrototypeTheme.typography.bodyMedium,
                                    color = colors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatSizeLabel(item.totalBytes)} · $dateLabel",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                )
                            }
                            PrototypeIconButton(
                                iconRes = PrototypeIcons.More,
                                contentDescription = "More actions",
                                onClick = { actionTarget = item },
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    actionTarget?.let { target ->
        Dialog(onDismissRequest = { actionTarget = null }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(text = target.fileName, style = PrototypeTheme.typography.h2, color = colors.text1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(10.dp))
                    DownloadActionRow(PrototypeIcons.File, "Open") { actionTarget = null; onOpen(target) }
                    DownloadActionRow(PrototypeIcons.Share, "Share") { actionTarget = null; onShare(target) }
                    DownloadActionRow(PrototypeIcons.File, "Rename") { actionTarget = null; renameTarget = target }
                    DownloadActionRow(PrototypeIcons.Trash, "Delete") { actionTarget = null; deleteTarget = target }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.fileName) }
        Dialog(onDismissRequest = { renameTarget = null }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Rename", style = PrototypeTheme.typography.h2, color = colors.text1)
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
                            value = newName,
                            onValueChange = { newName = it },
                            singleLine = true,
                            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(text = "Cancel", onClick = { renameTarget = null }, style = PrototypeButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                        PrototypeButton(
                            text = "Save",
                            enabled = newName.isNotBlank(),
                            onClick = { onRename(target, newName); renameTarget = null },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        Dialog(onDismissRequest = { deleteTarget = null }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Delete file?", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(text = "This removes ${target.fileName} from your downloads list.", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(text = "Cancel", onClick = { deleteTarget = null }, style = PrototypeButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                        PrototypeButton(text = "Delete", onClick = { onDelete(target.id); deleteTarget = null }, style = PrototypeButtonStyle.DANGER, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadActionRow(iconRes: Int, label: String, onClick: () -> Unit) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PrototypeRadii.r12))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PrototypeIcon(iconRes = iconRes, contentDescription = null, tint = colors.text2)
        Text(text = label, style = PrototypeTheme.typography.body, color = colors.text1)
    }
}

private fun iconForMediaType(type: String): Int = when {
    type.equals("Video", true) -> PrototypeIcons.Play
    type.equals("Audio", true) -> PrototypeIcons.Music
    type.equals("Images", true) -> PrototypeIcons.Img
    type.equals("ZIP", true) -> PrototypeIcons.Zip
    else -> PrototypeIcons.File
}
