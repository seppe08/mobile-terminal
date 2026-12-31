package com.seppe.mobileterminal.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ssh.ProfileStore
import com.seppe.mobileterminal.ssh.SshSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets

data class ComposerSyncState(
    val text: String,
    val cursor: Int,
    val version: Int
)

private data class CompletionToken(
    val start: Int,
    val end: Int,
    val dirPart: String,
    val basePart: String,
    val quoteChar: Char?
)

enum class SpecialKey(val label: String, val sequence: String) {
    ESC("Esc", "\u001B"),
    TAB("Tab", "\t"),
    LEFT("←", "\u001B[D"),
    DOWN("↓", "\u001B[B"),
    UP("↑", "\u001B[A"),
    RIGHT("→", "\u001B[C")
}

class TerminalViewModel(application: Application) : AndroidViewModel(application) {
    private val profileStore = ProfileStore(application)

    val connectionState: StateFlow<ConnectionState> = SshSessionManager.connectionState
    val activeProfile: StateFlow<ConnectionProfile?> = SshSessionManager.activeProfile
    val outputText: StateFlow<String> = SshSessionManager.outputText
    val passwordPromptDetected: StateFlow<Boolean> = SshSessionManager.passwordPromptDetected

    private val _savedProfiles = MutableStateFlow(profileStore.loadProfiles())
    val savedProfiles: StateFlow<List<ConnectionProfile>> = _savedProfiles.asStateFlow()

    private val _ctrlSticky = MutableStateFlow(false)
    val ctrlSticky: StateFlow<Boolean> = _ctrlSticky.asStateFlow()

    private val _altSticky = MutableStateFlow(false)
    val altSticky: StateFlow<Boolean> = _altSticky.asStateFlow()

    private val _manualPasswordMode = MutableStateFlow(false)
    val isPasswordMode: StateFlow<Boolean> = combine(
        passwordPromptDetected,
        _manualPasswordMode
    ) { detected, manual ->
        detected || manual
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _composerSync = MutableStateFlow<ComposerSyncState?>(null)
    val composerSync: StateFlow<ComposerSyncState?> = _composerSync.asStateFlow()
    private var syncVersion = 0

    private val _pathSuggestions = MutableStateFlow<List<String>>(emptyList())
    val pathSuggestions: StateFlow<List<String>> = _pathSuggestions.asStateFlow()

    private val _isCompleting = MutableStateFlow(false)
    val isCompleting: StateFlow<Boolean> = _isCompleting.asStateFlow()

    private var activeToken: CompletionToken? = null
    private var completionJob: Job? = null

    private val _showTerminalAfterDrop = MutableStateFlow(false)
    val showTerminalAfterDrop: StateFlow<Boolean> = _showTerminalAfterDrop.asStateFlow()

    fun toggleCtrl() {
        _ctrlSticky.value = !_ctrlSticky.value
    }

    fun toggleAlt() {
        _altSticky.value = !_altSticky.value
    }

    fun toggleManualPasswordMode() {
        _manualPasswordMode.value = !_manualPasswordMode.value
    }

    fun updateComposerText(text: String) {
        _composerText.value = text
        if (text.isEmpty() && _pathSuggestions.value.isNotEmpty()) {
            dismissSuggestions()
        }
    }

    fun dismissSuggestions() {
        completionJob?.cancel()
        _pathSuggestions.value = emptyList()
        _isCompleting.value = false
        activeToken = null
    }

    /**
     * When the composer has text (and we're not in password mode or holding Alt), Tab performs
     * remote path completion against the active SSH session without polluting terminal output.
     * When the composer is empty, it falls back to sending a raw Tab byte to the PTY.
     */
    fun handleTabKey(cursorPosition: Int) {
        val text = _composerText.value
        val connected = connectionState.value is ConnectionState.Connected
        if (!connected || isPasswordMode.value || _altSticky.value || text.isBlank()) {
            sendSpecialKey(SpecialKey.TAB)
            return
        }
        _ctrlSticky.value = false
        _altSticky.value = false

        val token = extractCompletionToken(text, cursorPosition.coerceIn(0, text.length))
        completionJob?.cancel()
        _isCompleting.value = true
        completionJob = viewModelScope.launch {
            val matches = SshSessionManager.fetchPathCompletions(
                dirPart = token.dirPart,
                basePart = token.basePart
            )
            _isCompleting.value = false

            if (matches.isEmpty()) {
                _pathSuggestions.value = emptyList()
                activeToken = null
                return@launch
            }

            if (matches.size == 1) {
                activeToken = token
                applySuggestion(matches.first())
                return@launch
            }

            val lcp = longestCommonPrefix(matches)
            val updatedToken = if (lcp.length > token.basePart.length) {
                val formatted = formatReplacement(token.dirPart, lcp, token.quoteChar, addSpace = false)
                val newText = text.substring(0, token.start) + formatted + text.substring(token.end)
                val newCursor = token.start + formatted.length
                pushComposerText(newText, newCursor)
                token.copy(
                    end = newCursor,
                    basePart = lcp
                )
            } else {
                token
            }
            activeToken = updatedToken
            _pathSuggestions.value = matches
        }
    }

    fun applySuggestion(entry: String) {
        val token = activeToken ?: return
        val text = _composerText.value
        val safeStart = token.start.coerceIn(0, text.length)
        val safeEnd = token.end.coerceIn(safeStart, text.length)
        val isDir = entry.endsWith("/")
        val formatted = formatReplacement(
            dirPart = token.dirPart,
            entry = entry,
            quoteChar = token.quoteChar,
            addSpace = !isDir
        )
        val newText = text.substring(0, safeStart) + formatted + text.substring(safeEnd)
        val newCursor = safeStart + formatted.length
        pushComposerText(newText, newCursor)
        _pathSuggestions.value = emptyList()
        activeToken = null
    }

    private fun pushComposerText(text: String, cursor: Int) {
        _composerText.value = text
        syncVersion += 1
        _composerSync.value = ComposerSyncState(text = text, cursor = cursor, version = syncVersion)
    }

    private fun extractCompletionToken(text: String, cursor: Int): CompletionToken {
        var i = cursor - 1
        while (i >= 0) {
            val ch = text[i]
            if (ch.isWhitespace()) {
                // Treat backslash-escaped space as part of the same path token.
                if (i > 0 && text[i - 1] == '\\') {
                    i -= 2
                    continue
                }
                break
            }
            i--
        }
        var start = (i + 1).coerceAtLeast(0)
        var quoteChar: Char? = null
        if (start < cursor && (text[start] == '\'' || text[start] == '"')) {
            quoteChar = text[start]
            start += 1
        }
        val rawToken = text.substring(start, cursor)
        val unescaped = if (quoteChar == null) rawToken.replace("\\ ", " ") else rawToken
        val slashIndex = unescaped.lastIndexOf('/')
        val dirPart = if (slashIndex >= 0) unescaped.substring(0, slashIndex + 1) else ""
        val basePart = if (slashIndex >= 0) unescaped.substring(slashIndex + 1) else unescaped
        return CompletionToken(
            start = start,
            end = cursor,
            dirPart = dirPart,
            basePart = basePart,
            quoteChar = quoteChar
        )
    }

    private fun formatReplacement(
        dirPart: String,
        entry: String,
        quoteChar: Char?,
        addSpace: Boolean
    ): String {
        val raw = dirPart + entry
        val escaped = if (quoteChar == null) raw.replace(" ", "\\ ") else raw
        val closingQuote = if (quoteChar != null && addSpace) quoteChar.toString() else ""
        val suffix = if (addSpace) "$closingQuote " else ""
        return escaped + suffix
    }

    private fun longestCommonPrefix(values: List<String>): String {
        if (values.isEmpty()) return ""
        var prefix = values.first()
        for (idx in 1 until values.size) {
            val current = values[idx]
            var len = 0
            val max = minOf(prefix.length, current.length)
            while (len < max && prefix[len] == current[len]) {
                len++
            }
            prefix = prefix.substring(0, len)
            if (prefix.isEmpty()) break
        }
        return prefix
    }

    /**
     * Sends a single key pressed on Gboard while sticky Ctrl and/or Alt are active,
     * then disarms the sticky modifiers.
     */
    fun consumeModifiedChar(ch: Char) {
        val ctrl = _ctrlSticky.value
        val alt = _altSticky.value
        if (!ctrl && !alt) return

        val payload: ByteArray = if (ctrl) {
            val ctrlByte: Byte = when (ch) {
                in 'a'..'z' -> (ch.code - 'a'.code + 1).toByte()
                in 'A'..'Z' -> (ch.code - 'A'.code + 1).toByte()
                ' ' -> 0x00
                '[' -> 0x1B
                '\\' -> 0x1C
                ']' -> 0x1D
                '^' -> 0x1E
                '_' -> 0x1F
                '?' -> 0x7F
                else -> ch.code.toByte()
            }
            if (alt) byteArrayOf(0x1B, ctrlByte) else byteArrayOf(ctrlByte)
        } else {
            ("\u001B" + ch).toByteArray(StandardCharsets.UTF_8)
        }

        _ctrlSticky.value = false
        _altSticky.value = false
        SshSessionManager.sendRawBytes(payload)
    }

    fun sendCurrentCommand() {
        val text = _composerText.value
        val passwordMode = isPasswordMode.value
        dismissSuggestions()
        _composerText.value = ""
        _manualPasswordMode.value = false
        SshSessionManager.sendCommand(text, isPassword = passwordMode)
    }

    fun sendSpecialKey(key: SpecialKey) {
        val bytes = when {
            _altSticky.value && key != SpecialKey.ESC -> {
                ("\u001B" + key.sequence).toByteArray(StandardCharsets.UTF_8)
            }
            else -> key.sequence.toByteArray(StandardCharsets.UTF_8)
        }
        _ctrlSticky.value = false
        _altSticky.value = false
        SshSessionManager.sendRawBytes(bytes)
    }

    fun resizePty(cols: Int, rows: Int) {
        SshSessionManager.resizePty(cols, rows)
    }

    fun clearOutput() {
        SshSessionManager.clearOutput()
    }

    fun connect(profile: ConnectionProfile, secret: String, passphrase: String = "") {
        profileStore.saveProfile(profile, if (profile.saveSecret) secret else null)
        _savedProfiles.value = profileStore.loadProfiles()
        _showTerminalAfterDrop.value = true
        SshSessionManager.connect(
            context = getApplication(),
            profile = profile,
            secret = secret,
            passphrase = passphrase
        )
    }

    fun reconnectLast(): Boolean {
        val profile = activeProfile.value ?: return false
        val savedSecret = profileStore.loadSecret(profile.id)
        if (savedSecret.isEmpty()) {
            _showTerminalAfterDrop.value = false
            return false
        }
        SshSessionManager.connect(
            context = getApplication(),
            profile = profile,
            secret = savedSecret
        )
        return true
    }

    fun returnToHosts() {
        _showTerminalAfterDrop.value = false
    }

    fun loadSecretFor(profileId: String): String = profileStore.loadSecret(profileId)

    fun deleteProfile(profileId: String) {
        profileStore.deleteProfile(profileId)
        _savedProfiles.value = profileStore.loadProfiles()
    }

    fun disconnect() {
        _ctrlSticky.value = false
        _altSticky.value = false
        _manualPasswordMode.value = false
        dismissSuggestions()
        _composerText.value = ""
        _showTerminalAfterDrop.value = false
        SshSessionManager.disconnect(getApplication())
    }
}
