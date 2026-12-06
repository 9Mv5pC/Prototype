package com.prototype.browser.security

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PrivateDnsStatus(
    val active: Boolean,
    val serverName: String?,
    val label: String,
)

@Singleton
class DnsStatusInspector @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun getSystemPrivateDnsStatus(): PrivateDnsStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return PrivateDnsStatus(active = false, serverName = null, label = "System Private DNS requires Android 9+")
        }
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return PrivateDnsStatus(false, null, "Unavailable")
        val network = cm.activeNetwork ?: return PrivateDnsStatus(false, null, "Offline")
        val lp = cm.getLinkProperties(network) ?: return PrivateDnsStatus(false, null, "Unknown")
        val isActive = lp.isPrivateDnsActive
        val host = lp.privateDnsServerName
        val label = when {
            isActive && !host.isNullOrBlank() -> "Strict: $host"
            isActive -> "Automatic (DNS-over-TLS active)"
            else -> "Off (standard system DNS)"
        }
        return PrivateDnsStatus(active = isActive, serverName = host, label = label)
    }
}
