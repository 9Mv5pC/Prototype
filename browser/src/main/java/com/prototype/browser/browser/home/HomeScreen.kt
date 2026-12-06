package com.prototype.browser.browser.home

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.browser.omnibar.OmnibarUrlClassifier
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.SkeletonBox
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeSizes
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.data.db.ShortcutEntity
import com.prototype.browser.data.prefs.AppSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    settings: AppSettings,
    onToggleTheme: (Boolean) -> Unit,
    onAvatarClick: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onVoiceSearchClick: () -> Unit,
    onOpenDownloadAnything: () -> Unit,
    onOpenTab: (String) -> Unit,
    onAddShortcut: (String, String) -> Unit,
    onRemoveShortcut: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var editTilesMode by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    // Live greeting + date/time stamp refreshed every 15s (matching index.html line 323)
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            nowMillis = System.currentTimeMillis()
        }
    }
    val greeting = remember(nowMillis) {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val stamp = remember(nowMillis) {
        val dateFmt = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        "${dateFmt.format(Date(nowMillis))} · ${timeFmt.format(Date(nowMillis))}"
    }

    val dimAlpha by animateFloatAsState(
        targetValue = if (searchFocused) 0.3f else 1f,
        animationSpec = tween(PrototypeMotion.durationMs),
        label = "homeDim",
    )

    val searchPillBlock: @Composable () -> Unit = {
        SearchPillWithSuggestions(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            focused = searchFocused,
            onFocusChange = { searchFocused = it },
            focusRequester = searchFocusRequester,
            recentSuggestions = uiState.recentSuggestions,
            trendingSuggestions = uiState.trendingSuggestions,
            onSubmit = { q ->
                focusManager.clearFocus()
                searchFocused = false
                searchQuery = ""
                onSubmitQuery(q)
            },
            onFillQuery = { text ->
                searchQuery = text
                searchFocusRequester.requestFocus()
            },
            onVoiceClick = onVoiceSearchClick,
            suggestionsAbove = settings.addressBarBottom,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (editTilesMode) editTilesMode = false
                if (searchFocused) {
                    focusManager.clearFocus()
                    searchFocused = false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = if (settings.addressBarBottom) 170.dp else 120.dp),
        ) {
            // Top bar (.top)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .alpha(dimAlpha),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = PrototypeTheme.typography.h2,
                        color = colors.text1,
                    )
                    Text(
                        text = if (uiState.profileStatus.isNotBlank()) "$stamp · ${uiState.profileStatus}" else stamp,
                        style = PrototypeTheme.typography.subtitle.copy(fontFeatureSettings = "tnum"),
                        color = colors.text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PrototypeIconButton(
                        iconRes = if (colors.isDark) PrototypeIcons.Sun else PrototypeIcons.Moon,
                        contentDescription = "Toggle theme",
                        onClick = { onToggleTheme(colors.isDark) },
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(colors.accent, Color(0xFF6B8BB8)),
                                ),
                            )
                            .clickable(role = Role.Button, onClick = onAvatarClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = uiState.profileInitials,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Brand row (.brand)
            Row(
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp)
                    .alpha(dimAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(id = PrototypeIcons.Logo),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = "Prototype",
                    style = PrototypeTheme.typography.h1.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text1,
                )
            }

            // Search bar (top mode)
            if (!settings.addressBarBottom) {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    searchPillBlock()
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Remaining content dims while search is focused (.dm)
            Column(modifier = Modifier.alpha(dimAlpha)) {
                // 5-column Quick-access tile grid (.g5)
                QuickAccessGrid(
                    shortcuts = uiState.shortcuts,
                    editMode = editTilesMode,
                    onTileClick = { shortcut ->
                        if (editTilesMode) {
                            editTilesMode = false
                        } else if (shortcut.isDownloadShortcut) {
                            onOpenDownloadAnything()
                        } else {
                            onSubmitQuery(shortcut.url)
                        }
                    },
                    onTileLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        editTilesMode = true
                    },
                    onRemoveTile = { shortcut -> onRemoveShortcut(shortcut.id) },
                    onAddClick = { showAddShortcutDialog = true },
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Hero "Download Anything" card (.hero)
                DownloadHeroCard(onGetStarted = onOpenDownloadAnything)

                Spacer(modifier = Modifier.height(16.dp))

                // Privacy protection card (.priv)
                PrivacySummaryCard(
                    trackersToday = uiState.todayTrackersBlocked,
                    adsToday = uiState.todayAdsBlocked,
                    bytesSaved = uiState.todayBytesSaved,
                    sevenDayBars = uiState.sevenDayBars,
                    protectionEnabled = settings.blockTrackers,
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Continue where you left off (.car)
                if (uiState.recentTabs.isNotEmpty()) {
                    Text(
                        text = "Continue where you left off",
                        style = PrototypeTheme.typography.h2,
                        color = colors.text1,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.recentTabs, key = { it.tabId }) { tab ->
                            ContinueTabCard(tab = tab, onClick = { onOpenTab(tab.tabId) })
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                // Discover (.dis)
                Text(
                    text = "Discover",
                    style = PrototypeTheme.typography.h2,
                    color = colors.text1,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                )
                if (uiState.discoverLoading) {
                    repeat(3) {
                        DiscoverSkeletonRow()
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                } else {
                    uiState.discoverItems.forEach { item ->
                        DiscoverCardRow(
                            item = item,
                            onClick = { onSubmitQuery(item.url) },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        // Bottom-docked search bar when addressBarBottom is enabled
        if (settings.addressBarBottom) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 94.dp),
            ) {
                searchPillBlock()
            }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onAdd = { title, url ->
                onAddShortcut(title, url)
                showAddShortcutDialog = false
            },
        )
    }
}

@Composable
private fun SearchPillWithSuggestions(
    query: String,
    onQueryChange: (String) -> Unit,
    focused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    focusRequester: FocusRequester,
    recentSuggestions: List<String>,
    trendingSuggestions: List<String>,
    onSubmit: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onVoiceClick: () -> Unit,
    suggestionsAbove: Boolean,
) {
    val colors = PrototypeTheme.colors
    val liftY by animateFloatAsState(
        targetValue = if (focused) -2f else 0f,
        animationSpec = tween(PrototypeMotion.durationMs, easing = PrototypeMotion.ease),
        label = "sbarLift",
    )

    val filteredRecent = remember(query, recentSuggestions) {
        recentSuggestions.filter { it.contains(query, ignoreCase = true) }
    }
    val filteredTrending = remember(query, trendingSuggestions) {
        trendingSuggestions.filter { it.contains(query, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (suggestionsAbove) {
            AnimatedVisibility(visible = focused, enter = fadeIn(), exit = fadeOut()) {
                SuggestionsDropdown(
                    recent = filteredRecent,
                    trending = filteredTrending,
                    onSubmit = onSubmit,
                    onFillQuery = onFillQuery,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = liftY.dp)
                .height(PrototypeSizes.searchBarHeight)
                .then(
                    if (focused) {
                        Modifier.border(
                            width = 4.dp,
                            color = colors.accentSoft,
                            shape = RoundedCornerShape(PrototypeRadii.r28),
                        )
                    } else {
                        Modifier
                    },
                ),
            shape = RoundedCornerShape(PrototypeRadii.r28),
            color = colors.surface1,
            border = BorderStroke(if (focused) 1.5.dp else 1.dp, if (focused) colors.accent else colors.border),
            shadowElevation = if (focused) 12.dp else 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Search,
                    contentDescription = null,
                    tint = colors.text2,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search or enter address",
                            style = PrototypeTheme.typography.body,
                            color = colors.text3,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = PrototypeTheme.typography.body.copy(color = colors.text1, fontSize = 16.sp),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (query.isNotBlank()) onSubmit(query)
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { onFocusChange(it.isFocused) },
                    )
                }
                if (query.isNotEmpty()) {
                    PrototypeIconButton(
                        iconRes = PrototypeIcons.X,
                        contentDescription = "Clear search",
                        tint = colors.text2,
                        onClick = { onQueryChange("") },
                    )
                }
                PrototypeIconButton(
                    iconRes = PrototypeIcons.Mic,
                    contentDescription = "Voice search",
                    tint = colors.text2,
                    onClick = onVoiceClick,
                )
            }
        }

        if (!suggestionsAbove) {
            AnimatedVisibility(visible = focused, enter = fadeIn(), exit = fadeOut()) {
                SuggestionsDropdown(
                    recent = filteredRecent,
                    trending = filteredTrending,
                    onSubmit = onSubmit,
                    onFillQuery = onFillQuery,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SuggestionsDropdown(
    recent: List<String>,
    trending: List<String>,
    onSubmit: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    PrototypeCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = PrototypeRadii.r20,
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            if (recent.isNotEmpty()) {
                Text(
                    text = "RECENT",
                    style = PrototypeTheme.typography.caption,
                    color = colors.text3,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                recent.forEach { q ->
                    SuggestionRow(
                        iconRes = PrototypeIcons.Clock,
                        text = q,
                        onClick = { onSubmit(q) },
                        onFill = { onFillQuery(q) },
                    )
                }
            }
            if (trending.isNotEmpty()) {
                Text(
                    text = "TRENDING",
                    style = PrototypeTheme.typography.caption,
                    color = colors.text3,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                trending.forEach { q ->
                    SuggestionRow(
                        iconRes = PrototypeIcons.Trend,
                        text = q,
                        onClick = { onSubmit(q) },
                        onFill = { onFillQuery(q) },
                    )
                }
            }
            if (recent.isEmpty() && trending.isEmpty()) {
                Text(
                    text = "PRESS ENTER TO SEARCH",
                    style = PrototypeTheme.typography.caption,
                    color = colors.text3,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    iconRes: Int,
    text: String,
    onClick: () -> Unit,
    onFill: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PrototypeRadii.r12))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrototypeIcon(iconRes = iconRes, contentDescription = null, tint = colors.text3)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = PrototypeTheme.typography.body,
            color = colors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        PrototypeIconButton(
            iconRes = PrototypeIcons.Fill,
            contentDescription = "Fill $text",
            tint = colors.text3,
            onClick = onFill,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickAccessGrid(
    shortcuts: List<ShortcutEntity>,
    editMode: Boolean,
    onTileClick: (ShortcutEntity) -> Unit,
    onTileLongPress: () -> Unit,
    onRemoveTile: (ShortcutEntity) -> Unit,
    onAddClick: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    val totalEntries = shortcuts.size + 1 // +1 for Add tile
    val rows = (totalEntries + 4) / 5

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                for (c in 0 until 5) {
                    val idx = r * 5 + c
                    if (idx < shortcuts.size) {
                        val shortcut = shortcuts[idx]
                        val tileColor = Color(shortcut.colorHex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = { onTileClick(shortcut) },
                                    onLongClick = onTileLongPress,
                                ),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(PrototypeSizes.tileIconSize)
                                        .clip(RoundedCornerShape(PrototypeRadii.r18))
                                        .background(tileColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PrototypeIcon(
                                        iconRes = shortcutIconRes(shortcut.iconKey),
                                        contentDescription = shortcut.title,
                                        tint = tileColor,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = shortcut.title,
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (editMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(end = 4.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(colors.danger)
                                        .clickable { onRemoveTile(shortcut) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PrototypeIcon(
                                        iconRes = PrototypeIcons.X,
                                        contentDescription = "Remove ${shortcut.title}",
                                        tint = Color.White,
                                        size = 14.dp,
                                    )
                                }
                            }
                        }
                    } else if (idx == shortcuts.size) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onAddClick)
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val borderColor = colors.borderStrong
                            Box(
                                modifier = Modifier
                                    .size(PrototypeSizes.tileIconSize)
                                    .drawWithContent {
                                        drawContent()
                                        drawRoundRect(
                                            color = borderColor,
                                            cornerRadius = CornerRadius(18.dp.toPx()),
                                            style = Stroke(
                                                width = 1.5.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                PrototypeIcon(
                                    iconRes = PrototypeIcons.Plus,
                                    contentDescription = "Add shortcut",
                                    tint = colors.text3,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Add",
                                style = PrototypeTheme.typography.subtitle,
                                color = colors.text2,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun shortcutIconRes(key: String): Int = when (key) {
    "goog" -> PrototypeIcons.Goog
    "yt" -> PrototypeIcons.Yt
    "fb" -> PrototypeIcons.Fb
    "wiki" -> PrototypeIcons.Wiki
    "news" -> PrototypeIcons.News
    "maps" -> PrototypeIcons.Maps
    "mail" -> PrototypeIcons.Mail
    "dl" -> PrototypeIcons.Dl
    else -> PrototypeIcons.Globe
}

@Composable
private fun DownloadHeroCard(onGetStarted: () -> Unit) {
    val colors = PrototypeTheme.colors
    val startColor = lerp(colors.accent, Color.Black, 0.22f)
    val endColor = lerp(colors.accent, Color.Black, 0.54f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(PrototypeRadii.r24))
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Dl,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Download Anything",
                    style = PrototypeTheme.typography.h2,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Paste a link. Save video, audio, images or whole pages.",
                    style = PrototypeTheme.typography.subtitle,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PrototypeRadii.pill))
                        .background(Color.White)
                        .clickable(role = Role.Button, onClick = onGetStarted)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Get started",
                        style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = endColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySummaryCard(
    trackersToday: Int,
    adsToday: Int,
    bytesSaved: Long,
    sevenDayBars: List<Int>,
    protectionEnabled: Boolean,
) {
    val colors = PrototypeTheme.colors
    var displayedCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(trackersToday) {
        displayedCount = trackersToday
    }
    var animateBars by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(200)
        animateBars = true
    }

    val borderBrush = Brush.linearGradient(
        listOf(colors.accent.copy(alpha = 0.45f), colors.success.copy(alpha = 0.45f)),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(PrototypeRadii.r20))
            .background(colors.surface1)
            .border(1.dp, borderBrush, RoundedCornerShape(PrototypeRadii.r20))
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .background(colors.successSoft),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Shield,
                    contentDescription = null,
                    tint = colors.success,
                )
            }
            Column {
                Text(
                    text = "$displayedCount trackers blocked today",
                    style = PrototypeTheme.typography.h2.copy(fontFeatureSettings = "tnum"),
                    color = colors.text1,
                )
                Text(
                    text = if (protectionEnabled) "Protection is on for every site" else "Tracker protection is paused",
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 7-day bar chart
        val maxVal = (sevenDayBars.maxOrNull() ?: 0).coerceAtLeast(1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            sevenDayBars.forEachIndexed { idx, value ->
                val targetFrac = if (value == 0) 0.08f else (value.toFloat() / maxVal.toFloat()).coerceIn(0.12f, 1f)
                val barFrac by animateFloatAsState(
                    targetValue = if (animateBars) targetFrac else 0f,
                    animationSpec = tween(durationMillis = 700, delayMillis = idx * 60, easing = PrototypeMotion.ease),
                    label = "bar$idx",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((56f * barFrac).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (value > 0) colors.accent else colors.surface3),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrivacyStatTile("Trackers", trackersToday.toString(), Modifier.weight(1f))
            PrivacyStatTile("Ads", adsToday.toString(), Modifier.weight(1f))
            PrivacyStatTile("Data saved", formatBytesCompact(bytesSaved), Modifier.weight(1f))
        }
    }
}

@Composable
private fun PrivacyStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = PrototypeTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PrototypeRadii.r12))
            .background(colors.surface2)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = PrototypeTheme.typography.subtitle, color = colors.text3)
        Text(
            text = value,
            style = PrototypeTheme.typography.h2.copy(fontFeatureSettings = "tnum"),
            color = colors.text1,
        )
    }
}

private fun formatBytesCompact(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return when {
        bytes == 0L -> "0 MB"
        mb < 0.1 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
        mb < 10.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> "${mb.toInt()} MB"
    }
}

@Composable
private fun ContinueTabCard(tab: BrowserTabState, onClick: () -> Unit) {
    val colors = PrototypeTheme.colors
    val domain = OmnibarUrlClassifier.extractDisplayHost(tab.url)
    val age = DateUtils.getRelativeTimeSpanString(
        tab.lastAccessedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()

    PrototypeCard(
        modifier = Modifier
            .width(260.dp)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .background(colors.surface2),
            ) {
                val bmp = tab.snapshot
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(0.4f).height(8.dp).clip(RoundedCornerShape(6.dp)).background(colors.surface3))
                        Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(6.dp)).background(colors.surface3))
                        Box(Modifier.fillMaxWidth(0.8f).height(8.dp).clip(RoundedCornerShape(6.dp)).background(colors.surface3))
                        Box(Modifier.fillMaxWidth(0.6f).height(8.dp).clip(RoundedCornerShape(6.dp)).background(colors.surface3))
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = tab.title,
                style = PrototypeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$domain · $age",
                style = PrototypeTheme.typography.subtitle,
                color = colors.text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiscoverSkeletonRow() {
    PrototypeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SkeletonBox(modifier = Modifier.size(80.dp), cornerRadius = PrototypeRadii.r12)
            Column(modifier = Modifier.weight(1f)) {
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.4f).height(12.dp))
                Spacer(modifier = Modifier.height(10.dp))
                SkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
                Spacer(modifier = Modifier.height(6.dp))
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
            }
        }
    }
}

@Composable
private fun DiscoverCardRow(item: DiscoverItem, onClick: () -> Unit) {
    val colors = PrototypeTheme.colors
    PrototypeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(PrototypeRadii.r12))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(item.gradientStartHex), Color(item.gradientEndHex)),
                        ),
                    ),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.source,
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = PrototypeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.ageLabel,
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text3,
                )
            }
        }
    }
}

@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    val colors = PrototypeTheme.colors
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(PrototypeRadii.r24),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(text = "Add shortcut", style = PrototypeTheme.typography.h2, color = colors.text1)
                Spacer(modifier = Modifier.height(14.dp))
                ShortcutTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = "Title (e.g. MDN Docs)",
                )
                Spacer(modifier = Modifier.height(10.dp))
                ShortcutTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = "Address (e.g. developer.mozilla.org)",
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrototypeButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        style = PrototypeButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    PrototypeButton(
                        text = "Add",
                        enabled = title.isNotBlank() && url.isNotBlank(),
                        onClick = { onAdd(title, url) },
                        style = PrototypeButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val colors = PrototypeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp),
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
