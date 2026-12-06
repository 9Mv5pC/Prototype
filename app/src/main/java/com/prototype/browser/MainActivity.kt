package com.prototype.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prototype.browser.browser.ui.BrowserViewModel
import com.prototype.browser.browser.ui.PageViewScreen
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeSizes
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.core.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val browserViewModel: BrowserViewModel = hiltViewModel()
            val state by browserViewModel.uiState.collectAsStateWithLifecycle()

            val themeMode = when (state.settings.themeMode) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }

            PrototypeTheme(
                themeMode = themeMode,
                accentIndex = state.settings.accentIndex,
                fontScale = state.settings.fontScale,
            ) {
                val colors = PrototypeTheme.colors
                BackHandler(enabled = state.showingPage) {
                    browserViewModel.goBack()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bg)
                        .safeDrawingPadding(),
                ) {
                    val activeTab = state.activeTab
                    if (state.showingPage && activeTab != null) {
                        PageViewScreen(
                            tab = activeTab,
                            tabRepository = browserViewModel.tabRepository,
                            settings = state.settings,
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
                        // M1 minimal themed Home with live omnibar until M2 builds full Home
                        var query by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = PrototypeIcons.Logo),
                                    contentDescription = stringResource(id = R.string.app_name),
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = PrototypeTheme.typography.h1,
                                    color = colors.text1,
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(PrototypeSizes.searchBarHeight)
                                    .clip(RoundedCornerShape(PrototypeRadii.r28))
                                    .background(colors.surface1)
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PrototypeIcon(
                                    iconRes = PrototypeIcons.Search,
                                    contentDescription = null,
                                    tint = colors.text2,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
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
                                        onValueChange = { query = it },
                                        singleLine = true,
                                        textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                                        cursorBrush = SolidColor(colors.accent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                val submitted = query
                                                query = ""
                                                browserViewModel.submitQueryOrUrl(submitted)
                                            },
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
