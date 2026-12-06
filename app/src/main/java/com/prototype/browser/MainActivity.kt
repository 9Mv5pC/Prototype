package com.prototype.browser

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prototype.browser.browser.home.FloatingNavBar
import com.prototype.browser.browser.home.HomeScreen
import com.prototype.browser.browser.home.HomeViewModel
import com.prototype.browser.browser.ui.BookmarksScreen
import com.prototype.browser.browser.ui.BrowserViewModel
import com.prototype.browser.browser.ui.HistoryScreen
import com.prototype.browser.browser.ui.MenuAction
import com.prototype.browser.browser.ui.MenuBottomSheet
import com.prototype.browser.browser.ui.PageViewScreen
import com.prototype.browser.browser.ui.TabSwitcherScreen
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeToastBanner
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay

private enum class AppScreen {
    BROWSER,
    TABS,
    BOOKMARKS,
    HISTORY,
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val browserViewModel: BrowserViewModel = hiltViewModel()
            val homeViewModel: HomeViewModel = hiltViewModel()
            val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val bgTabId by browserViewModel.backgroundOpenedTabId.collectAsStateWithLifecycle()

            var currentScreen by remember { mutableStateOf(AppScreen.BROWSER) }
            var menuVisible by remember { mutableStateOf(false) }
            var toolbarVisible by remember { mutableStateOf(true) }
            var toastMsg by remember { mutableStateOf<Pair<String, Int>?>(null) }

            LaunchedEffect(toastMsg) {
                if (toastMsg != null) {
                    delay(2400)
                    toastMsg = null
                }
            }

            // FLAG_SECURE when Incognito is active
            LaunchedEffect(browserState.isIncognitoMode, currentScreen) {
                val protectScreen = browserState.isIncognitoMode
                if (protectScreen) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val voiceLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val spoken = result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        browserViewModel.submitQueryOrUrl(spoken)
                    }
                }
            }

            val exportBookmarksLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/html"),
            ) { uri ->
                if (uri != null) {
                    val html = browserViewModel.buildBookmarksHtml()
                    contentResolver.openOutputStream(uri)?.use { it.write(html.toByteArray()) }
                    toastMsg = "Bookmarks exported" to PrototypeIcons.Check
                }
            }

            val importBookmarksLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    val html = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val count = browserViewModel.importBookmarksFromHtml(html)
                    toastMsg = "Imported $count bookmarks" to PrototypeIcons.Check
                }
            }

            val shareUrl: (String, String) -> Unit = { url, title ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, url)
                }
                startActivity(Intent.createChooser(shareIntent, "Share link"))
            }

            val themeMode = when (browserState.settings.themeMode) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }

            PrototypeTheme(
                themeMode = themeMode,
                accentIndex = browserState.settings.accentIndex,
                fontScale = browserState.settings.fontScale,
            ) {
                val colors = PrototypeTheme.colors
                BackHandler(enabled = menuVisible || currentScreen != AppScreen.BROWSER || browserState.showingPage) {
                    when {
                        menuVisible -> menuVisible = false
                        currentScreen != AppScreen.BROWSER -> currentScreen = AppScreen.BROWSER
                        else -> browserViewModel.goBack()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bg)
                        .safeDrawingPadding(),
                ) {
                    val activeTab = browserState.activeTab
                    val isBookmarked = activeTab != null &&
                        !activeTab.isHome &&
                        browserState.bookmarks.any { it.url == activeTab.url }

                    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                if (targetState == AppScreen.TABS || initialState == AppScreen.TABS) {
                                    fadeIn(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) togetherWith
                                        fadeOut(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease))
                                } else {
                                    (slideInHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { it } + fadeIn()) togetherWith
                                        (slideOutHorizontally(tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)) { -it / 4 } + fadeOut())
                                }
                            },
                            label = "mainScreens",
                        ) { screen ->
                            when (screen) {
                                AppScreen.BROWSER -> {
                                    if (browserState.showingPage && activeTab != null) {
                                        val sharedMod = with(this@SharedTransitionLayout) {
                                            Modifier.sharedBounds(
                                                sharedContentState = rememberSharedContentState(key = "tab-${activeTab.tabId}"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                                boundsTransform = { _, _ ->
                                                    tween(PrototypeMotion.slowMs, easing = PrototypeMotion.ease)
                                                },
                                            )
                                        }
                                        PageViewScreen(
                                            tab = activeTab,
                                            tabRepository = browserViewModel.tabRepository,
                                            settings = browserState.settings,
                                            isBookmarked = isBookmarked,
                                            interceptor = null,
                                            onWebViewReady = browserViewModel::attachWebView,
                                            onSubmitUrl = browserViewModel::submitQueryOrUrl,
                                            onBackToHome = browserViewModel::returnHome,
                                            onReload = browserViewModel::reload,
                                            onToggleBookmark = {
                                                browserViewModel.toggleCurrentBookmark()
                                                toastMsg = (if (isBookmarked) "Bookmark removed" else "Bookmarked") to PrototypeIcons.Mark
                                            },
                                            onToggleDesktopSite = {
                                                browserViewModel.toggleDesktopSite()
                                                toastMsg = (if (activeTab.desktopMode) "Mobile site" else "Desktop site") to PrototypeIcons.Globe
                                            },
                                            onSharePage = { shareUrl(activeTab.url, activeTab.title) },
                                            onConnectionInfoClick = {},
                                            onToolbarVisibilityChanged = { toolbarVisible = it },
                                            onUrlCommitted = browserViewModel::onUrlCommitted,
                                            onProgressChanged = browserViewModel::onProgressChanged,
                                            onTitleReceived = browserViewModel::onTitleReceived,
                                            onFirstPaint = browserViewModel::onFirstPaint,
                                            onPageFinished = browserViewModel::onPageFinished,
                                            onError = browserViewModel::onError,
                                            onOpenNewTab = { url, parentId, inc, select ->
                                                browserViewModel.openNewTab(url, inc, parentId, select)
                                            },
                                            onExternalScheme = {},
                                            onDownloadRequested = { _, _, _ ->
                                                toastMsg = "Download engine coming in M5" to PrototypeIcons.Dl
                                            },
                                            onShowToast = { msg -> toastMsg = msg to PrototypeIcons.Check },
                                            modifier = sharedMod,
                                        )
                                    } else {
                                        HomeScreen(
                                            uiState = homeState,
                                            settings = browserState.settings,
                                            onToggleTheme = homeViewModel::toggleTheme,
                                            onAvatarClick = {
                                                toastMsg = "Profile & Settings coming in M6" to PrototypeIcons.Gear
                                            },
                                            onSubmitQuery = browserViewModel::submitQueryOrUrl,
                                            onVoiceSearchClick = {
                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                    putExtra(
                                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                                    )
                                                }
                                                if (intent.resolveActivity(packageManager) != null) {
                                                    voiceLauncher.launch(intent)
                                                } else {
                                                    toastMsg = "Speech recognizer not available" to PrototypeIcons.Mic
                                                }
                                            },
                                            onOpenDownloadAnything = {
                                                toastMsg = "Download Anything coming in M5" to PrototypeIcons.Dl
                                            },
                                            onOpenTab = browserViewModel::openTab,
                                            onAddShortcut = homeViewModel::addShortcut,
                                            onRemoveShortcut = homeViewModel::removeShortcut,
                                        )
                                    }
                                }

                                AppScreen.TABS -> {
                                    TabSwitcherScreen(
                                        normalTabs = browserState.normalTabs,
                                        incognitoTabs = browserState.incognitoTabs,
                                        isIncognitoSelected = browserState.isIncognitoMode,
                                        activeNormalId = browserState.selectedNormalId,
                                        activeIncognitoId = browserState.selectedIncognitoId,
                                        showIncognitoBanner = !browserState.settings.incognitoBannerDismissed,
                                        hasUndoAvailable = browserState.hasUndoClose,
                                        onDismissIncognitoBanner = browserViewModel::dismissIncognitoBanner,
                                        onSelectMode = browserViewModel::setIncognitoMode,
                                        onSelectTab = { id ->
                                            browserViewModel.openTab(id)
                                            currentScreen = AppScreen.BROWSER
                                        },
                                        onCloseTab = browserViewModel::closeTab,
                                        onCloseAllTabs = browserViewModel::closeAllTabs,
                                        onCloseOtherTabs = browserViewModel::closeOtherTabs,
                                        onDuplicateTab = browserViewModel::duplicateTab,
                                        onShareTab = { tab ->
                                            val urlToShare = if (tab.isHome) "https://prototype.browser" else tab.url
                                            shareUrl(urlToShare, tab.title)
                                        },
                                        onReorderTabs = browserViewModel::reorderTabs,
                                        onNewTab = { incognito ->
                                            browserViewModel.openNewTab(incognito = incognito)
                                            currentScreen = AppScreen.BROWSER
                                        },
                                        onUndoClose = browserViewModel::undoLastClose,
                                        onBack = { currentScreen = AppScreen.BROWSER },
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                    )
                                }

                                AppScreen.BOOKMARKS -> {
                                    BookmarksScreen(
                                        bookmarks = browserState.bookmarks,
                                        onOpenUrl = { url ->
                                            browserViewModel.navigateActiveTab(url)
                                            currentScreen = AppScreen.BROWSER
                                        },
                                        onAddBookmark = browserViewModel::addBookmark,
                                        onEditBookmark = browserViewModel::updateBookmark,
                                        onDeleteBookmark = browserViewModel::deleteBookmark,
                                        onExportHtml = { exportBookmarksLauncher.launch("prototype-bookmarks.html") },
                                        onImportHtml = { importBookmarksLauncher.launch(arrayOf("text/html", "*/*")) },
                                        onBack = { currentScreen = AppScreen.BROWSER },
                                    )
                                }

                                AppScreen.HISTORY -> {
                                    HistoryScreen(
                                        history = browserState.history,
                                        onOpenUrl = { url ->
                                            browserViewModel.navigateActiveTab(url)
                                            currentScreen = AppScreen.BROWSER
                                        },
                                        onDeleteEntry = browserViewModel::deleteHistoryEntry,
                                        onClearRange = browserViewModel::clearHistorySince,
                                        onBack = { currentScreen = AppScreen.BROWSER },
                                    )
                                }
                            }
                        }
                    }

                    FloatingNavBar(
                        visible = currentScreen == AppScreen.BROWSER && (!browserState.showingPage || toolbarVisible),
                        canGoBack = browserState.showingPage,
                        canGoForward = browserState.showingPage && (activeTab?.canGoForward == true),
                        isOnHome = !browserState.showingPage,
                        tabCount = browserState.activeTabCountForMode,
                        onBack = { browserViewModel.goBack() },
                        onForward = { browserViewModel.goForward() },
                        onHome = {
                            if (browserState.showingPage) {
                                browserViewModel.returnHome()
                            } else {
                                toastMsg = "You are on Home" to PrototypeIcons.Home
                            }
                        },
                        onTabs = { currentScreen = AppScreen.TABS },
                        onMenu = { menuVisible = true },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

                    MenuBottomSheet(
                        visible = menuVisible,
                        themeMode = themeMode,
                        accentIndex = browserState.settings.accentIndex,
                        onSelectTheme = browserViewModel::setThemeMode,
                        onSelectAccent = browserViewModel::setAccentIndex,
                        onAction = { action ->
                            menuVisible = false
                            when (action) {
                                MenuAction.NEW_TAB -> {
                                    browserViewModel.openNewTab(incognito = false)
                                    currentScreen = AppScreen.BROWSER
                                }
                                MenuAction.NEW_INCOGNITO_TAB -> {
                                    browserViewModel.openNewTab(incognito = true)
                                    currentScreen = AppScreen.BROWSER
                                }
                                MenuAction.BOOKMARKS -> currentScreen = AppScreen.BOOKMARKS
                                MenuAction.HISTORY -> currentScreen = AppScreen.HISTORY
                                MenuAction.SHARE -> {
                                    val url = activeTab?.takeIf { !it.isHome }?.url ?: "https://prototype.browser"
                                    val title = activeTab?.title ?: "Prototype"
                                    shareUrl(url, title)
                                }
                                MenuAction.DOWNLOAD_ANYTHING -> toastMsg = "Download Anything coming in M5" to PrototypeIcons.Dl
                                MenuAction.DOWNLOADS -> toastMsg = "Downloads coming in M5" to PrototypeIcons.Dl
                                MenuAction.SETTINGS -> toastMsg = "Settings coming in M6" to PrototypeIcons.Gear
                                MenuAction.FUMUX -> toastMsg = "Fumux coming in M7" to PrototypeIcons.Term
                                MenuAction.FIRE_BUTTON -> toastMsg = "Fire Button coming in M4" to PrototypeIcons.Flame
                            }
                        },
                        onDismiss = { menuVisible = false },
                    )

                    if (bgTabId != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = 100.dp)
                                .fillMaxWidth(),
                            shape = RoundedCornerShape(PrototypeRadii.pill),
                            color = colors.text1,
                            shadowElevation = 8.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = "Opened in new tab", style = PrototypeTheme.typography.body, color = colors.bg)
                                Text(
                                    text = "Switch",
                                    style = PrototypeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accent,
                                    modifier = Modifier
                                        .clickable {
                                            browserViewModel.switchToBackgroundOpenedTab()
                                            currentScreen = AppScreen.BROWSER
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    PrototypeToastBanner(
                        visible = toastMsg != null,
                        message = toastMsg?.first.orEmpty(),
                        iconRes = toastMsg?.second ?: PrototypeIcons.Globe,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                bottom = if (browserState.settings.addressBarBottom && browserState.showingPage) 176.dp else 100.dp,
                            ),
                    )
                }
            }
        }
    }
}
