package com.seppe.mobileterminal.ssh

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.common.SecurityUtils
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import net.schmizz.sshj.userauth.password.PasswordUtils
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.PublicKey

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val target: String) : ConnectionState
    data class Connected(val profile: ConnectionProfile) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

data class HostKeyPrompt(
    val hostname: String,
    val port: Int,
    val algorithm: String,
    val fingerprint: String,
    val previousFingerprint: String?,
    val isMismatch: Boolean
)

/**
 * Interactive Trust-On-First-Use (TOFU) host key verifier persisted in SharedPreferences.
 * Prompts the user with the SHA-256 fingerprint before trusting an unknown or changed key.
 */
private class TofuHostKeyVerifier(
    context: Context,
    private val onPrompt: (HostKeyPrompt) -> Boolean
) : HostKeyVerifier {
    private val prefs = context.getSharedPreferences("ssh_known_hosts", Context.MODE_PRIVATE)

    override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
        val algorithm = KeyType.fromKey(key).toString()
        val entryKey = "$hostname:$port:$algorithm"
        val fingerprint = SecurityUtils.getFingerprint(key)
        val known = prefs.getString(entryKey, null)
        if (known == fingerprint) return true

        val accepted = onPrompt(
            HostKeyPrompt(
                hostname = hostname,
                port = port,
                algorithm = algorithm,
                fingerprint = fingerprint,
                previousFingerprint = known,
                isMismatch = known != null
            )
        )
        if (accepted) {
            prefs.edit().putString(entryKey, fingerprint).apply()
        }
        return accepted
    }

    override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = emptyList()
}

/**
 * Holds the single active SSH connection across Activity / ForegroundService lifecycles.
 * Uses a sequential Channel writer so rapid keystrokes (e.g. Tab, Ctrl+C) stay strictly FIFO.
 */
object SshSessionManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sshClient: SSHClient? = null
    private var sshSession: Session? = null
    private var shell: Session.Shell? = null
    private var readerJob: Job? = null
    private var writerJob: Job? = null
    private var writeChannel: Channel<ByteArray>? = null

    private val outputParser = TerminalOutputParser()
    private val parserLock = Any()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _activeProfile = MutableStateFlow<ConnectionProfile?>(null)
    val activeProfile: StateFlow<ConnectionProfile?> = _activeProfile.asStateFlow()

    private val _outputText = MutableStateFlow("")
    val outputText: StateFlow<String> = _outputText.asStateFlow()

    private val _ansiOutput = MutableStateFlow("")
    val ansiOutput: StateFlow<String> = _ansiOutput.asStateFlow()

    private val _remoteCwd = MutableStateFlow("~")
    val remoteCwdFlow: StateFlow<String> = _remoteCwd.asStateFlow()

    private val _passwordPromptDetected = MutableStateFlow(false)
    val passwordPromptDetected: StateFlow<Boolean> = _passwordPromptDetected.asStateFlow()

    private val _isAlternateScreen = MutableStateFlow(false)
    val isAlternateScreen: StateFlow<Boolean> = _isAlternateScreen.asStateFlow()

    private val _pendingHostKey = MutableStateFlow<HostKeyPrompt?>(null)
    val pendingHostKey: StateFlow<HostKeyPrompt?> = _pendingHostKey.asStateFlow()

    @Volatile
    private var hostKeyDecision: CompletableDeferred<Boolean>? = null

    fun respondToHostKeyPrompt(trust: Boolean) {
        _pendingHostKey.value = null
        hostKeyDecision?.complete(trust)
        hostKeyDecision = null
    }

    private val _commandHistory = MutableStateFlow<List<String>>(emptyList())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    @Volatile
    private var remoteCwd: String = ""
    @Volatile
    private var prevRemoteCwd: String = ""

    fun seedCommandHistory(history: List<String>) {
        if (_commandHistory.value.isEmpty() && history.isNotEmpty()) {
            _commandHistory.value = history.takeLast(100)
        }
    }

    fun clearCommandHistory() {
        _commandHistory.value = emptyList()
    }

    private var lastCols = 52
    private var lastRows = 24

    fun connect(
        context: Context,
        profile: ConnectionProfile,
        secret: String,
        passphrase: String = ""
    ) {
        if (_connectionState.value is ConnectionState.Connecting) return

        scope.launch {
            disconnectInternal(resetState = false)
            _activeProfile.value = profile
            _connectionState.value = ConnectionState.Connecting(profile.endpoint)
            clearOutput()

            try {
                val client = SSHClient().apply {
                    addHostKeyVerifier(
                        TofuHostKeyVerifier(context.applicationContext) { prompt ->
                            val deferred = CompletableDeferred<Boolean>()
                            hostKeyDecision = deferred
                            _pendingHostKey.value = prompt
                            runBlocking {
                                withTimeoutOrNull(120_000L) { deferred.await() } ?: false
                            }.also {
                                _pendingHostKey.value = null
                                hostKeyDecision = null
                            }
                        }
                    )
                    connectTimeout = 15_000
                    timeout = 0
                }
                client.connect(profile.host, profile.port)
                client.connection.keepAlive.keepAliveInterval = 20

                when (profile.authType) {
                    AuthType.PASSWORD -> client.authPassword(profile.username, secret)
                    AuthType.PRIVATE_KEY -> {
                        val finder = if (passphrase.isNotEmpty()) {
                            PasswordUtils.createOneOff(passphrase.toCharArray())
                        } else {
                            null
                        }
                        val keyProvider = client.loadKeys(secret, null, finder)
                        client.authPublickey(profile.username, keyProvider)
                    }
                }

                val session = client.startSession()
                session.allocatePTY("xterm-256color", lastCols, lastRows, 0, 0, emptyMap())
                val openedShell = session.startShell()

                sshClient = client
                sshSession = session
                shell = openedShell
                remoteCwd = ""
                prevRemoteCwd = ""
                _remoteCwd.value = "~"

                startWriterLoop(openedShell.outputStream)
                _connectionState.value = ConnectionState.Connected(profile)
                SshForegroundService.start(context.applicationContext, profile.endpoint)
                startReaderLoop(openedShell.inputStream)
            } catch (e: Exception) {
                disconnectInternal(resetState = false)
                _connectionState.value = ConnectionState.Error(
                    e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                )
            }
        }
    }

    private fun startWriterLoop(outputStream: OutputStream) {
        writerJob?.cancel()
        writeChannel?.close()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        writeChannel = channel
        writerJob = scope.launch {
            try {
                for (bytes in channel) {
                    outputStream.write(bytes)
                    outputStream.flush()
                }
            } catch (err: Exception) {
                if (_connectionState.value is ConnectionState.Connected) {
                    _connectionState.value = ConnectionState.Error(
                        "Send failed: ${err.message ?: err.javaClass.simpleName}"
                    )
                }
            }
        }
    }

    private fun startReaderLoop(inputStream: InputStream) {
        readerJob?.cancel()
        readerJob = scope.launch {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            val rawBuf = ByteArray(8192)
            var carryover = ByteArray(0)
            val charBuf = CharBuffer.allocate(16384)

            try {
                while (true) {
                    val read = inputStream.read(rawBuf)
                    if (read == -1) break
                    if (read <= 0) continue

                    // Preserve trailing incomplete UTF-8 bytes across socket reads.
                    val inputBytes = if (carryover.isEmpty()) {
                        rawBuf.copyOf(read)
                    } else {
                        carryover + rawBuf.copyOf(read)
                    }
                    val byteBuf = ByteBuffer.wrap(inputBytes)
                    charBuf.clear()
                    decoder.decode(byteBuf, charBuf, false)
                    carryover = if (byteBuf.hasRemaining()) {
                        ByteArray(byteBuf.remaining()).also { byteBuf.get(it) }
                    } else {
                        ByteArray(0)
                    }

                    charBuf.flip()
                    if (!charBuf.hasRemaining()) continue
                    val chunk = charBuf.toString()

                    val ansiSnapshot: String
                    val plainSnapshot: String
                    val isPrompt: Boolean
                    val altScreen: Boolean
                    synchronized(parserLock) {
                        ansiSnapshot = outputParser.append(chunk)
                        plainSnapshot = TerminalOutputParser.stripSgr(ansiSnapshot)
                        isPrompt = outputParser.isPasswordPrompt()
                        altScreen = outputParser.isAlternateScreen()
                    }
                    _ansiOutput.value = ansiSnapshot
                    _outputText.value = plainSnapshot
                    _passwordPromptDetected.value = isPrompt
                    _isAlternateScreen.value = altScreen
                }
            } catch (_: Exception) {
                // Stream closed during disconnect or network drop.
            } finally {
                if (_connectionState.value is ConnectionState.Connected) {
                    _connectionState.value = ConnectionState.Error("Connection closed by remote host")
                }
            }
        }
    }

    fun sendCommand(command: String, isPassword: Boolean) {
        if (!isPassword && command.isNotBlank()) {
            val updated = (_commandHistory.value.filterNot { it == command } + command).takeLast(100)
            _commandHistory.value = updated
        }
        if (isPassword) {
            _passwordPromptDetected.value = false
        } else {
            maybeTrackRemoteCwd(command)
        }
        sendRawBytes((command + "\r").toByteArray(StandardCharsets.UTF_8))
    }

    /**
     * Tracks simple `cd` commands so Tab path suggestions reflect the shell's working directory
     * without injecting anything into the visible interactive PTY.
     */
    private fun maybeTrackRemoteCwd(command: String) {
        val trimmed = command.trim()
        if (trimmed != "cd" && !trimmed.startsWith("cd ")) return
        if (trimmed.contains(";") || trimmed.contains("&&") || trimmed.contains("||") || trimmed.contains("|")) {
            return
        }
        val rawTarget = if (trimmed == "cd") "~" else trimmed.removePrefix("cd").trim()
        val unquotedTarget = stripMatchingQuotes(rawTarget)
        val client = sshClient ?: return

        scope.launch {
            if (unquotedTarget == "-") {
                val old = remoteCwd
                remoteCwd = prevRemoteCwd
                prevRemoteCwd = old
                _remoteCwd.value = remoteCwd.ifEmpty { "~" }
                return@launch
            }
            val startExpr = if (remoteCwd.isNotEmpty()) singleQuote(remoteCwd) else "\"\$HOME\""
            val targetExpr = toShellPathExpr(unquotedTarget.ifEmpty { "~" })
            val resolved = execQuick(client, "cd $startExpr 2>/dev/null || cd \"\$HOME\"; cd $targetExpr 2>/dev/null && pwd")
                ?.lineSequence()
                ?.firstOrNull()
                ?.trim()
            if (!resolved.isNullOrEmpty() && resolved.startsWith("/")) {
                prevRemoteCwd = remoteCwd
                remoteCwd = resolved
                val username = _activeProfile.value?.username
                val homePrefix = if (!username.isNullOrEmpty()) "/home/$username" else ""
                _remoteCwd.value = when {
                    homePrefix.isNotEmpty() && resolved == homePrefix -> "~"
                    homePrefix.isNotEmpty() && resolved.startsWith("$homePrefix/") ->
                        "~" + resolved.removePrefix(homePrefix)
                    else -> resolved
                }
            }
        }
    }

    /**
     * Queries matching files/directories on the remote host over a separate lightweight SSH exec
     * channel so interactive terminal output is never polluted.
     */
    suspend fun fetchPathCompletions(dirPart: String, basePart: String, maxResults: Int = 30): List<String> =
        withContext(Dispatchers.IO) {
            val client = sshClient ?: return@withContext emptyList()
            val startExpr = if (remoteCwd.isNotEmpty()) singleQuote(remoteCwd) else "\"\$HOME\""
            val cdDirLine = if (dirPart.isNotEmpty()) {
                "cd ${toShellPathExpr(dirPart)} 2>/dev/null || exit 0"
            } else {
                ""
            }
            val quotedBase = singleQuote(basePart)
            val script = buildString {
                appendLine("cd $startExpr 2>/dev/null || cd \"\$HOME\"")
                if (cdDirLine.isNotEmpty()) appendLine(cdDirLine)
                appendLine("b=$quotedBase")
                appendLine("for e in * .*; do")
                appendLine("  [ \"\$e\" = \".\" ] || [ \"\$e\" = \"..\" ] && continue")
                appendLine("  [ -e \"\$e\" ] || [ -L \"\$e\" ] || continue")
                appendLine("  case \"\$e\" in")
                appendLine("    \"\$b\"*)")
                appendLine("      case \"\$b\" in")
                appendLine("        .*) ;;")
                appendLine("        *) case \"\$e\" in .*) continue ;; esac ;;")
                appendLine("      esac")
                appendLine("      if [ -d \"\$e\" ]; then printf '%s/\\n' \"\$e\"; else printf '%s\\n' \"\$e\"; fi")
                appendLine("      ;;")
                appendLine("  esac")
                appendLine("done | head -n $maxResults")
            }

            val output = execQuick(client, script) ?: return@withContext emptyList()
            output.lineSequence()
                .map { it.trimEnd('\r') }
                .filter { it.isNotEmpty() }
                .sortedWith(compareBy<String>({ !it.endsWith("/") }, { it.lowercase() }))
                .toList()
        }

    private fun execQuick(client: SSHClient, command: String): String? {
        var session: Session? = null
        return try {
            session = client.startSession()
            val cmd = session.exec(command)
            val out = cmd.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            cmd.join(5, java.util.concurrent.TimeUnit.SECONDS)
            out
        } catch (_: Exception) {
            null
        } finally {
            runCatching { session?.close() }
        }
    }

    private fun stripMatchingQuotes(value: String): String {
        if (value.length >= 2) {
            if ((value.startsWith("'") && value.endsWith("'")) ||
                (value.startsWith("\"") && value.endsWith("\""))
            ) {
                return value.substring(1, value.length - 1)
            }
        }
        return value
    }

    private fun singleQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    private fun toShellPathExpr(rawPath: String): String {
        return when {
            rawPath == "~" || rawPath == "\$HOME" -> "\"\$HOME\""
            rawPath.startsWith("~/") -> "\"\$HOME\"/" + singleQuote(rawPath.removePrefix("~/"))
            rawPath.startsWith("\$HOME/") -> "\"\$HOME\"/" + singleQuote(rawPath.removePrefix("\$HOME/"))
            else -> singleQuote(rawPath)
        }
    }

    fun sendRawBytes(bytes: ByteArray) {
        writeChannel?.trySend(bytes)
    }

    fun resizePty(cols: Int, rows: Int) {
        val safeCols = cols.coerceIn(20, 240)
        val safeRows = rows.coerceIn(6, 120)
        if (safeCols == lastCols && safeRows == lastRows) return
        lastCols = safeCols
        lastRows = safeRows
        val activeShell = shell ?: return
        scope.launch {
            runCatching {
                activeShell.changeWindowDimensions(safeCols, safeRows, 0, 0)
            }.onFailure { err ->
                android.util.Log.w("PtySize", "changeWindowDimensions failed: ${err.message}")
            }
        }
    }

    fun clearOutput() {
        synchronized(parserLock) {
            outputParser.clear()
        }
        _ansiOutput.value = ""
        _outputText.value = ""
        _passwordPromptDetected.value = false
        _isAlternateScreen.value = false
    }

    fun disconnect(context: Context? = null) {
        scope.launch {
            disconnectInternal(resetState = true)
            _activeProfile.value = null
            context?.let {
                withContext(Dispatchers.Main) {
                    SshForegroundService.stop(it.applicationContext)
                }
            }
        }
    }

    private fun disconnectInternal(resetState: Boolean) {
        readerJob?.cancel()
        readerJob = null
        writerJob?.cancel()
        writerJob = null
        writeChannel?.close()
        writeChannel = null
        runCatching { shell?.close() }
        shell = null
        runCatching { sshSession?.close() }
        sshSession = null
        runCatching { sshClient?.disconnect() }
        runCatching { sshClient?.close() }
        sshClient = null
        remoteCwd = ""
        prevRemoteCwd = ""
        _remoteCwd.value = "~"
        _passwordPromptDetected.value = false
        _isAlternateScreen.value = false
        _pendingHostKey.value = null
        hostKeyDecision?.complete(false)
        hostKeyDecision = null
        if (resetState) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }
}
