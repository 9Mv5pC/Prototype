package com.prototype.browser

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prototype.browser.browser.home.FloatingNavBar
import com.prototype.browser.browser.home.HomeScreen
import com.prototype.browser.browser.home.HomeViewModel
import com.prototype.browser.browser.ui.BrowserViewModel
import com.prototype.browser.browser.ui.PageViewScreen
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.PrototypeToastBanner
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val browserViewModel: BrowserViewModel = hiltViewModel()
            val homeViewModel: HomeViewModel = hiltViewModel()
            val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()
            val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()

            var toastMsg by remember { mutableStateOf<Pair<String, Int>?>(null) }
            LaunchedEffect(toastMsg) {
                if (toastMsg != null) {
                    delay(2400)
                    toastMsg = null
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
                BackHandler(enabled = browserState.showingPage) {
                    browserViewModel.goBack()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bg)
                        .safeDrawingPadding(),
                ) {
                    val activeTab = browserState.activeTab
                    if (browserState.showingPage && activeTab != null) {
                        PageViewScreen(
                            tab = activeTab,
                            tabRepository = browserViewModel.tabRepository,
                            settings = browserState.settings,
                            interceptor = null,
                            onWebViewReady = browserViewModel::attachWebView,
                            onSubmitUrl = browserViewModel::submitQueryOrUrl,
                            onBackToHome = browserViewModel::returnHome,
                            onReload = browserViewModel::reload,
                            onConnectionInfoClick = {},
                            onUrlCommitted = browserViewModel::onUrlCommitted,
                            onProgressChanged = browserViewModel::onProgressChanged,
                            onTitleReceived = browserViewModel::onTitleReceived,
                            onFirstPaint = browserViewModel::onFirstPaint,
                            onPageFinished = browserViewModel::onPageFinished,
                            onError = browserViewModel::onError,
                            onOpenNewTab = { url, parentId, inc ->
                                browserViewModel.openNewTab(url, inc, parentId)
                            },
                            onExternalScheme = {},
                            onScrollChanged = { _, _ -> },
                            onDownloadRequested = { _, _, _ -> },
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
                                    toastMsg = "Speech recognizer not available on device" to PrototypeIcons.Mic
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

                    FloatingNavBar(
                        visible = true,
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
                        onTabs = { toastMsg = "Tab switcher coming in M3" to PrototypeIcons.Tabs },
                        onMenu = { toastMsg = "Menu sheet coming in M3" to PrototypeIcons.Menu },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )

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
