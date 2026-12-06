package com.prototype.browser.downloads

import com.prototype.browser.security.DownloadRiskClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

enum class MediaKind(val groupLabel: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Images"),
    DOCUMENT("Documents"),
}

data class ResolvedMediaItem(
    val id: String,
    val url: String,
    val title: String,
    val kind: MediaKind,
    val formatLabel: String,
    val qualityLabel: String = "Original",
    val sizeBytes: Long = 0L,
)

data class ResolvedMediaBundle(
    val sourceUrl: String,
    val host: String,
    val pageTitle: String,
    val items: List<ResolvedMediaItem>,
    val drmDetected: Boolean = false,
)

interface SiteMediaExtractor {
    fun canHandle(url: String): Boolean
    suspend fun extract(url: String): ResolvedMediaBundle?
}

interface MediaResolver {
    suspend fun resolve(url: String, enableSiteExtractors: Boolean = false): ResolvedMediaBundle
}

@Singleton
class RealMediaResolver @Inject constructor() : MediaResolver {

    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .build()

    override suspend fun resolve(url: String, enableSiteExtractors: Boolean): ResolvedMediaBundle = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "Enter a valid http:// or https:// link"
        }

        val headReq = Request.Builder().url(cleanUrl).head().build()
        val headInfo = runCatching {
            client.newCall(headReq).execute().use { resp ->
                Triple(
                    resp.header("Content-Type").orEmpty().lowercase(),
                    resp.header("Content-Length")?.toLongOrNull() ?: 0L,
                    resp.isSuccessful,
                )
            }
        }.getOrNull()

        val contentType = headInfo?.first.orEmpty()
        val contentLength = headInfo?.second ?: 0L
        val host = cleanUrl.substringAfter("://").substringBefore('/').removePrefix("www.")

        if (contentType.isNotEmpty() && !contentType.contains("text/html") && !contentType.contains("application/xhtml")) {
            val kind = classifyMimeOrExt(contentType, cleanUrl)
            val ext = inferFormatLabel(contentType, cleanUrl)
            val fileTitle = cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { host }
            return@withContext ResolvedMediaBundle(
                sourceUrl = cleanUrl,
                host = host,
                pageTitle = fileTitle,
                items = listOf(
                    ResolvedMediaItem(
                        id = "direct-0",
                        url = cleanUrl,
                        title = fileTitle,
                        kind = kind,
                        formatLabel = ext,
                        sizeBytes = contentLength,
                    ),
                ),
            )
        }

        // Scrape HTML page
        val getReq = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) Prototype/1.0")
            .build()
        val html = client.newCall(getReq).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} while reading page")
            resp.body.string()
        }
        parseHtml(cleanUrl, host, html)
    }

    internal fun parseHtml(baseUrl: String, host: String, html: String): ResolvedMediaBundle {
        val doc = Jsoup.parse(html, baseUrl)
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() }
            ?: doc.title().takeIf { it.isNotBlank() }
            ?: host
        val drmDetected = html.contains("com.widevine.alpha", ignoreCase = true) ||
            html.contains("requestMediaKeySystemAccess", ignoreCase = true)

        val seenUrls = LinkedHashSet<String>()
        val items = mutableListOf<ResolvedMediaItem>()
        var idx = 0

        fun addItem(rawHref: String, itemTitle: String, kind: MediaKind, formatOverride: String? = null) {
            val abs = rawHref.trim()
            if (!abs.startsWith("http://") && !abs.startsWith("https://")) return
            if (!seenUrls.add(abs)) return
            val fmt = formatOverride ?: inferFormatLabel("", abs)
            items.add(
                ResolvedMediaItem(
                    id = "item-${idx++}",
                    url = abs,
                    title = itemTitle.ifBlank { abs.substringAfterLast('/').substringBefore('?') }.ifBlank { title },
                    kind = kind,
                    formatLabel = fmt,
                ),
            )
        }

        doc.select("meta[property=og:video], meta[property=og:video:url]").forEach {
            addItem(it.absUrl("content"), title, MediaKind.VIDEO)
        }
        doc.select("video, video > source").forEach { el ->
            val src = el.absUrl("src")
            if (src.isNotBlank()) addItem(src, title, MediaKind.VIDEO)
        }
        doc.select("meta[property=og:audio], audio, audio > source").forEach { el ->
            val src = if (el.tagName() == "meta") el.absUrl("content") else el.absUrl("src")
            if (src.isNotBlank()) addItem(src, title, MediaKind.AUDIO)
        }
        doc.select("meta[property=og:image]").forEach {
            addItem(it.absUrl("content"), title, MediaKind.IMAGE)
        }
        doc.select("img[src]").forEach { el ->
            val src = el.absUrl("src")
            val alt = el.attr("alt")
            if (src.isNotBlank() && !src.endsWith(".svg", ignoreCase = true)) {
                addItem(src, alt.ifBlank { "Image ${idx + 1}" }, MediaKind.IMAGE)
            }
        }
        val docExts = setOf("pdf", "zip", "txt", "csv", "json", "epub", "mp4", "webm", "mp3", "m4a", "opus", "flac", "jpg", "jpeg", "png", "webp")
        doc.select("a[href]").forEach { el ->
            val href = el.absUrl("href")
            val ext = href.substringAfterLast('.', "").substringBefore('?').lowercase()
            if (ext in docExts) {
                val kind = classifyMimeOrExt("", href)
                addItem(href, el.text().ifBlank { href.substringAfterLast('/') }, kind, ext.uppercase())
            }
        }

        return ResolvedMediaBundle(
            sourceUrl = baseUrl,
            host = host,
            pageTitle = title,
            items = items,
            drmDetected = drmDetected,
        )
    }

    private fun classifyMimeOrExt(mime: String, url: String): MediaKind {
        val ext = url.substringAfterLast('.', "").substringBefore('?').lowercase()
        return when {
            mime.startsWith("video/") || ext in setOf("mp4", "webm", "mkv", "mov") -> MediaKind.VIDEO
            mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "opus", "flac", "ogg", "wav") -> MediaKind.AUDIO
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif") -> MediaKind.IMAGE
            else -> MediaKind.DOCUMENT
        }
    }

    private fun inferFormatLabel(mime: String, url: String): String {
        val ext = url.substringAfterLast('.', "").substringBefore('?').substringBefore('#').uppercase()
        if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) {
            return if (ext == "JPEG") "JPG" else ext
        }
        return when {
            mime.contains("mp4") -> "MP4"
            mime.contains("webm") -> "WebM"
            mime.contains("mpeg") -> "MP3"
            mime.contains("png") -> "PNG"
            mime.contains("webp") -> "WebP"
            mime.contains("jpeg") -> "JPG"
            mime.contains("pdf") -> "PDF"
            else -> "BIN"
        }
    }
}

object FilenameTemplateEngine {
    fun render(template: String, title: String, quality: String, ext: String): String {
        val safeTitle = title.trim().take(48).ifBlank { "download" }
        val expanded = template
            .ifBlank { "{title}" }
            .replace("{title}", safeTitle)
            .replace("{quality}", quality.ifBlank { "default" })
        val sanitized = DownloadRiskClassifier.sanitizeFileName(expanded)
        val cleanExt = ext.lowercase().trim('.').ifBlank { "bin" }
        return if (sanitized.endsWith(".$cleanExt", ignoreCase = true)) sanitized else "$sanitized.$cleanExt"
    }
}
