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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.data.db.SitePermissionDao
import com.prototype.browser.data.db.SitePermissionEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

enum class SitePermissionGrant { ASK, ALLOW, DENY }

data class PermissionPromptRequest(
    val origin: String,
    val permissionType: String,
    val onDecision: (allow: Boolean, rememberForSite: Boolean) -> Unit,
)

@Singleton
class PermissionFirewall @Inject constructor(
    private val sitePermissionDao: SitePermissionDao,
) {
    fun observeAll(): Flow<List<SitePermissionEntity>> = sitePermissionDao.observeAll()

    suspend fun getSavedGrant(origin: String, permissionType: String): SitePermissionGrant {
        val raw = sitePermissionDao.getPermission(origin, permissionType)?.grantState ?: return SitePermissionGrant.ASK
        return runCatching { SitePermissionGrant.valueOf(raw) }.getOrDefault(SitePermissionGrant.ASK)
    }

    suspend fun saveGrant(origin: String, permissionType: String, grant: SitePermissionGrant) {
        sitePermissionDao.upsert(
            SitePermissionEntity(
                origin = origin,
                permissionType = permissionType,
                grantState = grant.name,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun clearOrigin(origin: String) {
        sitePermissionDao.deleteForOrigin(origin)
    }

    suspend fun clearAll() {
        sitePermissionDao.deleteAll()
    }
}

@Composable
fun SitePermissionPromptDialog(
    request: PermissionPromptRequest?,
    onDismiss: () -> Unit,
) {
    if (request == null) return
    val colors = PrototypeTheme.colors
    Dialog(onDismissRequest = {
        request.onDecision(false, false)
        onDismiss()
    }) {
        Surface(
            shape = RoundedCornerShape(PrototypeRadii.r24),
            color = colors.surface1,
            border = BorderStroke(1.dp, colors.border),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${request.origin} wants to access ${request.permissionType}",
                    style = PrototypeTheme.typography.h2,
                    color = colors.text1,
                )
                Text(
                    text = "Default policy is Ask. Choose whether to allow once, remember for this site, or deny.",
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                )
                Spacer(modifier = Modifier.height(6.dp))
                PrototypeButton(
                    text = "Allow once",
                    onClick = {
                        request.onDecision(true, false)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrototypeButton(
                    text = "Allow for this site",
                    onClick = {
                        request.onDecision(true, true)
                        onDismiss()
                    },
                    style = PrototypeButtonStyle.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                PrototypeButton(
                    text = "Deny",
                    onClick = {
                        request.onDecision(false, true)
                        onDismiss()
                    },
                    style = PrototypeButtonStyle.DANGER,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun SitePermissionsScreen(
    permissions: List<SitePermissionEntity>,
    onRevokeOrigin: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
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
                text = "Site permissions",
                style = PrototypeTheme.typography.h2,
                color = colors.text1,
                modifier = Modifier.weight(1f),
            )
            if (permissions.isNotEmpty()) {
                PrototypeIconButton(
                    iconRes = PrototypeIcons.Trash,
                    contentDescription = "Reset all",
                    tint = colors.danger,
                    onClick = onClearAll,
                )
            }
        }

        if (permissions.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "All sites are using the default Ask policy",
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(permissions, key = { "${it.origin}-${it.permissionType}" }) { item ->
                    PrototypeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.origin, style = PrototypeTheme.typography.bodyMedium, color = colors.text1)
                                Text(
                                    text = "${item.permissionType} · ${item.grantState}",
                                    style = PrototypeTheme.typography.subtitle,
                                    color = colors.text2,
                                )
                            }
                            Text(
                                text = "Reset",
                                style = PrototypeTheme.typography.subtitle,
                                color = colors.danger,
                                modifier = Modifier.clickable { onRevokeOrigin(item.origin) },
                            )
                        }
                    }
                }
            }
        }
    }
}
