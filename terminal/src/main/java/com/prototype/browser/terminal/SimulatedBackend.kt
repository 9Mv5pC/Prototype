package com.prototype.browser.terminal

import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Simulated POSIX-like shell backend ported faithfully from the Prototype Fumux specification.
 * Supports isolated per-session working directories, an in-memory virtual file tree, command history,
 * tab completion, and interruptible streaming commands (`pkg install`, `ping`).
 */
@Singleton
class SimulatedBackend @Inject constructor() : ShellBackend {

    override val backendLabel: String = "Simulated"
    override val isSimulated: Boolean = true

    private sealed interface FsNode {
        data class Dir(val children: MutableMap<String, FsNode> = linkedMapOf()) : FsNode
        data class File(var content: String) : FsNode
    }

    private data class VirtualSession(
        val cwd: MutableList<String>,
        val history: MutableList<String> = mutableListOf(),
        val interrupted: AtomicBoolean = AtomicBoolean(false),
    )

    private val lineIdGen = AtomicLong(1L)
    private val sessions = ConcurrentHashMap<Int, VirtualSession>()

    // Shared in-memory VFS root matching the prototype FS tree.
    private val rootDir = FsNode.Dir(
        linkedMapOf(
            "home" to FsNode.Dir(
                linkedMapOf(
                    "user" to FsNode.Dir(
                        linkedMapOf(
                            "Downloads" to FsNode.Dir(
                                linkedMapOf(
                                    "readme.txt" to FsNode.File(
                                        "Welcome to Fumux. Files saved from Prototype appear here.",
                                    ),
                                ),
                            ),
                            "Documents" to FsNode.Dir(
                                linkedMapOf(
                                    "notes.md" to FsNode.File("# Notes\n- ship the prototype"),
                                ),
                            ),
                            "storage" to FsNode.Dir(),
                            "hello.sh" to FsNode.File("echo hello"),
                        ),
                    ),
                ),
            ),
        ),
    )

    private fun nextId(): Long = lineIdGen.getAndIncrement()

    override fun createSession(sessionId: Int): ShellSessionInfo {
        val state = VirtualSession(cwd = HOME_PARTS.toMutableList())
        sessions[sessionId] = state
        return ShellSessionInfo(
            sessionId = sessionId,
            pathDisplay = formatPath(state.cwd),
            initialLines = listOf(
                TerminalLine(
                    id = nextId(),
                    spans = listOf(
                        TerminalSpan("Fumux 1.0 · type ", TerminalColorRole.DIM),
                        TerminalSpan("help", TerminalColorRole.TEXT, bold = true),
                        TerminalSpan(" to list commands", TerminalColorRole.DIM),
                    ),
                ),
            ),
        )
    }

    override fun destroySession(sessionId: Int) {
        sessions[sessionId]?.interrupted?.set(true)
        sessions.remove(sessionId)
    }

    override fun currentPathDisplay(sessionId: Int): String {
        val state = sessions[sessionId] ?: return "~"
        return formatPath(state.cwd)
    }

    override fun interrupt(sessionId: Int) {
        sessions[sessionId]?.interrupted?.set(true)
    }

    override fun tabComplete(sessionId: Int, input: String): TabCompletionResult {
        val state = sessions[sessionId] ?: return TabCompletionResult.NoMatch
        val hasTrailingSpace = input.endsWith(" ")
        val parts = if (input.isBlank()) {
            listOf("")
        } else {
            val split = input.trimStart().split(Regex("\\s+")).toMutableList()
            if (hasTrailingSpace) split.add("")
            split
        }
        val last = parts.lastOrNull().orEmpty()
        val isFirstToken = parts.size <= 1
        val pool: List<String> = if (isFirstToken) {
            COMMANDS
        } else {
            val dir = walkDir(state.cwd)
            dir?.children?.keys?.toList().orEmpty()
        }
        val matches = pool.filter { it.startsWith(last) }
        return when {
            matches.size == 1 -> {
                val updated = parts.dropLast(1) + matches.first()
                val joined = updated.joinToString(" ") + if (isFirstToken) " " else ""
                TabCompletionResult.ReplaceInput(joined)
            }
            matches.size > 1 -> TabCompletionResult.Candidates(matches)
            else -> TabCompletionResult.NoMatch
        }
    }

    override suspend fun execute(
        sessionId: Int,
        line: String,
        emit: suspend (TerminalLine) -> Unit,
        onClear: () -> Unit,
        onExit: () -> Unit,
        onPathChanged: (String) -> Unit,
    ) {
        val state = sessions.getOrPut(sessionId) {
            VirtualSession(cwd = HOME_PARTS.toMutableList())
        }
        state.interrupted.set(false)
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return
        state.history.add(trimmed)

        val args = trimmed.split(Regex("\\s+"))
        val cmd = args[0]

        suspend fun out(vararg spans: TerminalSpan) {
            emit(TerminalLine(id = nextId(), spans = spans.toList()))
        }

        suspend fun outText(text: String, role: TerminalColorRole = TerminalColorRole.TEXT) {
            out(TerminalSpan(text, role))
        }

        val currentDir = walkDir(state.cwd)

        when (cmd) {
            "help" -> out(
                TerminalSpan("Commands: ", TerminalColorRole.DIM),
                TerminalSpan(COMMANDS.joinToString(" "), TerminalColorRole.TEXT),
            )
            "pwd" -> outText("/" + state.cwd.joinToString("/"))
            "whoami" -> outText("user")
            "hostname" -> outText("fumux")
            "date" -> {
                val formatted = SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US).format(Date())
                outText(formatted)
            }
            "uptime" -> outText(" 14:02:11 up 3 days,  4:21,  1 user,  load average: 0.12, 0.08, 0.05")
            "clear" -> onClear()
            "exit" -> onExit()
            "uname" -> outText("Linux fumux 6.1.0-prototype #1 SMP aarch64 GNU/Linux")
            "free" -> {
                outText("               total        used        free")
                outText("Mem:           7.6Gi       2.1Gi       3.9Gi")
                outText("Swap:          2.0Gi          0B       2.0Gi")
            }
            "df" -> {
                outText("Filesystem      Size  Used Avail Use% Mounted on")
                outText("/dev/root       58G   21G   37G  36% /")
                outText("storage         64G   30G   34G  47% /storage")
            }
            "python" -> outText("Python 3.12.3")
            "node" -> outText("v20.11.1")
            "git" -> outText("git version 2.43.0")
            "ffmpeg" -> outText("ffmpeg version 6.1.1 (prototype build)")
            "yt-dlp" -> outText("2025.01.15")
            "history" -> {
                state.history.forEachIndexed { idx, entry ->
                    out(
                        TerminalSpan("${(idx + 1).toString().padStart(4)}  ", TerminalColorRole.DIM),
                        TerminalSpan(entry, TerminalColorRole.TEXT),
                    )
                }
            }
            "echo" -> {
                val payload = trimmed.removePrefix("echo").trimStart()
                outText(payload)
            }
            "ls" -> {
                if (currentDir == null) return
                val entries = synchronized(rootDir) { currentDir.children.entries.toList() }
                val longFormat = args.contains("-la") || args.contains("-l") || args.contains("-al")
                if (longFormat) {
                    outText("total ${entries.size * 4}")
                    entries.forEach { (name, node) ->
                        val isDir = node is FsNode.Dir
                        val perm = if (isDir) "drwxr-xr-x" else "-rw-r--r--"
                        val size = if (node is FsNode.File) node.content.length else 4096
                        val displayName = if (isDir) "$name/" else name
                        out(
                            TerminalSpan("$perm 1 user user ${size.toString().padStart(5)} Dec  6 09:12 ", TerminalColorRole.TEXT),
                            TerminalSpan(
                                displayName,
                                if (isDir) TerminalColorRole.PATH_BLUE else TerminalColorRole.TEXT,
                            ),
                        )
                    }
                } else {
                    if (entries.isEmpty()) {
                        outText("")
                    } else {
                        val spans = mutableListOf<TerminalSpan>()
                        entries.forEachIndexed { i, (name, node) ->
                            val isDir = node is FsNode.Dir
                            if (i > 0) spans.add(TerminalSpan("  "))
                            spans.add(
                                TerminalSpan(
                                    text = if (isDir) "$name/" else name,
                                    colorRole = if (isDir) TerminalColorRole.PATH_BLUE else TerminalColorRole.TEXT,
                                ),
                            )
                        }
                        out(*spans.toTypedArray())
                    }
                }
            }
            "cd" -> {
                val targetParts = if (args.size > 1) {
                    normalizePath(state.cwd, args[1])
                } else {
                    HOME_PARTS.toMutableList()
                }
                val dest = walkDir(targetParts)
                if (dest != null) {
                    state.cwd.clear()
                    state.cwd.addAll(targetParts)
                    onPathChanged(formatPath(state.cwd))
                } else {
                    val arg = args.getOrElse(1) { "" }
                    outText("fumux: cd: $arg: No such file or directory", TerminalColorRole.ERROR)
                }
            }
            "mkdir" -> {
                val name = args.getOrNull(1)
                if (name.isNullOrBlank()) {
                    outText("mkdir: missing operand", TerminalColorRole.ERROR)
                } else if (currentDir != null) {
                    synchronized(rootDir) {
                        if (!currentDir.children.containsKey(name)) {
                            currentDir.children[name] = FsNode.Dir()
                        }
                    }
                }
            }
            "touch" -> {
                val name = args.getOrNull(1)
                if (name.isNullOrBlank()) {
                    outText("touch: missing operand", TerminalColorRole.ERROR)
                } else if (currentDir != null) {
                    synchronized(rootDir) {
                        if (!currentDir.children.containsKey(name)) {
                            currentDir.children[name] = FsNode.File("")
                        }
                    }
                }
            }
            "cat" -> {
                val name = args.getOrNull(1)
                val node = if (name != null) synchronized(rootDir) { currentDir?.children?.get(name) } else null
                if (node is FsNode.File) {
                    node.content.split('\n').forEach { fileLine -> outText(fileLine) }
                } else {
                    outText("cat: ${name.orEmpty()}: No such file or directory", TerminalColorRole.ERROR)
                }
            }
            "neofetch" -> {
                out(
                    TerminalSpan(" ╭──────────╮   ", TerminalColorRole.PATH_BLUE),
                    TerminalSpan("user", TerminalColorRole.PROMPT_GREEN),
                    TerminalSpan("@", TerminalColorRole.TEXT),
                    TerminalSpan("fumux", TerminalColorRole.PROMPT_GREEN),
                )
                out(
                    TerminalSpan(" │ ❯_ Fumux │   ", TerminalColorRole.PATH_BLUE),
                    TerminalSpan("OS: Fumux Linux aarch64", TerminalColorRole.TEXT),
                )
                out(
                    TerminalSpan(" ╰──────────╯   ", TerminalColorRole.PATH_BLUE),
                    TerminalSpan("Kernel: 6.1.0-prototype", TerminalColorRole.TEXT),
                )
                outText("                 Shell: fsh 1.0")
                outText("                 Memory: 2.1GiB / 7.6GiB")
            }
            "pkg" -> {
                val sub = args.getOrNull(1)
                val pkgName = args.getOrNull(2)
                when {
                    sub == "list" -> outText("python  node  git  ffmpeg  yt-dlp  curl")
                    sub == "install" && !pkgName.isNullOrBlank() -> {
                        for (step in 1..5) {
                            if (state.interrupted.get()) return
                            delay(220)
                            if (state.interrupted.get()) return
                            val filled = "█".repeat(step * 2)
                            val empty = "░".repeat(10 - step * 2)
                            out(
                                TerminalSpan("[$filled$empty] ", TerminalColorRole.WARN),
                                TerminalSpan("${step * 20}% $pkgName", TerminalColorRole.TEXT),
                            )
                        }
                        outText("Installed $pkgName", TerminalColorRole.PROMPT_GREEN)
                    }
                    else -> outText("usage: pkg install <name> | pkg list")
                }
            }
            "ping" -> {
                val host = args.getOrNull(1)
                if (host.isNullOrBlank()) {
                    outText("usage: ping <host>")
                } else {
                    outText("PING $host (93.184.216.34): 56 data bytes")
                    for (seq in 0 until 4) {
                        if (state.interrupted.get()) return
                        delay(280)
                        if (state.interrupted.get()) return
                        val rtt = String.format(Locale.US, "%.1f", 18.0 + Random.nextDouble() * 9.0)
                        outText("64 bytes from 93.184.216.34: icmp_seq=$seq ttl=56 time=$rtt ms")
                    }
                    outText("4 packets transmitted, 4 received, 0% packet loss", TerminalColorRole.DIM)
                }
            }
            "curl" -> {
                val url = args.getOrNull(1)
                if (url.isNullOrBlank()) {
                    outText("usage: curl <url>")
                } else {
                    outText("HTTP/2 200")
                    outText("content-type: text/html")
                    outText("")
                    outText("<html><title>$url</title></html>")
                }
            }
            else -> outText("fumux: $cmd: command not found", TerminalColorRole.ERROR)
        }
    }

    private fun walkDir(parts: List<String>): FsNode.Dir? {
        var cur: FsNode = rootDir
        for (segment in parts) {
            val dir = cur as? FsNode.Dir ?: return null
            val child = synchronized(rootDir) { dir.children[segment] } ?: return null
            cur = child
        }
        return cur as? FsNode.Dir
    }

    private fun normalizePath(cwd: List<String>, rawPath: String): MutableList<String> {
        val acc = if (rawPath.startsWith("/")) mutableListOf() else cwd.toMutableList()
        for (segment in rawPath.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (acc.isNotEmpty()) acc.removeAt(acc.lastIndex)
                "~" -> {
                    acc.clear()
                    acc.addAll(HOME_PARTS)
                }
                else -> acc.add(segment)
            }
        }
        return acc
    }

    private fun formatPath(parts: List<String>): String {
        val joined = "/" + parts.joinToString("/")
        return when {
            joined == "/home/user" -> "~"
            joined.startsWith("/home/user/") -> "~" + joined.removePrefix("/home/user")
            else -> joined
        }
    }

    companion object {
        private val HOME_PARTS = listOf("home", "user")

        val COMMANDS = listOf(
            "help", "ls", "pwd", "cd", "mkdir", "touch", "cat", "echo", "clear",
            "whoami", "hostname", "uname", "date", "uptime", "free", "df",
            "neofetch", "history", "pkg", "python", "node", "git", "ffmpeg",
            "yt-dlp", "ping", "curl", "exit",
        )
    }
}
