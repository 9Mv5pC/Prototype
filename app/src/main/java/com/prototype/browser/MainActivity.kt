package com.prototype.browser

import android.app.Activity
import android.app.SearchManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prototype.browser.browser.home.FloatingNavBar
import com.prototype.browser.browser.home.HomeScreen
import com.prototype.browser.browser.home.HomeViewModel
import com.prototype.browser.browser.ui.BookmarksScreen
import com.prototype.browser.browser.ui.BrowserViewModel
import com.prototype.browser.browser.ui.FireButtonModal
import com.prototype.browser.browser.ui.HistoryScreen
import com.prototype.browser.browser.ui.MenuAction
import com.prototype.browser.browser.ui.MenuBottomSheet
import com.prototype.browser.browser.ui.OnboardingScreen
import com.prototype.browser.browser.ui.PageViewScreen
import com.prototype.browser.browser.ui.TabSwitcherScreen
import com.prototype.browser.browser.webview.ExternalIntentValidation
import com.prototype.browser.browser.webview.ExternalIntentValidator
import com.prototype.browser.browser.webview.WebDialogHost
import com.prototype.browser.browser.webview.WebDialogRequest
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeToastBanner
import com.prototype.browser.core.ui.theme.PrototypeMotion
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import com.prototype.browser.downloads.DownloadAnythingScreen
import com.prototype.browser.downloads.DownloadsManagerScreen
import com.prototype.browser.downloads.DownloadsViewModel
import com.prototype.browser.privacy.DomainUtils
import com.prototype.browser.privacy.FireClearSelection
import com.prototype.browser.profile.ProfileScreen
import com.prototype.browser.profile.ProfileViewModel
import com.prototype.browser.security.AppLockManager
import com.prototype.browser.security.AppLockScreen
import com.prototype.browser.security.ConnectionInfoSheet
import com.prototype.browser.security.PermissionPromptRequest
import com.prototype.browser.security.SafeBrowsingWarningScreen
import com.prototype.browser.security.SecurityCenterScreen
import com.prototype.browser.security.SecurityCenterViewModel
import com.prototype.browser.security.SitePermissionGrant
import com.prototype.browser.security.SitePermissionPromptDialog
import com.prototype.browser.security.SitePermissionsScreen
import com.prototype.browser.security.VaultScreen
import com.prototype.browser.security.VaultViewModel
import com.prototype.browser.settings.SettingsScreen
import com.prototype.browser.settings.SettingsViewModel
import com.prototype.browser.terminal.FumuxScreen
import com.prototype.browser.terminal.FumuxViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private enum class AppScreen {
    BROWSER,
    TABS,
    BOOKMARKS,
    HISTORY,
    DOWNLOAD_ANYTHING,
    DOWNLOADS_MANAGER,
    SECURITY_CENTER,
    VAULT,
    PERMISSIONS,
    SETTINGS,
    PROFILE,
    FUMUX,
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockManager: AppLockManager

    private val incomingIntentFlow = MutableStateFlow<Intent?>(null)
    private var isAppLockedState = mutableStateOf(false)
    private var currentSettingsRef = mutableStateOf(com.prototype.browser.data.prefs.AppSettings())
    private var onBackgroundClearHook: (() -> Unit)? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntentFlow.value = intent
    }

    override fun onStart() {
        super.onStart()
        val settings = currentSettingsRef.value
        if (appLockManager.shouldRequireUnlock(settings.appLockEnabled, settings.appLockTimeoutSeconds)) {
            isAppLockedState.value = true
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            appLockManager.onAppBackgrounded()
            if (currentSettingsRef.value.clearDataOnExit) {
                onBackgroundClearHook?.invoke()
            }
        }
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingIntentFlow.value = intent

        setContent {
            val browserViewModel: BrowserViewModel = hiltViewModel()
            val homeViewModel: HomeViewModel = hiltViewModel()
            val securityViewModel: SecurityCenterViewModel = hiltViewModel()
            val vaultViewModel: VaultViewModel = hiltViewModel()
            val downloadsViewModel: DownloadsViewModel = hiltViewModel()
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val profileViewModel: ProfileViewModel = hiltViewModel()
            val fumuxViewModel: FumuxViewModel = hiltViewModel()

            val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
            val securityState by securityViewModel.uiState.collectAsStateWithLifecycle()
            val vaultCredentials by vaultViewModel.credentials.collectAsStateWithLifecycle()
            val daState by downloadsViewModel.daState.collectAsStateWithLifecycle()
            val downloadItems by downloadsViewModel.downloads.collectAsStateWithLifecycle()
            val downloadTelemetry by downloadsViewModel.telemetry.collectAsStateWithLifecycle()
            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
            val fumuxState by fumuxViewModel.uiState.collectAsStateWithLifecycle()
            val permissionsList by browserViewModel.permissionFirewall.observeAll().collectAsStateWithLifecycle(emptyList())
            val bgTabId by browserViewModel.backgroundOpenedTabId.collectAsStateWithLifecycle()
            val warningPage by browserViewModel.warningPage.collectAsStateWithLifecycle()
            val pendingIntent by incomingIntentFlow.collectAsStateWithLifecycle()

            currentSettingsRef.value = browserState.settings
            onBackgroundClearHook = {
                browserViewModel.burnData(FireClearSelection()) {}
            }

            val scope = rememberCoroutineScope()
            var currentScreen by remember { mutableStateOf(AppScreen.BROWSER) }
            var menuVisible by remember { mutableStateOf(false) }
            var fireModalVisible by remember { mutableStateOf(false) }
            var connectionSheetVisible by remember { mutableStateOf(false) }
            var toolbarVisible by remember { mutableStateOf(true) }
            var toastMsg by remember { mutableStateOf<Pair<String, Int>?>(null) }
            var activeWebDialog by remember { mutableStateOf<WebDialogRequest?>(null) }
            var activePermissionPrompt by remember { mutableStateOf<PermissionPromptRequest?>(null) }
            var activeSensorBadge by remember { mutableStateOf<String?>(null) }
            val dialogCounts = remember { mutableStateMapOf<String, Int>() }
            val blockedDialogOrigins = remember { mutableStateMapOf<String, Boolean>() }
            var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
            var fullscreenView by remember { mutableStateOf<View?>(null) }
            var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
            var lockError by remember { mutableStateOf<String?>(null) }
            var appLocked by isAppLockedState

            LaunchedEffect(toastMsg) {
                if (toastMsg != null) {
                    delay(2400)
                    toastMsg = null
                }
            }

            LaunchedEffect(browserState.settings.webViewDebugEnabled) {
                if (BuildConfig.DEBUG) {
                    WebView.setWebContentsDebuggingEnabled(
                        browserState.settings.webViewDebugEnabled,
                    )
                }
            }

            LaunchedEffect(Unit) {
                fumuxViewModel.closeScreenEvents.collect {
                    if (currentScreen == AppScreen.FUMUX) {
                        currentScreen = AppScreen.BROWSER
                    }
                }
            }

            // Reset active sensor pill when leaving page
            LaunchedEffect(browserState.showingPage, browserState.activeTab?.url) {
                if (!browserState.showingPage) activeSensorBadge = null
            }

            // Handle VIEW / WEB_SEARCH / SEND / PROCESS_TEXT / shortcut intents
            LaunchedEffect(pendingIntent) {
                val intentToHandle = pendingIntent ?: return@LaunchedEffect
                incomingIntentFlow.value = null
                when (intentToHandle.action) {
                    "com.prototype.browser.ACTION_NEW_TAB" -> {
                        browserViewModel.openNewTab(incognito = false)
                        currentScreen = AppScreen.BROWSER
                    }
                    "com.prototype.browser.ACTION_NEW_INCOGNITO_TAB" -> {
                        browserViewModel.openNewTab(incognito = true)
                        currentScreen = AppScreen.BROWSER
                    }
                    Intent.ACTION_VIEW -> {
                        val uri = intentToHandle.dataString
                        if (!uri.isNullOrBlank()) {
                            browserViewModel.openNewTab(url = uri, incognito = false)
                            currentScreen = AppScreen.BROWSER
                        }
                    }
                    Intent.ACTION_WEB_SEARCH -> {
                        val q = intentToHandle.getStringExtra(SearchManager.QUERY)
                        if (!q.isNullOrBlank()) {
                            browserViewModel.submitQueryOrUrl(q)
                            currentScreen = AppScreen.BROWSER
                        }
                    }
                    Intent.ACTION_SEND -> {
                        val shared = intentToHandle.getStringExtra(Intent.EXTRA_TEXT)
                        if (!shared.isNullOrBlank()) {
                            browserViewModel.submitQueryOrUrl(shared)
                            currentScreen = AppScreen.BROWSER
                        }
                    }
                    Intent.ACTION_PROCESS_TEXT -> {
                        val selectedText = intentToHandle.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                        if (!selectedText.isNullOrBlank()) {
                            browserViewModel.submitQueryOrUrl(selectedText)
                            currentScreen = AppScreen.BROWSER
                        }
                    }
                }
            }

            // FLAG_SECURE on Incognito, Security Center, Passwords Vault, and when App Lock is active
            LaunchedEffect(browserState.isIncognitoMode, currentScreen, appLocked) {
                val protectScreen = browserState.isIncognitoMode ||
                    currentScreen == AppScreen.SECURITY_CENTER ||
                    currentScreen == AppScreen.VAULT ||
                    appLocked
                if (protectScreen) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Fullscreen system bars toggle
            LaunchedEffect(fullscreenView) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (fullscreenView != null) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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

            val fileChooserLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments(),
            ) { uris ->
                pendingFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
                pendingFileCallback = null
            }

            val defaultBrowserLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) { }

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

            val pickAvatarPhotoLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia(),
            ) { uri ->
                if (uri != null) {
                    profileViewModel.saveAvatarPhoto(uri)
                    toastMsg = "Profile photo updated" to PrototypeIcons.Check
                }
            }

            val exportProfileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val payload = profileViewModel.buildEncryptedExport()
                        contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                        toastMsg = "Encrypted profile exported" to PrototypeIcons.Check
                    }
                }
            }

            val exportSettingsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) {
                    val payload = settingsViewModel.exportEncryptedSettings()
                    contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                    toastMsg = "Encrypted settings exported" to PrototypeIcons.Check
                }
            }

            val importSettingsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    val payload = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val ok = settingsViewModel.importEncryptedSettings(payload)
                    toastMsg = if (ok) {
                        "Settings imported" to PrototypeIcons.Check
                    } else {
                        "Invalid encrypted backup" to PrototypeIcons.X
                    }
                }
            }

            val shareText: (String, String) -> Unit = { text, subject ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(shareIntent, "Share"))
            }

            val printWebView: (WebView) -> Unit = { webView ->
                val printManager = getSystemService(PrintManager::class.java)
                val jobName = "${getString(R.string.app_name)} - ${webView.title ?: "Page"}"
                printManager?.print(
                    jobName,
                    webView.createPrintDocumentAdapter(jobName),
                    PrintAttributes.Builder().build(),
                )
            }

            val requestDefaultBrowser: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = getSystemService(RoleManager::class.java)
                    if (roleManager?.isRoleAvailable(RoleManager.ROLE_BROWSER) == true &&
                        !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
                    ) {
                        defaultBrowserLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                    } else {
                        toastMsg = "Already default browser" to PrototypeIcons.Check
                    }
                } else {
                    startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
            }

            val navigateProtected: (AppScreen, Boolean) -> Unit = { target, requireAuth ->
                if (requireAuth && browserState.settings.appLockEnabled) {
                    appLockManager.authenticate(
                        activity = this@MainActivity,
                        title = "Authentication required",
                        subtitle = "Confirm identity to open protected screen",
                        onSuccess = { currentScreen = target },
                        onError = { err -> toastMsg = err to PrototypeIcons.Lock },
                    )
                } else {
                    currentScreen = target
                }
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
                highContrast = browserState.settings.highContrast,
            ) {
                val colors = PrototypeTheme.colors
                BackHandler(
                    enabled = !appLocked && (
                        warningPage != null ||
                            connectionSheetVisible ||
                            fullscreenView != null ||
                            menuVisible ||
                            currentScreen != AppScreen.BROWSER ||
                            browserState.showingPage
                        ),
                ) {
                    when {
                        warningPage != null -> browserViewModel.dismissWarningBackToSafety()
                        connectionSheetVisible -> connectionSheetVisible = false
                        fullscreenView != null -> {
                            fullscreenCallback?.onCustomViewHidden()
                            fullscreenView = null
                            fullscreenCallback = null
                        }
                        menuVisible -> menuVisible = false
                        currentScreen == AppScreen.VAULT || currentScreen == AppScreen.PERMISSIONS -> {
                            currentScreen = AppScreen.SECURITY_CENTER
                        }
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
                    if (appLocked) {
                        AppLockScreen(
                            lockoutSeconds = appLockManager.remainingLockoutSeconds(),
                            errorMessage = lockError,
                            onUnlockClick = {
                                appLockManager.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = {
                                        lockError = null
                                        appLocked = false
                                    },
                                    onError = { err -> lockError = err },
                                )
                            },
                        )
                    } else if (!browserState.settings.onboardingCompleted) {
                        OnboardingScreen(
                            themeMode = themeMode,
                            accentIndex = browserState.settings.accentIndex,
                            appLockEnabled = browserState.settings.appLockEnabled,
                            onSelectTheme = browserViewModel::setThemeMode,
                            onSelectAccent = browserViewModel::setAccentIndex,
                            onToggleAppLock = browserViewModel::setAppLockEnabled,
                            onRequestDefaultBrowser = requestDefaultBrowser,
                            onComplete = browserViewModel::completeOnboarding,
                        )
                    } else {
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
                                        val warn = warningPage
                                        if (warn != null) {
                                            SafeBrowsingWarningScreen(
                                                title = "Suspicious or unsafe site",
                                                url = warn.first,
                                                reason = warn.second,
                                                allowBypass = true,
                                                onBackToSafety = browserViewModel::dismissWarningBackToSafety,
                                                onProceedAnyway = { browserViewModel.navigateActiveTab(warn.first, bypassWarning = true) },
                                            )
                                        } else if (browserState.showingPage && activeTab != null) {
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
                                                interceptor = browserViewModel.privacyInterceptor,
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
                                                onSharePage = { shareText(activeTab.url, activeTab.title) },
                                                onPrintPage = printWebView,
                                                onAddToHomeScreen = {
                                                    if (ShortcutManagerCompat.isRequestPinShortcutSupported(this@MainActivity)) {
                                                        val pinIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                                                            action = Intent.ACTION_VIEW
                                                            data = activeTab.url.toUri()
                                                        }
                                                        val info = ShortcutInfoCompat.Builder(this@MainActivity, "pin-${activeTab.url.hashCode()}")
                                                            .setShortLabel(activeTab.title.take(20).ifBlank { "Webpage" })
                                                            .setIcon(IconCompat.createWithResource(this@MainActivity, PrototypeIcons.Globe))
                                                            .setIntent(pinIntent)
                                                            .build()
                                                        ShortcutManagerCompat.requestPinShortcut(this@MainActivity, info, null)
                                                        toastMsg = "Shortcut requested" to PrototypeIcons.Check
                                                    } else {
                                                        toastMsg = "Pinned shortcuts not supported by launcher" to PrototypeIcons.Globe
                                                    }
                                                },
                                                onConnectionInfoClick = { connectionSheetVisible = true },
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
                                                onExternalScheme = { rawUrl ->
                                                    when (val validated = ExternalIntentValidator.validate(rawUrl)) {
                                                        is ExternalIntentValidation.Blocked -> {
                                                            toastMsg = validated.reason to PrototypeIcons.Shield
                                                        }
                                                        is ExternalIntentValidation.AllowedWithConfirm -> {
                                                            activeWebDialog = WebDialogRequest.ExternalAppConfirm(validated)
                                                        }
                                                    }
                                                },
                                                onDownloadRequested = { dlUrl, disp, mime ->
                                                    val suggested = disp?.substringAfter("filename=", "")?.trim('"', ' ')
                                                        ?.takeIf { it.isNotBlank() }
                                                        ?: dlUrl.substringAfterLast('/').substringBefore('?').ifBlank { "download.bin" }
                                                    downloadsViewModel.enqueueDirectDownload(dlUrl, suggested, mime)
                                                    toastMsg = "Download queued: $suggested" to PrototypeIcons.Dl
                                                },
                                                onShowFileChooser = { callback, params ->
                                                    pendingFileCallback?.onReceiveValue(null)
                                                    pendingFileCallback = callback
                                                    val mimeTypes = params?.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray()
                                                    fileChooserLauncher.launch(if (mimeTypes.isNullOrEmpty()) arrayOf("*/*") else mimeTypes)
                                                    true
                                                },
                                                onWebDialogRequest = { req ->
                                                    val origin = when (req) {
                                                        is WebDialogRequest.JsAlert -> req.url
                                                        is WebDialogRequest.JsConfirm -> req.url
                                                        is WebDialogRequest.JsPrompt -> req.url
                                                        else -> ""
                                                    }
                                                    if (origin.isNotEmpty() && blockedDialogOrigins[origin] == true) {
                                                        when (req) {
                                                            is WebDialogRequest.JsAlert -> req.result.cancel()
                                                            is WebDialogRequest.JsConfirm -> req.result.cancel()
                                                            is WebDialogRequest.JsPrompt -> req.result.cancel()
                                                            else -> Unit
                                                        }
                                                    } else {
                                                        val count = if (origin.isNotEmpty()) (dialogCounts[origin] ?: 0) + 1 else 0
                                                        if (origin.isNotEmpty()) dialogCounts[origin] = count
                                                        val showBlock = count >= 2
                                                        activeWebDialog = when (req) {
                                                            is WebDialogRequest.JsAlert -> req.copy(showBlockOption = showBlock)
                                                            is WebDialogRequest.JsConfirm -> req.copy(showBlockOption = showBlock)
                                                            is WebDialogRequest.JsPrompt -> req.copy(showBlockOption = showBlock)
                                                            else -> req
                                                        }
                                                    }
                                                },
                                                onPermissionRequest = { origin, permType, onDecision ->
                                                    scope.launch {
                                                        val saved = browserViewModel.checkSavedPermission(origin, permType)
                                                        when (saved) {
                                                            SitePermissionGrant.ALLOW -> {
                                                                activeSensorBadge = "$permType in use"
                                                                onDecision(true)
                                                            }
                                                            SitePermissionGrant.DENY -> onDecision(false)
                                                            SitePermissionGrant.ASK -> {
                                                                activePermissionPrompt = PermissionPromptRequest(
                                                                    origin = origin,
                                                                    permissionType = permType,
                                                                    onDecision = { allow, remember ->
                                                                        if (allow) activeSensorBadge = "$permType in use"
                                                                        if (remember) browserViewModel.saveSitePermission(origin, permType, allow)
                                                                        onDecision(allow)
                                                                    },
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onSafeBrowsingWarning = { badUrl, reason ->
                                                    browserViewModel.showWarningPage(badUrl, reason)
                                                },
                                                onEnterFullscreen = { view, cb ->
                                                    fullscreenView = view
                                                    fullscreenCallback = cb
                                                },
                                                onExitFullscreen = {
                                                    fullscreenView = null
                                                    fullscreenCallback = null
                                                },
                                                onShowToast = { msg -> toastMsg = msg to PrototypeIcons.Check },
                                                modifier = sharedMod,
                                            )
                                        } else {
                                            HomeScreen(
                                                uiState = homeState,
                                                settings = browserState.settings,
                                                onToggleTheme = homeViewModel::toggleTheme,
                                                onAvatarClick = { currentScreen = AppScreen.PROFILE },
                                                onSubmitQuery = browserViewModel::submitQueryOrUrl,
                                                onVoiceSearchClick = {
                                                    val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                        putExtra(
                                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                                        )
                                                    }
                                                    if (speechIntent.resolveActivity(packageManager) != null) {
                                                        voiceLauncher.launch(speechIntent)
                                                    } else {
                                                        toastMsg = "Speech recognizer not available" to PrototypeIcons.Mic
                                                    }
                                                },
                                                onOpenDownloadAnything = {
                                                    currentScreen = AppScreen.DOWNLOAD_ANYTHING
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
                                            onSelectMode = { inc ->
                                                if (inc && browserState.settings.lockIncognito && browserState.settings.appLockEnabled) {
                                                    appLockManager.authenticate(
                                                        activity = this@MainActivity,
                                                        title = "Unlock Incognito",
                                                        subtitle = "Authenticate to view incognito tabs",
                                                        onSuccess = { browserViewModel.setIncognitoMode(true) },
                                                        onError = { err -> toastMsg = err to PrototypeIcons.Lock },
                                                    )
                                                } else {
                                                    browserViewModel.setIncognitoMode(inc)
                                                }
                                            },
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
                                                shareText(urlToShare, tab.title)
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

                                    AppScreen.DOWNLOAD_ANYTHING -> {
                                        DownloadAnythingScreen(
                                            uiState = daState,
                                            activeDownloadsCount = downloadItems.count { it.status != "DONE" },
                                            onUrlChange = downloadsViewModel::setUrlInput,
                                            onClear = downloadsViewModel::clearInput,
                                            onAnalyze = downloadsViewModel::analyze,
                                            onSelectSegment = downloadsViewModel::selectSegment,
                                            onSelectVideo = downloadsViewModel::selectVideo,
                                            onSelectAudio = downloadsViewModel::selectAudio,
                                            onImageFormatFilter = downloadsViewModel::setImageFormatFilter,
                                            onToggleImage = downloadsViewModel::toggleImage,
                                            onSelectAllImages = downloadsViewModel::selectAllVisibleImages,
                                            onToggleGroup = downloadsViewModel::toggleGroup,
                                            onUpdateTemplate = downloadsViewModel::updateTemplate,
                                            onUpdateZipName = downloadsViewModel::updateZipName,
                                            onPackAsZipChange = downloadsViewModel::setPackAsZip,
                                            onResetCustomize = downloadsViewModel::resetCustomizeDefaults,
                                            onStartDownload = {
                                                downloadsViewModel.startDownload()?.let { msg ->
                                                    toastMsg = msg to PrototypeIcons.Dl
                                                }
                                            },
                                            onAcceptNotice = downloadsViewModel::acceptResponsibilityNotice,
                                            onDismissNotice = downloadsViewModel::dismissResponsibilityNotice,
                                            onConfirmRisky = {
                                                downloadsViewModel.confirmRiskyDownload()
                                                toastMsg = "Download started" to PrototypeIcons.Dl
                                            },
                                            onDismissRisky = downloadsViewModel::dismissRiskyDownload,
                                            onOpenDownloadsManager = { currentScreen = AppScreen.DOWNLOADS_MANAGER },
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }

                                    AppScreen.DOWNLOADS_MANAGER -> {
                                        DownloadsManagerScreen(
                                            downloads = downloadItems,
                                            telemetry = downloadTelemetry,
                                            onPause = downloadsViewModel::pauseTransfer,
                                            onResume = downloadsViewModel::resumeTransfer,
                                            onCancel = downloadsViewModel::cancelTransfer,
                                            onOpen = { item ->
                                                val uriStr = item.localUri
                                                if (uriStr.isNullOrBlank()) {
                                                    toastMsg = "File path unavailable" to PrototypeIcons.File
                                                } else {
                                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                        setDataAndType(uriStr.toUri(), item.mimeType)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    runCatching { startActivity(viewIntent) }
                                                        .onFailure { toastMsg = "No app found to open ${item.fileName}" to PrototypeIcons.File }
                                                }
                                            },
                                            onShare = { item ->
                                                val uriStr = item.localUri
                                                if (!uriStr.isNullOrBlank()) {
                                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = item.mimeType
                                                        putExtra(Intent.EXTRA_STREAM, uriStr.toUri())
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    startActivity(Intent.createChooser(sendIntent, "Share ${item.fileName}"))
                                                } else {
                                                    shareText(item.url, item.fileName)
                                                }
                                            },
                                            onRename = downloadsViewModel::renameDownload,
                                            onDelete = downloadsViewModel::deleteDownload,
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }

                                    AppScreen.SECURITY_CENTER -> {
                                        SecurityCenterScreen(
                                            uiState = securityState,
                                            onRunCheckup = securityViewModel::runCheckup,
                                            onApplyFix = securityViewModel::applyOneTapFix,
                                            onOpenVault = { navigateProtected(AppScreen.VAULT, browserState.settings.lockVault) },
                                            onOpenPermissions = { currentScreen = AppScreen.PERMISSIONS },
                                            onClearLogs = {
                                                securityViewModel.clearLogs()
                                                toastMsg = "Security log cleared" to PrototypeIcons.Check
                                            },
                                            onExportLogs = {
                                                val txt = securityViewModel.exportLogsText()
                                                if (txt.isBlank()) {
                                                    toastMsg = "Security log is empty" to PrototypeIcons.Shield
                                                } else {
                                                    shareText(txt, "Prototype 7-day Security Log")
                                                }
                                            },
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }

                                    AppScreen.VAULT -> {
                                        VaultScreen(
                                            credentials = vaultCredentials,
                                            breachCheckOptIn = browserState.settings.breachCheckOptIn,
                                            decryptPassword = vaultViewModel::decryptPassword,
                                            onSaveCredential = vaultViewModel::saveCredential,
                                            onDeleteCredential = vaultViewModel::deleteCredential,
                                            onBreachCheck = vaultViewModel::checkPasswordBreachedKAnonymity,
                                            onBack = { currentScreen = AppScreen.SECURITY_CENTER },
                                        )
                                    }

                                    AppScreen.PERMISSIONS -> {
                                        SitePermissionsScreen(
                                            permissions = permissionsList,
                                            onRevokeOrigin = { origin ->
                                                scope.launch { browserViewModel.permissionFirewall.clearOrigin(origin) }
                                            },
                                            onClearAll = {
                                                scope.launch { browserViewModel.permissionFirewall.clearAll() }
                                            },
                                            onBack = { currentScreen = AppScreen.SECURITY_CENTER },
                                        )
                                    }

                                    AppScreen.SETTINGS -> {
                                        SettingsScreen(
                                            uiState = settingsState,
                                            appVersionName = BuildConfig.VERSION_NAME,
                                            isDebugBuild = BuildConfig.DEBUG,
                                            onUpdateSettings = settingsViewModel::updateSettings,
                                            onResetCategory = { category ->
                                                settingsViewModel.resetCategory(category)
                                                toastMsg = "${category.title} reset" to PrototypeIcons.Check
                                            },
                                            onResetAll = {
                                                settingsViewModel.resetAllSettings()
                                                toastMsg = "All settings reset" to PrototypeIcons.Check
                                            },
                                            onSetLanguage = { tag ->
                                                settingsViewModel.setAppLanguage(tag)
                                                toastMsg = (if (tag == "bn") "বাংলা ভাষা নির্বাচিত" else "English selected") to PrototypeIcons.Globe
                                            },
                                            onOpenProfile = { currentScreen = AppScreen.PROFILE },
                                            onOpenSecurityCenter = { currentScreen = AppScreen.SECURITY_CENTER },
                                            onOpenSitePermissions = { currentScreen = AppScreen.PERMISSIONS },
                                            onOpenFireOptions = { fireModalVisible = true },
                                            onOpenDownloadAnything = { currentScreen = AppScreen.DOWNLOAD_ANYTHING },
                                            onOpenFumux = { currentScreen = AppScreen.FUMUX },
                                            onRequestDefaultBrowser = requestDefaultBrowser,
                                            onExportSettings = { exportSettingsLauncher.launch("prototype-settings.json") },
                                            onImportSettings = { importSettingsLauncher.launch(arrayOf("application/json", "*/*")) },
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }

                                    AppScreen.PROFILE -> {
                                        ProfileScreen(
                                            uiState = profileState,
                                            onSaveName = { name ->
                                                val ok = profileViewModel.updateName(name)
                                                if (ok) toastMsg = "Display name saved" to PrototypeIcons.Check
                                                ok
                                            },
                                            onSaveStatus = { status ->
                                                profileViewModel.updateStatus(status)
                                                toastMsg = "Status updated" to PrototypeIcons.Check
                                            },
                                            onSelectAvatarColor = profileViewModel::setAvatarColorIndex,
                                            onPickAvatarPhoto = {
                                                pickAvatarPhotoLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            onRemoveAvatarPhoto = {
                                                profileViewModel.removeAvatarPhoto()
                                                toastMsg = "Profile photo removed" to PrototypeIcons.Check
                                            },
                                            onOpenSecurityCenter = { currentScreen = AppScreen.SECURITY_CENTER },
                                            onApplyQuickFix = { checkId ->
                                                profileViewModel.applyQuickFix(checkId)
                                                toastMsg = "Protection enabled" to PrototypeIcons.Shield
                                            },
                                            onExportProfile = { exportProfileLauncher.launch("prototype-profile.json") },
                                            onDeleteProfile = {
                                                profileViewModel.deleteProfileData()
                                                toastMsg = "Profile reset to defaults" to PrototypeIcons.Check
                                            },
                                            onAppLockShortcut = {
                                                settingsViewModel.updateSettings("App Lock") {
                                                    it.copy(appLockEnabled = !it.appLockEnabled)
                                                }
                                            },
                                            onRequireAuthForEdit = { action ->
                                                if (browserState.settings.appLockEnabled) {
                                                    appLockManager.authenticate(
                                                        activity = this@MainActivity,
                                                        title = "Edit Profile",
                                                        subtitle = "Authenticate to modify your profile",
                                                        onSuccess = action,
                                                        onError = { err -> toastMsg = err to PrototypeIcons.Lock },
                                                    )
                                                } else {
                                                    action()
                                                }
                                            },
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }

                                    AppScreen.FUMUX -> {
                                        FumuxScreen(
                                            uiState = fumuxState,
                                            onSelectSession = fumuxViewModel::selectSession,
                                            onNewSession = fumuxViewModel::newSession,
                                            onCloseSession = fumuxViewModel::closeActiveSession,
                                            onAdjustFontSize = fumuxViewModel::adjustFontSize,
                                            onUpdateInput = fumuxViewModel::updateInput,
                                            onSubmitInput = fumuxViewModel::submitInput,
                                            onCtrlC = fumuxViewModel::ctrlC,
                                            onHistory = fumuxViewModel::navigateHistory,
                                            onTab = fumuxViewModel::pressTab,
                                            onEsc = fumuxViewModel::pressEsc,
                                            onMoveCursor = fumuxViewModel::moveCursor,
                                            onInsertSymbol = fumuxViewModel::insertSymbol,
                                            onToggleCtrl = fumuxViewModel::toggleCtrl,
                                            onToggleAlt = fumuxViewModel::toggleAlt,
                                            onClearOutput = fumuxViewModel::clearOutput,
                                            onPaste = fumuxViewModel::pasteText,
                                            onCopyToast = { msg -> toastMsg = msg to PrototypeIcons.Check },
                                            onBack = { currentScreen = AppScreen.BROWSER },
                                        )
                                    }
                                }
                            }
                        }

                        FloatingNavBar(
                            visible = fullscreenView == null &&
                                warningPage == null &&
                                currentScreen == AppScreen.BROWSER &&
                                (!browserState.showingPage || toolbarVisible),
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

                        activeSensorBadge?.let { sensorLabel ->
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 64.dp, end = 16.dp),
                                shape = RoundedCornerShape(PrototypeRadii.pill),
                                color = colors.danger,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PrototypeIcon(
                                        iconRes = PrototypeIcons.Shield,
                                        contentDescription = null,
                                        tint = Color.White,
                                        size = 14.dp,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = sensorLabel,
                                        style = PrototypeTheme.typography.caption,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        if (activeTab != null) {
                            val host = DomainUtils.extractHost(activeTab.url)
                            var allowlisted by remember(activeTab.url, connectionSheetVisible) {
                                mutableStateOf(browserViewModel.blocklistEngine.isSiteAllowlisted(host))
                            }
                            ConnectionInfoSheet(
                                visible = connectionSheetVisible,
                                url = activeTab.url,
                                isSecure = activeTab.sslDetails?.isSecure ?: activeTab.url.startsWith("https://"),
                                issuer = activeTab.sslDetails?.issuer.orEmpty(),
                                validFrom = activeTab.sslDetails?.validFrom.orEmpty(),
                                validUntil = activeTab.sslDetails?.validUntil.orEmpty(),
                                isSiteAllowlisted = allowlisted,
                                onToggleAllowlist = { allow ->
                                    if (!host.isNullOrBlank()) {
                                        if (allow) {
                                            browserViewModel.blocklistEngine.allowSite(host)
                                        } else {
                                            browserViewModel.blocklistEngine.removeAllowSite(host)
                                        }
                                        allowlisted = allow
                                    }
                                },
                                onDismiss = { connectionSheetVisible = false },
                            )
                        }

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
                                    MenuAction.BOOKMARKS -> navigateProtected(AppScreen.BOOKMARKS, browserState.settings.lockBookmarks)
                                    MenuAction.HISTORY -> currentScreen = AppScreen.HISTORY
                                    MenuAction.SHARE -> {
                                        val url = activeTab?.takeIf { !it.isHome }?.url ?: "https://prototype.browser"
                                        val title = activeTab?.title ?: "Prototype"
                                        shareText(url, title)
                                    }
                                    MenuAction.DOWNLOAD_ANYTHING -> currentScreen = AppScreen.DOWNLOAD_ANYTHING
                                    MenuAction.DOWNLOADS -> navigateProtected(AppScreen.DOWNLOADS_MANAGER, browserState.settings.lockDownloads)
                                    MenuAction.SETTINGS -> currentScreen = AppScreen.SETTINGS
                                    MenuAction.FUMUX -> currentScreen = AppScreen.FUMUX
                                    MenuAction.FIRE_BUTTON -> fireModalVisible = true
                                }
                            },
                            onDismiss = { menuVisible = false },
                        )

                        FireButtonModal(
                            visible = fireModalVisible,
                            onDismiss = { fireModalVisible = false },
                            onConfirmBurn = { selection ->
                                browserViewModel.burnData(selection) {
                                    fireModalVisible = false
                                    currentScreen = AppScreen.BROWSER
                                    toastMsg = "Data cleared" to PrototypeIcons.Check
                                }
                            },
                        )

                        fullscreenView?.let { customView ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black),
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        FrameLayout(ctx).apply {
                                            (customView.parent as? ViewGroup)?.removeView(customView)
                                            addView(customView)
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        SitePermissionPromptDialog(
                            request = activePermissionPrompt,
                            onDismiss = { activePermissionPrompt = null },
                        )

                        WebDialogHost(
                            request = activeWebDialog,
                            onBlockFurtherDialogs = {
                                val origin = when (val r = activeWebDialog) {
                                    is WebDialogRequest.JsAlert -> r.url
                                    is WebDialogRequest.JsConfirm -> r.url
                                    is WebDialogRequest.JsPrompt -> r.url
                                    else -> ""
                                }
                                if (origin.isNotEmpty()) blockedDialogOrigins[origin] = true
                            },
                            onLaunchExternalIntent = { externalIntent ->
                                runCatching { startActivity(externalIntent) }
                                    .onFailure { toastMsg = "No app found to handle link" to PrototypeIcons.Globe }
                            },
                            onDismiss = { activeWebDialog = null },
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
