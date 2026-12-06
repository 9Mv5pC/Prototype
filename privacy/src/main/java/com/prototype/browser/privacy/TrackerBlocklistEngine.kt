package com.prototype.browser.privacy

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BlocklistRule(
    val domain: String,
    val category: String,
    val entity: String,
)

@Serializable
data class BlocklistDocument(
    val version: String,
    val license: String,
    val rules: List<BlocklistRule>,
)

sealed interface TrackerVerdict {
    data object Allow : TrackerVerdict
    data class Block(val rule: BlocklistRule, val isAd: Boolean) : TrackerVerdict
}

@Singleton
class TrackerBlocklistEngine(
    private val context: Context?,
    initialRules: List<BlocklistRule> = emptyList(),
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, emptyList())

    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var rulesByDomain: Map<String, BlocklistRule> = initialRules.associateBy { it.domain.lowercase() }
    private val siteAllowlist: MutableSet<String> = Collections.synchronizedSet(HashSet())

    init {
        if (initialRules.isEmpty() && context != null) {
            loadFromDiskOrRaw(context)
        }
    }

    private fun loadFromDiskOrRaw(ctx: Context) {
        val cached = File(ctx.filesDir, CACHED_BLOCKLIST_FILE)
        val rawText = if (cached.exists()) {
            cached.readText()
        } else {
            ctx.resources.openRawResource(R.raw.tracker_blocklist).bufferedReader().use { it.readText() }
        }
        runCatching {
            val doc = json.decodeFromString<BlocklistDocument>(rawText)
            rulesByDomain = doc.rules.associateBy { it.domain.lowercase() }
        }
    }

    fun allowSite(host: String) {
        siteAllowlist.add(DomainUtils.registrableDomain(host))
    }

    fun removeAllowSite(host: String) {
        siteAllowlist.remove(DomainUtils.registrableDomain(host))
    }

    fun isSiteAllowlisted(host: String?): Boolean {
        val reg = DomainUtils.registrableDomain(host)
        return reg.isNotEmpty() && reg in siteAllowlist
    }

    fun ruleCount(): Int = rulesByDomain.size

    fun evaluate(
        requestUrl: String,
        documentUrl: String?,
        blockTrackers: Boolean,
        blockAds: Boolean,
    ): TrackerVerdict {
        if (!blockTrackers && !blockAds) return TrackerVerdict.Allow
        val reqHost = DomainUtils.extractHost(requestUrl) ?: return TrackerVerdict.Allow
        val docHost = DomainUtils.extractHost(documentUrl)
        val reqReg = DomainUtils.registrableDomain(reqHost)
        val docReg = DomainUtils.registrableDomain(docHost)

        // First-party requests and allowlisted sites are not blocked
        if (docReg.isNotEmpty() && reqReg == docReg) return TrackerVerdict.Allow
        if (docReg.isNotEmpty() && docReg in siteAllowlist) return TrackerVerdict.Allow

        val matchedRule = findRuleByHostSuffix(reqHost) ?: return TrackerVerdict.Allow
        val isAd = matchedRule.category.equals("Advertising", ignoreCase = true)
        if (isAd && !blockAds) return TrackerVerdict.Allow
        if (!isAd && !blockTrackers) return TrackerVerdict.Allow
        return TrackerVerdict.Block(rule = matchedRule, isAd = isAd)
    }

    private fun findRuleByHostSuffix(host: String): BlocklistRule? {
        var candidate = host.lowercase()
        while (true) {
            rulesByDomain[candidate]?.let { return it }
            val dot = candidate.indexOf('.')
            if (dot < 0) return null
            candidate = candidate.substring(dot + 1)
        }
    }

    fun applySignedUpdate(payloadJson: String, signatureBase64: String, publicKeyBase64: String): Boolean {
        if (!verifyEd25519Signature(payloadJson.toByteArray(Charsets.UTF_8), signatureBase64, publicKeyBase64)) {
            return false
        }
        val doc = runCatching { json.decodeFromString<BlocklistDocument>(payloadJson) }.getOrNull() ?: return false
        if (doc.rules.isEmpty()) return false
        rulesByDomain = doc.rules.associateBy { it.domain.lowercase() }
        context?.let { File(it.filesDir, CACHED_BLOCKLIST_FILE).writeText(payloadJson) }
        return true
    }

    companion object {
        private const val CACHED_BLOCKLIST_FILE = "tracker_blocklist_updated.json"

        fun verifyEd25519Signature(data: ByteArray, signatureBase64: String, publicKeyBase64: String): Boolean {
            return runCatching {
                val keyBytes = Base64.getDecoder().decode(publicKeyBase64)
                val sigBytes = Base64.getDecoder().decode(signatureBase64)
                val pubKey: PublicKey = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(keyBytes))
                val verifier = Signature.getInstance("Ed25519")
                verifier.initVerify(pubKey)
                verifier.update(data)
                verifier.verify(sigBytes)
            }.getOrDefault(false)
        }
    }
}
