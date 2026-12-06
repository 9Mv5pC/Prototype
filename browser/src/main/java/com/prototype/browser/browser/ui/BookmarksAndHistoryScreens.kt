package com.prototype.browser.browser.ui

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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.prototype.browser.data.db.BookmarkEntity
import com.prototype.browser.data.db.HistoryEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, folder: String) -> Unit,
    onEditBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onExportHtml: () -> Unit,
    onImportHtml: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var showOverflow by remember { mutableStateOf(false) }

    val folders = remember(bookmarks) {
        listOf("All") + bookmarks.map { it.folder.ifBlank { "Bookmarks" } }.distinct().sorted()
    }
    val filtered = remember(bookmarks, searchQuery, selectedFolder) {
        bookmarks.filter { bm ->
            val matchesFolder = selectedFolder == "All" || bm.folder == selectedFolder
            val matchesQuery = searchQuery.isBlank() ||
                bm.title.contains(searchQuery, ignoreCase = true) ||
                bm.url.contains(searchQuery, ignoreCase = true)
            matchesFolder && matchesQuery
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
            Text(
                text = "Bookmarks",
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
            PrototypeIconButton(
                iconRes = PrototypeIcons.Plus,
                contentDescription = "Add bookmark",
                onClick = { showAddDialog = true },
            )
            Box {
                PrototypeIconButton(
                    iconRes = PrototypeIcons.More,
                    contentDescription = "More options",
                    onClick = { showOverflow = true },
                )
                DropdownMenu(
                    expanded = showOverflow,
                    onDismissRequest = { showOverflow = false },
                    containerColor = colors.surface1,
                ) {
                    DropdownMenuItem(
                        text = { Text("Export bookmarks (HTML)", color = colors.text1) },
                        onClick = {
                            showOverflow = false
                            onExportHtml()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Import bookmarks (HTML)", color = colors.text1) },
                        onClick = {
                            showOverflow = false
                            onImportHtml()
                        },
                    )
                }
            }
        }

        SearchInputField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "Search bookmarks",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            folders.forEach { folder ->
                val active = folder == selectedFolder
                Text(
                    text = folder,
                    style = PrototypeTheme.typography.subtitle.copy(
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (active) colors.accent else colors.text2,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PrototypeRadii.pill))
                        .background(if (active) colors.accentSoft else colors.surface2)
                        .clickable { selectedFolder = folder }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrototypeIcon(
                        iconRes = PrototypeIcons.Mark,
                        contentDescription = null,
                        tint = colors.text3,
                        size = 34.dp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "No bookmarks yet", style = PrototypeTheme.typography.h2, color = colors.text1)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }
                items(filtered, key = { it.id }) { bm ->
                    PrototypeCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(bm.url) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                                    .background(colors.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                PrototypeIcon(
                                    iconRes = PrototypeIcons.Mark,
                                    contentDescription = null,
                                    tint = colors.accent,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bm.title,
                                    style = PrototypeTheme.typography.bodyMedium,
                                    color = colors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${bm.folder} · ${bm.url}",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PrototypeIconButton(
                                iconRes = PrototypeIcons.More,
                                contentDescription = "Edit bookmark",
                                onClick = { editingBookmark = bm },
                            )
                            PrototypeIconButton(
                                iconRes = PrototypeIcons.Trash,
                                contentDescription = "Delete bookmark",
                                tint = colors.danger,
                                onClick = { onDeleteBookmark(bm.id) },
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showAddDialog) {
        BookmarkEditDialog(
            initialTitle = "",
            initialUrl = "",
            initialFolder = "Bookmarks",
            titleLabel = "Add bookmark",
            onDismiss = { showAddDialog = false },
            onSave = { title, url, folder ->
                onAddBookmark(title, url, folder)
                showAddDialog = false
            },
        )
    }

    editingBookmark?.let { target ->
        BookmarkEditDialog(
            initialTitle = target.title,
            initialUrl = target.url,
            initialFolder = target.folder,
            titleLabel = "Edit bookmark",
            onDismiss = { editingBookmark = null },
            onSave = { title, url, folder ->
                onEditBookmark(target.copy(title = title, url = url, folder = folder))
                editingBookmark = null
            },
        )
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntryEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearRange: (sinceMillis: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var showClearMenu by remember { mutableStateOf(false) }

    val filtered = remember(history, searchQuery) {
        if (searchQuery.isBlank()) {
            history
        } else {
            history.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.url.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val grouped = remember(filtered) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val yesterday = today.minusDays(1)
        filtered.groupBy { entry ->
            val date = Instant.ofEpochMilli(entry.visitedAt).atZone(zone).toLocalDate()
            when (date) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> "Older"
            }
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
            Text(
                text = "History",
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
            Box {
                PrototypeIconButton(
                    iconRes = PrototypeIcons.Trash,
                    contentDescription = "Clear history",
                    tint = colors.danger,
                    onClick = { showClearMenu = true },
                )
                DropdownMenu(
                    expanded = showClearMenu,
                    onDismissRequest = { showClearMenu = false },
                    containerColor = colors.surface1,
                ) {
                    val now = System.currentTimeMillis()
                    DropdownMenuItem(
                        text = { Text("Last hour", color = colors.text1) },
                        onClick = {
                            showClearMenu = false
                            onClearRange(now - 3_600_000L)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Last 24 hours", color = colors.text1) },
                        onClick = {
                            showClearMenu = false
                            onClearRange(now - 86_400_000L)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("All time", color = colors.danger) },
                        onClick = {
                            showClearMenu = false
                            onClearRange(0L)
                        },
                    )
                }
            }
        }

        SearchInputField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "Search history",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrototypeIcon(
                        iconRes = PrototypeIcons.Hist,
                        contentDescription = null,
                        tint = colors.text3,
                        size = 34.dp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "No browsing history", style = PrototypeTheme.typography.h2, color = colors.text1)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Today", "Yesterday", "Older").forEach { section ->
                    val itemsForDay = grouped[section].orEmpty()
                    if (itemsForDay.isNotEmpty()) {
                        item(key = "hdr-$section") {
                            Text(
                                text = section.uppercase(),
                                style = PrototypeTheme.typography.caption,
                                color = colors.text3,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(itemsForDay, key = { it.id }) { entry ->
                            val timeLabel = DateUtils.getRelativeTimeSpanString(
                                entry.visitedAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                                DateUtils.FORMAT_ABBREV_RELATIVE,
                            ).toString()

                            PrototypeCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenUrl(entry.url) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(PrototypeRadii.r12))
                                            .background(colors.surface2),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        PrototypeIcon(
                                            iconRes = PrototypeIcons.Globe,
                                            contentDescription = null,
                                            tint = colors.text2,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title.ifBlank { entry.url },
                                            style = PrototypeTheme.typography.bodyMedium,
                                            color = colors.text1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$timeLabel · ${entry.url}",
                                            style = PrototypeTheme.typography.subtitle,
                                            color = colors.text2,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    PrototypeIconButton(
                                        iconRes = PrototypeIcons.X,
                                        contentDescription = "Remove from history",
                                        tint = colors.text3,
                                        onClick = { onDeleteEntry(entry.id) },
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
}

@Composable
private fun SearchInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrototypeIcon(iconRes = PrototypeIcons.Search, contentDescription = null, tint = colors.text3)
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(text = placeholder, style = PrototypeTheme.typography.body, color = colors.text3)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            PrototypeIconButton(iconRes = PrototypeIcons.X, contentDescription = "Clear", onClick = { onValueChange("") })
        }
    }
}

@Composable
private fun BookmarkEditDialog(
    initialTitle: String,
    initialUrl: String,
    initialFolder: String,
    titleLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    val colors = PrototypeTheme.colors
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    var folder by remember { mutableStateOf(initialFolder) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(PrototypeRadii.r24),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = titleLabel, style = PrototypeTheme.typography.h2, color = colors.text1)
                DialogField(value = title, onValueChange = { title = it }, placeholder = "Title")
                DialogField(value = url, onValueChange = { url = it }, placeholder = "URL (https://...)")
                DialogField(value = folder, onValueChange = { folder = it }, placeholder = "Folder (e.g. Bookmarks)")
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrototypeButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        style = PrototypeButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    PrototypeButton(
                        text = "Save",
                        enabled = title.isNotBlank() && url.isNotBlank(),
                        onClick = {
                            val normalizedUrl = if (url.startsWith("http://") || url.startsWith("https://")) url.trim() else "https://${url.trim()}"
                            onSave(title.trim(), normalizedUrl, folder.trim().ifBlank { "Bookmarks" })
                        },
                        style = PrototypeButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val colors = PrototypeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = PrototypeTheme.typography.body, color = colors.text3)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
