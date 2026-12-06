package com.prototype.browser.terminal

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimulatedBackendTest {

    @Test
    fun `initial filesystem and pwd work accurately`() = runTest {
        val backend = SimulatedBackend()
        val info = backend.createSession(1)
        assertEquals("~", info.pathDisplay)

        val output = mutableListOf<String>()
        backend.execute(
            sessionId = 1,
            line = "pwd",
            emit = { output.add(it.plainText()) },
            onClear = {},
            onExit = {},
            onPathChanged = {},
        )
        assertEquals(listOf("/home/user"), output)
    }

    @Test
    fun `cd mkdir touch and cat operate on virtual filesystem`() = runTest {
        val backend = SimulatedBackend()
        backend.createSession(1)

        var newPath = ""
        val out = mutableListOf<String>()
        backend.execute(1, "mkdir projects", { out.add(it.plainText()) }, {}, {}, { newPath = it })
        backend.execute(1, "cd projects", { out.add(it.plainText()) }, {}, {}, { newPath = it })
        assertEquals("~/projects", newPath)

        backend.execute(1, "touch plan.md", { out.add(it.plainText()) }, {}, {}, {})
        backend.execute(1, "ls", { out.add(it.plainText()) }, {}, {}, {})
        assertTrue(out.last().contains("plan.md"))

        backend.execute(1, "cd ../Downloads", { out.add(it.plainText()) }, {}, {}, { newPath = it })
        assertEquals("~/Downloads", newPath)
        out.clear()
        backend.execute(1, "cat readme.txt", { out.add(it.plainText()) }, {}, {}, {})
        assertTrue(out.first().contains("Welcome to Fumux"))
    }

    @Test
    fun `tab completion resolves single command or multiple matches`() {
        val backend = SimulatedBackend()
        backend.createSession(1)

        val single = backend.tabComplete(1, "neof")
        assertTrue(single is TabCompletionResult.ReplaceInput)
        assertEquals("neofetch ", (single as TabCompletionResult.ReplaceInput).newInput)

        val multi = backend.tabComplete(1, "p")
        assertTrue(multi is TabCompletionResult.Candidates)
        val options = (multi as TabCompletionResult.Candidates).options
        assertTrue(options.contains("pwd"))
        assertTrue(options.contains("ping"))
    }

    @Test
    fun `interrupt stops streaming ping output cleanly`() = runTest {
        val backend = SimulatedBackend()
        backend.createSession(2)

        val out = mutableListOf<String>()
        val job = async {
            backend.execute(2, "ping example.com", { out.add(it.plainText()) }, {}, {}, {})
        }
        delay(100)
        backend.interrupt(2)
        job.await()

        assertEquals(1, out.size)
        assertTrue(out.first().startsWith("PING example.com"))
    }

    @Test
    fun `isolated sessions maintain separate working directories`() = runTest {
        val backend = SimulatedBackend()
        backend.createSession(10)
        backend.createSession(20)

        var path10 = "~"
        var path20 = "~"
        backend.execute(10, "cd Documents", {}, {}, {}, { path10 = it })
        backend.execute(20, "pwd", {}, {}, {}, { path20 = it })

        assertEquals("~/Documents", path10)
        assertEquals("~", backend.currentPathDisplay(20))
    }
}
