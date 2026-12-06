package com.prototype.browser.security

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.data.crypto.KeystoreCryptoManager
import com.prototype.browser.data.db.VaultCredentialEntity
import com.prototype.browser.data.db.VaultDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject

object PasswordGenerator {
    private const val CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*-_"
    private val rng = SecureRandom()

    fun generate(length: Int = 20): String {
        return buildString(length) {
            repeat(length) {
                append(CHARS[rng.nextInt(CHARS.length)])
            }
        }
    }
}

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val vaultDao: VaultDao,
    private val cryptoManager: KeystoreCryptoManager,
) : ViewModel() {

    val credentials: StateFlow<List<VaultCredentialEntity>> = vaultDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveCredential(origin: String, username: String, passwordPlain: String, notes: String = "") {
        viewModelScope.launch {
            val encrypted = cryptoManager.encryptString(passwordPlain)
            vaultDao.upsert(
                VaultCredentialEntity(
                    origin = origin.trim(),
                    username = username.trim(),
                    encryptedPassword = encrypted,
                    notes = notes.trim(),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun decryptPassword(entity: VaultCredentialEntity): String {
        return runCatching { cryptoManager.decryptString(entity.encryptedPassword) }.getOrDefault("")
    }

    fun deleteCredential(id: Long) {
        viewModelScope.launch { vaultDao.deleteById(id) }
    }

    /**
     * Opt-in k-anonymity password breach check: sends only the first 5 hex chars of SHA-1(password).
     */
    suspend fun checkPasswordBreachedKAnonymity(password: String): Int = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest(password.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02X".format(it) }
        val prefix = digest.substring(0, 5)
        val suffix = digest.substring(5)

        val client = OkHttpClient.Builder().build()
        val req = Request.Builder()
            .url("https://api.pwnedpasswords.com/range/$prefix")
            .header("Add-Padding", "true")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext -1
            val body = resp.body.string()
            val match = body.lineSequence().firstOrNull { it.startsWith(suffix, ignoreCase = true) }
            match?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
        }
    }
}

@Composable
fun VaultScreen(
    credentials: List<VaultCredentialEntity>,
    breachCheckOptIn: Boolean,
    decryptPassword: (VaultCredentialEntity) -> String,
    onSaveCredential: (origin: String, username: String, password: String) -> Unit,
    onDeleteCredential: (Long) -> Unit,
    onBreachCheck: suspend (String) -> Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val clipboard = LocalClipboardManager.current
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedId by remember { mutableStateOf<Long?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var pendingClipboardClear by remember { mutableStateOf(false) }

    // 30s clipboard auto-clear for copied secrets
    LaunchedEffect(pendingClipboardClear) {
        if (pendingClipboardClear) {
            delay(30_000)
            clipboard.setText(AnnotatedString(""))
            pendingClipboardClear = false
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
                text = "Passwords Vault",
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
            PrototypeIconButton(
                iconRes = PrototypeIcons.Plus,
                contentDescription = "Add credential",
                onClick = { showAddDialog = true },
            )
        }

        statusBanner?.let { msg ->
            Text(
                text = msg,
                style = PrototypeTheme.typography.subtitle,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        if (credentials.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrototypeIcon(iconRes = PrototypeIcons.Lock, contentDescription = null, tint = colors.text3)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "No saved credentials", style = PrototypeTheme.typography.h2, color = colors.text1)
                    Text(
                        text = "Passwords are encrypted with Android Keystore AES-256-GCM",
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(credentials, key = { it.id }) { item ->
                    val revealed = revealedId == item.id
                    val secret = remember(revealed, item.id) { if (revealed) decryptPassword(item) else "••••••••••••" }

                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = item.origin, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                                    Text(text = item.username, style = PrototypeTheme.typography.subtitle, color = colors.text2)
                                    Text(text = secret, style = PrototypeTheme.typography.mono, color = colors.text1)
                                }
                                PrototypeIconButton(
                                    iconRes = PrototypeIcons.Trash,
                                    contentDescription = "Delete",
                                    tint = colors.danger,
                                    onClick = { onDeleteCredential(item.id) },
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = if (revealed) "Hide" else "Reveal",
                                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                    modifier = Modifier.clickable { revealedId = if (revealed) null else item.id },
                                )
                                Text(
                                    text = "Copy (30s clear)",
                                    style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                    modifier = Modifier.clickable {
                                        clipboard.setText(AnnotatedString(decryptPassword(item)))
                                        pendingClipboardClear = true
                                        statusBanner = "Copied password (clipboard auto-clears in 30s)"
                                    },
                                )
                                if (breachCheckOptIn) {
                                    var checking by remember { mutableStateOf(false) }
                                    var launchCheck by remember { mutableStateOf(false) }
                                    LaunchedEffect(launchCheck) {
                                        if (launchCheck) {
                                            checking = true
                                            val hits = runCatching { onBreachCheck(decryptPassword(item)) }.getOrDefault(-1)
                                            statusBanner = when {
                                                hits < 0 -> "Breach check failed (offline)"
                                                hits == 0 -> "Not found in known breaches"
                                                else -> "Warning: password appeared $hits times in breaches"
                                            }
                                            checking = false
                                            launchCheck = false
                                        }
                                    }
                                    Text(
                                        text = if (checking) "Checking..." else "Breach check",
                                        style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.warning,
                                        modifier = Modifier.clickable { launchCheck = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var origin by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf(PasswordGenerator.generate()) }

        Dialog(onDismissRequest = { showAddDialog = false }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "Add credential", style = PrototypeTheme.typography.h2, color = colors.text1)
                    VaultInput(value = origin, onValueChange = { origin = it }, placeholder = "Site (e.g. example.org)")
                    VaultInput(value = username, onValueChange = { username = it }, placeholder = "Username / email")
                    VaultInput(value = password, onValueChange = { password = it }, placeholder = "Password")
                    Text(
                        text = "Generate strong password",
                        style = PrototypeTheme.typography.subtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                        modifier = Modifier.clickable { password = PasswordGenerator.generate() },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PrototypeButton(
                            text = "Cancel",
                            onClick = { showAddDialog = false },
                            style = PrototypeButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeButton(
                            text = "Save",
                            enabled = origin.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                            onClick = {
                                onSaveCredential(origin, username, password)
                                showAddDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultInput(value: String, onValueChange: (String) -> Unit, placeholder: String) {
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
