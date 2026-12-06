package com.prototype.browser.browser.webview

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme

sealed interface ExternalIntentValidation {
    data class AllowedWithConfirm(val uriString: String, val scheme: String) : ExternalIntentValidation
    data class Blocked(val reason: String) : ExternalIntentValidation
}

/**
 * Parses and validates external schemes (`tel:`, `mailto:`, `sms:`, `geo:`, `intent://`, custom schemes).
 * Blocks `file://` and `content://` from web content and strips dangerous extras/selectors from `intent://`.
 */
object ExternalIntentValidator {
    private val BLOCKED_SCHEMES = setOf("file", "content", "javascript", "vbscript")
    private val SCHEME_PREFIX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):.*")

    fun validate(rawUrl: String): ExternalIntentValidation {
        val trimmed = rawUrl.trim()
        val match = SCHEME_PREFIX.matchEntire(trimmed)
            ?: return ExternalIntentValidation.Blocked("Malformed link")
        val scheme = match.groupValues[1].lowercase()
        if (scheme in BLOCKED_SCHEMES) {
            return ExternalIntentValidation.Blocked("Scheme '$scheme' is blocked from web pages")
        }
        if (scheme == "intent") {
            if (trimmed.contains("component=", ignoreCase = true) ||
                trimmed.contains(";Sel=", ignoreCase = true) ||
                trimmed.contains("scheme=file", ignoreCase = true) ||
                trimmed.contains("scheme=content", ignoreCase = true)
            ) {
                return ExternalIntentValidation.Blocked("Targeted or unsafe intent URI blocked")
            }
        }
        return ExternalIntentValidation.AllowedWithConfirm(uriString = trimmed, scheme = scheme)
    }

    fun toSafeIntent(validation: ExternalIntentValidation.AllowedWithConfirm): Intent? {
        if (validation.scheme == "intent") {
            val parsedIntent = runCatching { Intent.parseUri(validation.uriString, Intent.URI_INTENT_SCHEME) }.getOrNull()
                ?: return null
            if (parsedIntent.component != null || parsedIntent.selector != null) return null
            val dataScheme = parsedIntent.data?.scheme?.lowercase()
            if (dataScheme in BLOCKED_SCHEMES) return null
            parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
            parsedIntent.replaceExtras(android.os.Bundle())
            return parsedIntent
        }
        val uri = runCatching { Uri.parse(validation.uriString) }.getOrNull() ?: return null
        return Intent(Intent.ACTION_VIEW, uri).apply {
            if (validation.scheme !in setOf("tel", "mailto", "sms", "smsto", "geo")) {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
        }
    }
}

sealed interface WebDialogRequest {
    data class JsAlert(val url: String, val message: String, val result: JsResult, val showBlockOption: Boolean) : WebDialogRequest
    data class JsConfirm(val url: String, val message: String, val result: JsResult, val showBlockOption: Boolean) : WebDialogRequest
    data class JsPrompt(
        val url: String,
        val message: String,
        val defaultValue: String,
        val result: JsPromptResult,
        val showBlockOption: Boolean,
    ) : WebDialogRequest
    data class HttpAuth(val host: String, val realm: String, val handler: HttpAuthHandler) : WebDialogRequest
    data class ExternalAppConfirm(val validation: ExternalIntentValidation.AllowedWithConfirm) : WebDialogRequest
}

@Composable
fun WebDialogHost(
    request: WebDialogRequest?,
    onBlockFurtherDialogs: () -> Unit,
    onLaunchExternalIntent: (Intent) -> Unit,
    onDismiss: () -> Unit,
) {
    if (request == null) return
    val colors = PrototypeTheme.colors

    Dialog(
        onDismissRequest = {
            when (request) {
                is WebDialogRequest.JsAlert -> request.result.cancel()
                is WebDialogRequest.JsConfirm -> request.result.cancel()
                is WebDialogRequest.JsPrompt -> request.result.cancel()
                is WebDialogRequest.HttpAuth -> request.handler.cancel()
                is WebDialogRequest.ExternalAppConfirm -> Unit
            }
            onDismiss()
        },
    ) {
        Surface(
            shape = RoundedCornerShape(PrototypeRadii.r24),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (request) {
                    is WebDialogRequest.JsAlert -> {
                        var blockMore by remember { mutableStateOf(false) }
                        Text(text = request.url, style = PrototypeTheme.typography.caption, color = colors.text3, maxLines = 1)
                        Text(text = request.message, style = PrototypeTheme.typography.body, color = colors.text1)
                        if (request.showBlockOption) {
                            BlockDialogsRow(checked = blockMore, onCheckedChange = { blockMore = it })
                        }
                        PrototypeButton(
                            text = "OK",
                            onClick = {
                                if (blockMore) onBlockFurtherDialogs()
                                request.result.confirm()
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is WebDialogRequest.JsConfirm -> {
                        var blockMore by remember { mutableStateOf(false) }
                        Text(text = request.url, style = PrototypeTheme.typography.caption, color = colors.text3, maxLines = 1)
                        Text(text = request.message, style = PrototypeTheme.typography.body, color = colors.text1)
                        if (request.showBlockOption) {
                            BlockDialogsRow(checked = blockMore, onCheckedChange = { blockMore = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrototypeButton(
                                text = "Cancel",
                                onClick = {
                                    if (blockMore) onBlockFurtherDialogs()
                                    request.result.cancel()
                                    onDismiss()
                                },
                                style = PrototypeButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            PrototypeButton(
                                text = "OK",
                                onClick = {
                                    if (blockMore) onBlockFurtherDialogs()
                                    request.result.confirm()
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    is WebDialogRequest.JsPrompt -> {
                        var input by remember { mutableStateOf(request.defaultValue) }
                        var blockMore by remember { mutableStateOf(false) }
                        Text(text = request.url, style = PrototypeTheme.typography.caption, color = colors.text3, maxLines = 1)
                        Text(text = request.message, style = PrototypeTheme.typography.body, color = colors.text1)
                        DialogTextBox(value = input, onValueChange = { input = it }, placeholder = "Response")
                        if (request.showBlockOption) {
                            BlockDialogsRow(checked = blockMore, onCheckedChange = { blockMore = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrototypeButton(
                                text = "Cancel",
                                onClick = {
                                    if (blockMore) onBlockFurtherDialogs()
                                    request.result.cancel()
                                    onDismiss()
                                },
                                style = PrototypeButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            PrototypeButton(
                                text = "OK",
                                onClick = {
                                    if (blockMore) onBlockFurtherDialogs()
                                    request.result.confirm(input)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    is WebDialogRequest.HttpAuth -> {
                        var user by remember { mutableStateOf("") }
                        var pass by remember { mutableStateOf("") }
                        Text(text = "Sign in to ${request.host}", style = PrototypeTheme.typography.h2, color = colors.text1)
                        if (request.realm.isNotBlank()) {
                            Text(text = request.realm, style = PrototypeTheme.typography.subtitle, color = colors.text2)
                        }
                        DialogTextBox(value = user, onValueChange = { user = it }, placeholder = "Username")
                        DialogTextBox(value = pass, onValueChange = { pass = it }, placeholder = "Password", isPassword = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrototypeButton(
                                text = "Cancel",
                                onClick = {
                                    request.handler.cancel()
                                    onDismiss()
                                },
                                style = PrototypeButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            PrototypeButton(
                                text = "Sign in",
                                onClick = {
                                    request.handler.proceed(user, pass)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    is WebDialogRequest.ExternalAppConfirm -> {
                        Text(text = "Open in another app?", style = PrototypeTheme.typography.h2, color = colors.text1)
                        Text(
                            text = "This page wants to open ${request.validation.scheme}: link (${request.validation.uriString}).",
                            style = PrototypeTheme.typography.subtitle,
                            color = colors.text2,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrototypeButton(
                                text = "Cancel",
                                onClick = onDismiss,
                                style = PrototypeButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            PrototypeButton(
                                text = "Open",
                                onClick = {
                                    ExternalIntentValidator.toSafeIntent(request.validation)?.let(onLaunchExternalIntent)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockDialogsRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = PrototypeTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(
            text = "Prevent this page from creating additional dialogs",
            style = PrototypeTheme.typography.subtitle,
            color = colors.text2,
        )
    }
}

@Composable
private fun DialogTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
) {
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
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
