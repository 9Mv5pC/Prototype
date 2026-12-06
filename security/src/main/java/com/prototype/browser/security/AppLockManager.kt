package com.prototype.browser.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeTheme
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLockManager @Inject constructor() {

    private var lastBackgroundedAt: Long = 0L
    private var failedAttempts: Int = 0
    private var lockoutUntilMillis: Long = 0L

    fun onAppBackgrounded() {
        lastBackgroundedAt = System.currentTimeMillis()
    }

    fun shouldRequireUnlock(appLockEnabled: Boolean, timeoutSeconds: Int): Boolean {
        if (!appLockEnabled) return false
        if (lastBackgroundedAt == 0L) return true
        if (timeoutSeconds <= 0) return true
        val elapsedSec = (System.currentTimeMillis() - lastBackgroundedAt) / 1000L
        return elapsedSec >= timeoutSeconds
    }

    fun remainingLockoutSeconds(): Int {
        val rem = ((lockoutUntilMillis - System.currentTimeMillis()) / 1000L).toInt()
        return rem.coerceAtLeast(0)
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock Prototype",
        subtitle: String = "Authenticate to continue",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val lockout = remainingLockoutSeconds()
        if (lockout > 0) {
            onError("Too many attempts. Try again in ${lockout}s")
            return
        }

        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(activity)
        val canAuth = manager.canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            onError("Set a screen lock or biometric in Android Settings to use App Lock")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    failedAttempts = 0
                    lockoutUntilMillis = 0L
                    lastBackgroundedAt = System.currentTimeMillis()
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    failedAttempts++
                    if (failedAttempts >= 5) {
                        lockoutUntilMillis = System.currentTimeMillis() + 30_000L
                        failedAttempts = 0
                        onError("Locked out for 30s after repeated failures")
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }
}

@Composable
fun AppLockScreen(
    lockoutSeconds: Int,
    errorMessage: String?,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    var countdown by remember(lockoutSeconds) { mutableIntStateOf(lockoutSeconds) }
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            countdown--
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                PrototypeIcon(
                    iconRes = PrototypeIcons.Lock,
                    contentDescription = "Locked",
                    tint = colors.accent,
                    size = 32.dp,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(text = "Prototype is locked", style = PrototypeTheme.typography.h1, color = colors.text1)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (countdown > 0) "Try again in ${countdown}s" else errorMessage ?: "Verify your identity to unlock",
                style = PrototypeTheme.typography.subtitle,
                color = if (countdown > 0 || errorMessage != null) colors.danger else colors.text2,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))
            PrototypeButton(
                text = "Unlock",
                enabled = countdown == 0,
                onClick = onUnlockClick,
                modifier = Modifier.fillMaxWidth(0.6f),
            )
        }
    }
}
