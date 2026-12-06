package com.prototype.browser.downloads

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaResolverAndTemplateTest {

    @Test
    fun filenameTemplateExpandsAndSanitizesTraversal() {
        val rendered = FilenameTemplateEngine.render(
            template = "{title} - {quality}",
            title = "../../Coastal/Trails: Part 1",
            quality = "1080p",
            ext = "MP4",
        )
        assertTrue(!rendered.contains(".."))
        assertTrue(!rendered.contains("/"))
        assertTrue(rendered.endsWith(".mp4"))
    }

    @Test
    fun resolverScrapesHtmlMediaAndDeduplicates() = runTest {
        val server = MockWebServer()
        // 1. HEAD response (must have empty body)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html"),
        )
        // 2. GET response with HTML body
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody(
                    """
                    <html>
                      <head>
                        <title>Sample Page</title>
                        <meta property="og:video" content="/video/clip.mp4" />
                        <meta property="og:image" content="/img/cover.jpg" />
                      </head>
                      <body>
                        <video src="/video/clip.mp4"></video>
                        <img src="/img/cover.jpg" />
                        <img src="/img/second.png" />
                        <a href="/docs/guide.pdf">Guide PDF</a>
                      </body>
                    </html>
                    """.trimIndent(),
                ),
        )
        server.start()
        try {
            val resolver = RealMediaResolver()
            val bundle = resolver.resolve(server.url("/page").toString())
            assertEquals("Sample Page", bundle.pageTitle)
            assertEquals(4, bundle.items.size)
            assertEquals(1, bundle.items.count { it.kind == MediaKind.VIDEO })
            assertEquals(2, bundle.items.count { it.kind == MediaKind.IMAGE })
            assertEquals(1, bundle.items.count { it.kind == MediaKind.DOCUMENT })
        } finally {
            server.shutdown()
        }
    }
}
