package com.prototype.browser.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeSegmentedControl
import com.prototype.browser.core.ui.components.PrototypeSwitch
import com.prototype.browser.core.ui.theme.AccentSwatches
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.security.SecurityPosture

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    appVersionName: String,
    isDebugBuild: Boolean,
    onUpdateSettings: (String, (AppSettings) -> AppSettings) -> Unit,
    onResetCategory: (SettingsCategory) -> Unit,
    onResetAll: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenSitePermissions: () -> Unit,
    onOpenFireOptions: () -> Unit,
    onOpenDownloadAnything: () -> Unit,
    onOpenFumux: () -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var selectedCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showEnginePicker by remember { mutableStateOf(false) }
    var showLicensesModal by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    AnimatedContent(
        targetState = selectedCategory,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { it } + fadeIn()) togetherWith
                    (slideOutHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { -it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { it } + fadeOut())
            }
        },
        label = "settingsNav",
        modifier = modifier.fillMaxSize(),
    ) { activeCategory ->
        if (activeCategory == null) {
            // Settings Home
            Column(
                modifier = Modifier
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
                        text = "Settings",
                        style = PrototypeTheme.typography.h2,
                        color = colors.text1,
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                ) {
                    // Profile header card
                    val postureColor = when (uiState.securityPosture) {
                        SecurityPosture.PROTECTED -> colors.success
                        SecurityPosture.NEEDS_ATTENTION -> colors.warning
                        SecurityPosture.AT_RISK -> colors.danger
                    }
                    PrototypeCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clickable(onClick = onOpenProfile),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(colors.accent, Color(0xFF6B8BB8)))),
                                contentAlignment = Alignment.Center,
                            ) {
                                val initials = uiState.profileName.split(Regex("\\s+"))
                                    .filter { it.isNotBlank() }
                                    .let {
                                        when {
                                            it.isEmpty() -> "PR"
                                            it.size == 1 -> it[0].take(2).uppercase()
                                            else -> (it.first().take(1) + it.last().take(1)).uppercase()
                                        }
                                    }
                                Text(text = initials, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = uiState.profileName, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                                Text(
                                    text = uiState.profileStatus.ifBlank { "Local profile · ${uiState.securityPosture.label} (${uiState.securityScore})" },
                                    style = PrototypeTheme.typography.subtitle,
                                    color = postureColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PrototypeIcon(iconRes = PrototypeIcons.Chev, contentDescription = "Open Profile", tint = colors.text3)
                        }
                    }

                    // Sticky settings search (#ss)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrototypeIcon(iconRes = PrototypeIcons.Search, contentDescription = null, tint = colors.text3)
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(text = "Search settings", style = PrototypeTheme.typography.body, color = colors.text3)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            PrototypeIconButton(iconRes = PrototypeIcons.X, contentDescription = "Clear", onClick = { searchQuery = "" })
                        }
                    }

                    uiState.recentlyChangedHint?.let { recent ->
                        Text(
                            text = "Recently changed: $recent",
                            style = PrototypeTheme.typography.caption,
                            color = colors.accent,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }

                    if (searchQuery.isNotBlank()) {
                        val matches = remember(searchQuery, uiState.settings) {
                            SettingsViewModel.searchCatalog(uiState.settings).filter { entry ->
                                entry.title.contains(searchQuery, true) ||
                                    entry.subtitle.contains(searchQuery, true) ||
                                    entry.synonyms.contains(searchQuery, true)
                            }
                        }
                        if (matches.isEmpty()) {
                            Text(
                                text = "No matching settings",
                                style = PrototypeTheme.typography.subtitle,
                                color = colors.text2,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        } else {
                            PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                                matches.forEachIndexed { idx, entry ->
                                    SettingsRowItem(
                                        iconRes = iconForCategory(entry.category),
                                        title = entry.title,
                                        subtitle = "${entry.category.title} · ${entry.subtitle}",
                                        onClick = { selectedCategory = entry.category },
                                    )
                                    if (idx < matches.lastIndex) HorizontalDivider(color = colors.border)
                                }
                            }
                        }
                    } else {
                        PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                            SettingsCategory.entries.forEachIndexed { idx, cat ->
                                val isFumuxAdv = cat == SettingsCategory.ADVANCED
                                SettingsRowItem(
                                    iconRes = iconForCategory(cat),
                                    title = cat.title,
                                    subtitle = cat.subtitle,
                                    badge = if (isFumuxAdv) "Fumux" else null,
                                    onClick = { selectedCategory = cat },
                                )
                                if (idx < SettingsCategory.entries.lastIndex) HorizontalDivider(color = colors.border)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        } else {
            // Category Sub-Page
            SettingsCategorySubPage(
                category = activeCategory,
                uiState = uiState,
                appVersionName = appVersionName,
                isDebugBuild = isDebugBuild,
                onUpdateSettings = onUpdateSettings,
                onResetCategory = { onResetCategory(activeCategory) },
                onOpenSearchEnginePicker = { showEnginePicker = true },
                onOpenSecurityCenter = onOpenSecurityCenter,
                onOpenSitePermissions = onOpenSitePermissions,
                onOpenFireOptions = onOpenFireOptions,
                onOpenDownloadAnything = onOpenDownloadAnything,
                onOpenFumux = onOpenFumux,
                onRequestDefaultBrowser = onRequestDefaultBrowser,
                onExportSettings = onExportSettings,
                onImportSettings = onImportSettings,
                onShowLicenses = { showLicensesModal = true },
                onRequestResetAll = { showResetConfirm = true },
                onSetLanguage = onSetLanguage,
                onBack = { selectedCategory = null },
            )
        }
    }

    if (showEnginePicker) {
        val engines = listOf(
            "duckduckgo" to "DuckDuckGo",
            "startpage" to "Startpage",
            "brave" to "Brave Search",
            "qwant" to "Qwant",
            "wikipedia" to "Wikipedia",
        )
        Dialog(onDismissRequest = { showEnginePicker = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(text = "Search engine", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Spacer(modifier = Modifier.height(10.dp))
                    engines.forEach { (id, name) ->
                        val selected = uiState.settings.searchEngineId == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings("Search engine") { it.copy(searchEngineId = id) }
                                    showEnginePicker = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .border(if (selected) 6.dp else 2.dp, if (selected) colors.accent else colors.borderStrong, CircleShape),
                            )
                            Text(text = name, style = PrototypeTheme.typography.body, color = colors.text1)
                        }
                    }
                }
            }
        }
    }

    if (showLicensesModal) {
        Dialog(onDismissRequest = { showLicensesModal = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Open source licenses", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(text = "• DuckDuckGo Android architecture reference · Apache 2.0", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Text(text = "• AndroidX, Jetpack Compose, Room, Hilt, WorkManager · Apache 2.0", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Text(text = "• OkHttp · Apache 2.0", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Text(text = "• Jsoup · MIT", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Text(text = "• SQLCipher for Android · BSD-style (Zetetic)", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Spacer(modifier = Modifier.height(6.dp))
                    PrototypeButton(text = "Close", onClick = { showLicensesModal = false }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (showResetConfirm) {
        Dialog(onDismissRequest = { showResetConfirm = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Reset all settings?", style = PrototypeTheme.typography.h2, color = colors.danger)
                    Text(text = "Restores theme, privacy toggles, download defaults, and appearance to defaults.", style = PrototypeTheme.typography.subtitle, color = colors.text2)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(text = "Cancel", onClick = { showResetConfirm = false }, style = PrototypeButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                        PrototypeButton(
                            text = "Reset",
                            onClick = { showResetConfirm = false; onResetAll() },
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
private fun SettingsCategorySubPage(
    category: SettingsCategory,
    uiState: SettingsUiState,
    appVersionName: String,
    isDebugBuild: Boolean,
    onUpdateSettings: (String, (AppSettings) -> AppSettings) -> Unit,
    onResetCategory: () -> Unit,
    onOpenSearchEnginePicker: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenSitePermissions: () -> Unit,
    onOpenFireOptions: () -> Unit,
    onOpenDownloadAnything: () -> Unit,
    onOpenFumux: () -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onShowLicenses: () -> Unit,
    onRequestResetAll: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    val s = uiState.settings

    Column(
        modifier = Modifier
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
                text = category.title,
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
            if (category != SettingsCategory.LANGUAGES && category != SettingsCategory.ABOUT) {
                Text(
                    text = "Reset",
                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    modifier = Modifier
                        .clickable(onClick = onResetCategory)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (category) {
                SettingsCategory.PRIVACY_SECURITY -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsRowItem(
                            iconRes = PrototypeIcons.Shield,
                            title = "Security Center",
                            subtitle = "Score ${uiState.securityScore}/100 · ${uiState.securityPosture.label}",
                            onClick = onOpenSecurityCenter,
                        )
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Shield, "Block trackers", "Stops third-party trackers on all sites", s.blockTrackers) { on ->
                            onUpdateSettings("Block trackers") { it.copy(blockTrackers = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.X, "Block ads", "Blocks known ad-network requests", s.blockAds) { on ->
                            onUpdateSettings("Block ads") { it.copy(blockAds = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Lock, "HTTPS-only mode", "Refuses unencrypted HTTP connections", s.httpsOnly) { on ->
                            onUpdateSettings("HTTPS-only") { it.copy(httpsOnly = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Flame, "Clear data on exit", "Burns tabs, cookies, and history when leaving app", s.clearDataOnExit) { on ->
                            onUpdateSettings("Clear on exit") { it.copy(clearDataOnExit = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Shield, "Safe Browsing", "Checks pages against WebView phishing & malware protection", s.safeBrowsingEnabled) { on ->
                            onUpdateSettings("Safe Browsing") { it.copy(safeBrowsingEnabled = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Lock, "App Lock", "Require biometric or device credential", s.appLockEnabled) { on ->
                            onUpdateSettings("App Lock") { it.copy(appLockEnabled = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Mask, "Lock Incognito tabs", "Require auth before opening Incognito", s.lockIncognito) { on ->
                            onUpdateSettings("Lock Incognito") { it.copy(lockIncognito = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Shield, "Opt-in password breach check", "Sends only 5-char SHA-1 prefix on manual check", s.breachCheckOptIn) { on ->
                            onUpdateSettings("Breach check") { it.copy(breachCheckOptIn = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Lock, "Site permissions", "Camera, microphone, location", onClick = onOpenSitePermissions)
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Flame, "Fire Button", "Choose what gets cleared", isDanger = true, onClick = onOpenFireOptions)
                    }
                }

                SettingsCategory.SEARCH -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsRowItem(PrototypeIcons.Globe, "Default search engine", s.searchEngineId.replaceFirstChar { it.uppercase() }, onClick = onOpenSearchEnginePicker)
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Home, "Homepage", s.homepageUrl, onClick = {})
                    }
                }

                SettingsCategory.TABS -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(PrototypeIcons.Plus, "Open links in new tab", "Opens external links without replacing active tab", s.openLinksInNewTab) { on ->
                            onUpdateSettings("Open links in new tab") { it.copy(openLinksInNewTab = on) }
                        }
                    }
                }

                SettingsCategory.DOWNLOADS -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(PrototypeIcons.Dl, "Ask where to save", "Prompt before saving downloads", s.askWhereToSave) { on ->
                            onUpdateSettings("Ask where to save") { it.copy(askWhereToSave = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Hist, "Default folder", "Downloads/Prototype", onClick = {})
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Dl, "Download Anything", "${s.downloadQualityDefault} · ${s.downloadFormatDefault}", onClick = onOpenDownloadAnything)
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Zip, "ZIP by default", "Pack multi-item downloads into one ZIP archive", s.zipByDefault) { on ->
                            onUpdateSettings("ZIP by default") { it.copy(zipByDefault = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Dl, "Wi-Fi only", "Defer large downloads on cellular networks", s.wifiOnlyDownloads) { on ->
                            onUpdateSettings("Wi-Fi only") { it.copy(wifiOnlyDownloads = on) }
                        }
                    }
                }

                SettingsCategory.APPEARANCE -> {
                    val themeMode = when (s.themeMode) {
                        "LIGHT" -> ThemeMode.LIGHT
                        "DARK" -> ThemeMode.DARK
                        else -> ThemeMode.SYSTEM
                    }
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(text = "Theme", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            PrototypeSegmentedControl(
                                options = listOf(ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark", ThemeMode.SYSTEM to "System"),
                                selected = themeMode,
                                onSelect = { m -> onUpdateSettings("Theme") { it.copy(themeMode = m.name) } },
                            )
                            Text(text = "Accent color", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            ) {
                                AccentSwatches.forEachIndexed { index, sw ->
                                    val c = if (colors.isDark) sw.darkColor else sw.lightColor
                                    val selected = index == s.accentIndex
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .then(if (selected) Modifier.border(2.dp, c, CircleShape).padding(3.dp) else Modifier)
                                            .clip(CircleShape)
                                            .background(c)
                                            .clickable { onUpdateSettings("Accent color") { it.copy(accentIndex = index) } },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) PrototypeIcon(PrototypeIcons.Check, "Selected", tint = Color.White, size = 18.dp)
                                    }
                                }
                            }
                            Text(text = "Web & app text size (${s.textZoomPercent}%)", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            Slider(
                                value = s.textZoomPercent.toFloat(),
                                onValueChange = { pct ->
                                    val zoom = pct.toInt().coerceIn(80, 150)
                                    onUpdateSettings("Text size") { it.copy(textZoomPercent = zoom, fontScale = zoom / 100f) }
                                },
                                valueRange = 80f..150f,
                                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
                            )
                            Text(
                                text = "The quick brown fox jumps over the lazy dog.",
                                fontSize = (15f * (s.textZoomPercent / 100f)).sp,
                                color = colors.text2,
                            )
                            Text(text = "Address bar position", style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                            PrototypeSegmentedControl(
                                options = listOf(false to "Top", true to "Bottom"),
                                selected = s.addressBarBottom,
                                onSelect = { bot -> onUpdateSettings("Address bar") { it.copy(addressBarBottom = bot) } },
                            )
                        }
                    }
                }

                SettingsCategory.ACCESSIBILITY -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(PrototypeIcons.Search, "Force enable zoom", "Allow pinch-zoom on pages that disable it", s.forceZoom) { on ->
                            onUpdateSettings("Force zoom") { it.copy(forceZoom = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Sun, "High contrast surfaces", "Increases border and text contrast", s.highContrast) { on ->
                            onUpdateSettings("High contrast") { it.copy(highContrast = on) }
                        }
                    }
                }

                SettingsCategory.NOTIFICATIONS -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(PrototypeIcons.Dl, "Download notifications", "Show active transfer progress", s.notifyDownloads) { on ->
                            onUpdateSettings("Download notifications") { it.copy(notifyDownloads = on) }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsToggleRow(PrototypeIcons.Shield, "Security alerts", "Notify when unsafe links or downloads are blocked", s.notifySecurityAlerts) { on ->
                            onUpdateSettings("Security alerts") { it.copy(notifySecurityAlerts = on) }
                        }
                    }
                }

                SettingsCategory.LANGUAGES -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsRowItem(
                            iconRes = PrototypeIcons.Globe,
                            title = "English",
                            subtitle = if (uiState.currentLanguageTag == "en") "Active" else "Tap to select",
                            onClick = { onSetLanguage("en") },
                        )
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(
                            iconRes = PrototypeIcons.Globe,
                            title = "বাংলা (Bangla)",
                            subtitle = if (uiState.currentLanguageTag == "bn") "Active" else "Tap to select",
                            onClick = { onSetLanguage("bn") },
                        )
                    }
                }

                SettingsCategory.ADVANCED -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsRowItem(
                            iconRes = PrototypeIcons.Term,
                            title = "Fumux · Built-in Linux terminal",
                            subtitle = "Run commands, scripts and tools on your device",
                            badge = "NEW",
                            highlighted = true,
                            onClick = onOpenFumux,
                        )
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Globe, "Make default browser", "Open web links in Prototype", onClick = onRequestDefaultBrowser)
                        if (isDebugBuild) {
                            HorizontalDivider(color = colors.border)
                            SettingsToggleRow(PrototypeIcons.Gear, "WebView remote debugging", "Expose WebView debugging over USB ADB", s.webViewDebugEnabled) { on ->
                                onUpdateSettings("WebView debugging") { it.copy(webViewDebugEnabled = on) }
                            }
                        }
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Share, "Export encrypted settings", "Save AES-GCM encrypted backup", onClick = onExportSettings)
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.File, "Import encrypted settings", "Restore from encrypted backup", onClick = onImportSettings)
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.X, "Reset all settings", "Restore all preferences to defaults", isDanger = true, onClick = onRequestResetAll)
                    }
                }

                SettingsCategory.ABOUT -> {
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsRowItem(PrototypeIcons.Globe, "Version", appVersionName, onClick = {})
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.File, "Open source licenses", "Apache 2.0, BSD, MIT notices", onClick = onShowLicenses)
                        HorizontalDivider(color = colors.border)
                        SettingsRowItem(PrototypeIcons.Lock, "Privacy policy", "Zero telemetry, zero analytics, local-only storage", onClick = {})
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsRowItem(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    badge: String? = null,
    highlighted: Boolean = false,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (highlighted) colors.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(PrototypeRadii.r12))
                .background(if (highlighted) colors.accentSoft else if (isDanger) colors.dangerSoft else colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            PrototypeIcon(
                iconRes = iconRes,
                contentDescription = null,
                tint = if (highlighted) colors.accent else if (isDanger) colors.danger else colors.text2,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = PrototypeTheme.typography.bodyMedium,
                    color = if (isDanger) colors.danger else colors.text1,
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(PrototypeRadii.pill))
                            .background(colors.accent)
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PrototypeIcon(iconRes = PrototypeIcons.Chev, contentDescription = null, tint = colors.text3)
    }
}

@Composable
private fun SettingsToggleRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = PrototypeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(PrototypeRadii.r12))
                .background(colors.surface2),
            contentAlignment = Alignment.Center,
        ) {
            PrototypeIcon(iconRes = iconRes, contentDescription = null, tint = colors.text2)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
            Text(text = subtitle, style = PrototypeTheme.typography.subtitle, color = colors.text2)
        }
        PrototypeSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun iconForCategory(category: SettingsCategory): Int = when (category) {
    SettingsCategory.PRIVACY_SECURITY -> PrototypeIcons.Shield
    SettingsCategory.SEARCH -> PrototypeIcons.Search
    SettingsCategory.TABS -> PrototypeIcons.Tabs
    SettingsCategory.DOWNLOADS -> PrototypeIcons.Dl
    SettingsCategory.APPEARANCE -> PrototypeIcons.Sun
    SettingsCategory.ACCESSIBILITY -> PrototypeIcons.Globe
    SettingsCategory.NOTIFICATIONS -> PrototypeIcons.Mail
    SettingsCategory.LANGUAGES -> PrototypeIcons.Globe
    SettingsCategory.ADVANCED -> PrototypeIcons.Term
    SettingsCategory.ABOUT -> PrototypeIcons.File
}
