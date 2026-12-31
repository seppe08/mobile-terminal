package com.seppe.mobileterminal.ui

import android.app.Application
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.AndroidViewModel
import com.seppe.mobileterminal.MainActivity
import com.seppe.mobileterminal.R
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import androidx.lifecycle.viewModelScope
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ssh.HostKeyPrompt
import com.seppe.mobileterminal.ssh.ProfileStore
import com.seppe.mobileterminal.ssh.SshSessionManager
import com.seppe.mobileterminal.ui.theme.RosePinePalette
import com.seppe.mobileterminal.ui.theme.TerminalPalette
import com.seppe.mobileterminal.ui.theme.ThemeJsonCodec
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
    private val appPrefs = AppPreferences(application)

    init {
        SshSessionManager.seedCommandHistory(appPrefs.loadHistory())
        syncLauncherShortcuts()
    }

    val connectionState: StateFlow<ConnectionState> = SshSessionManager.connectionState
    val activeProfile: StateFlow<ConnectionProfile?> = SshSessionManager.activeProfile
    val outputText: StateFlow<String> = SshSessionManager.outputText
    val ansiOutput: StateFlow<String> = SshSessionManager.ansiOutput
    val remoteCwd: StateFlow<String> = SshSessionManager.remoteCwdFlow
    val commandHistory: StateFlow<List<String>> = SshSessionManager.commandHistory
    val passwordPromptDetected: StateFlow<Boolean> = SshSessionManager.passwordPromptDetected
    val isAlternateScreen: StateFlow<Boolean> = SshSessionManager.isAlternateScreen
    val pendingHostKey: StateFlow<HostKeyPrompt?> = SshSessionManager.pendingHostKey

    fun respondToHostKeyPrompt(trust: Boolean) {
        SshSessionManager.respondToHostKeyPrompt(trust)
    }

    fun sendTuiEscapeQuit() {
        SshSessionManager.sendRawBytes("\u001B\u001B:qa!\r".toByteArray(StandardCharsets.UTF_8))
    }

    fun sendRawString(text: String) {
        SshSessionManager.sendRawBytes(text.toByteArray(StandardCharsets.UTF_8))
    }

    private val _customThemes = MutableStateFlow(appPrefs.loadCustomThemes())
    private val _activeThemeId = MutableStateFlow(appPrefs.loadActiveThemeId())

    val availableThemes: StateFlow<List<TerminalPalette>> = _customThemes
        .combine(_activeThemeId) { custom, _ -> listOf(RosePinePalette) + custom }
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf(RosePinePalette) + _customThemes.value)

    val activePalette: StateFlow<TerminalPalette> = combine(
        _customThemes,
        _activeThemeId
    ) { custom, activeId ->
        custom.firstOrNull { it.id == activeId } ?: RosePinePalette
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        _customThemes.value.firstOrNull { it.id == _activeThemeId.value } ?: RosePinePalette
    )

    private val _fontSizeSp = MutableStateFlow(appPrefs.loadFontSizeSp())
    val fontSizeSp: StateFlow<Float> = _fontSizeSp.asStateFlow()

    private val _customFonts = MutableStateFlow(
        appPrefs.loadCustomFonts().filter { File(it.filePath).exists() }
    )
    val customFonts: StateFlow<List<CustomFontEntry>> = _customFonts.asStateFlow()

    private val _activeFontId = MutableStateFlow(appPrefs.loadActiveFontId())
    val activeFontId: StateFlow<String> = _activeFontId.asStateFlow()

    val activeTypeface: StateFlow<Typeface> = combine(
        _customFonts,
        _activeFontId
    ) { fonts, activeId ->
        loadTypefaceFor(fonts, activeId)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        loadTypefaceFor(_customFonts.value, _activeFontId.value)
    )

    private val _snippets = MutableStateFlow(sortSnippets(appPrefs.loadSnippets()))
    val snippets: StateFlow<List<SnippetItem>> = _snippets.asStateFlow()

    private val _lastConnected = MutableStateFlow(appPrefs.loadLastConnected())
    val lastConnected: StateFlow<Map<String, Long>> = _lastConnected.asStateFlow()

    private val _hostReachability = MutableStateFlow<Map<String, Boolean?>>(emptyMap())
    val hostReachability: StateFlow<Map<String, Boolean?>> = _hostReachability.asStateFlow()

    private val _ptyCols = MutableStateFlow(44)
    val ptyCols: StateFlow<Int> = _ptyCols.asStateFlow()

    private var historyRecallIndex = -1
    private var lastRecalledText: String? = null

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

    private val _viewingHosts = MutableStateFlow(false)
    val viewingHosts: StateFlow<Boolean> = _viewingHosts.asStateFlow()

    fun openHostsWithoutDisconnect() {
        _viewingHosts.value = true
    }

    fun resumeActiveSession() {
        _viewingHosts.value = false
    }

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
        if (lastRecalledText != null && text != lastRecalledText) {
            historyRecallIndex = -1
            lastRecalledText = null
        }
        if (text.isEmpty() && _pathSuggestions.value.isNotEmpty()) {
            dismissSuggestions()
        }
    }

    /**
     * Cycles backward/forward through saved command history directly inside the composer
     * when the composer is empty or already displaying a recalled entry. Returns true if handled.
     */
    fun recallHistory(directionUp: Boolean): Boolean {
        if (isPasswordMode.value || _altSticky.value || _ctrlSticky.value) return false
        val current = _composerText.value
        val isEmpty = current.isEmpty()
        val isRecalling = lastRecalledText != null && current == lastRecalledText
        if (!isEmpty && !isRecalling) return false

        val history = commandHistory.value
        if (history.isEmpty()) return false

        if (directionUp) {
            val nextIdx = if (historyRecallIndex == -1) {
                history.lastIndex
            } else {
                (historyRecallIndex - 1).coerceAtLeast(0)
            }
            historyRecallIndex = nextIdx
            val entry = history[nextIdx]
            lastRecalledText = entry
            pushComposerText(entry, entry.length)
            return true
        } else {
            if (historyRecallIndex == -1) return false
            val nextIdx = historyRecallIndex + 1
            if (nextIdx >= history.size) {
                historyRecallIndex = -1
                lastRecalledText = null
                pushComposerText("", 0)
            } else {
                historyRecallIndex = nextIdx
                val entry = history[nextIdx]
                lastRecalledText = entry
                pushComposerText(entry, entry.length)
            }
            return true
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

    fun selectTheme(themeId: String) {
        _activeThemeId.value = themeId
        appPrefs.saveActiveThemeId(themeId)
    }

    fun importThemeJson(rawJson: String): Result<TerminalPalette> {
        val result = ThemeJsonCodec.parse(rawJson)
        result.onSuccess { imported ->
            val updated = _customThemes.value.filterNot { it.id == imported.id } + imported
            _customThemes.value = updated
            appPrefs.saveCustomThemes(updated)
            selectTheme(imported.id)
        }
        return result
    }

    fun deleteCustomTheme(themeId: String) {
        val updated = _customThemes.value.filterNot { it.id == themeId }
        _customThemes.value = updated
        appPrefs.saveCustomThemes(updated)
        if (_activeThemeId.value == themeId) {
            selectTheme(RosePinePalette.id)
        }
    }

    fun adjustFontSize(deltaSp: Float) {
        val next = (_fontSizeSp.value + deltaSp).coerceIn(10f, 18f)
        _fontSizeSp.value = next
        appPrefs.saveFontSizeSp(next)
    }

    fun selectFont(fontId: String) {
        _activeFontId.value = fontId
        appPrefs.saveActiveFontId(fontId)
    }

    fun importFontUri(uri: Uri): Result<CustomFontEntry> = runCatching {
        val app = getApplication<Application>()
        val originalName = resolveDisplayName(uri) ?: "Custom Font.ttf"
        val lower = originalName.lowercase()
        require(lower.endsWith(".ttf") || lower.endsWith(".otf")) {
            "Select a .ttf or .otf font file (got: $originalName)"
        }

        val fontsDir = File(app.filesDir, "fonts").apply { mkdirs() }
        val baseName = originalName.substringBeforeLast('.').trim().ifEmpty { "Custom Font" }
        val slug = baseName.lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_').ifEmpty { "font" }
        val ext = if (lower.endsWith(".otf")) "otf" else "ttf"
        val destFile = File(fontsDir, "$slug.$ext")

        app.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalArgumentException("Could not open selected font file")

        // Verify Android can actually parse the font file before registering it.
        val parsed = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
        if (parsed == null || parsed == Typeface.DEFAULT) {
            destFile.delete()
            throw IllegalArgumentException("File is not a valid TrueType/OpenType font")
        }

        val entry = CustomFontEntry(
            id = slug,
            displayName = baseName,
            filePath = destFile.absolutePath
        )
        val updated = _customFonts.value.filterNot { it.id == entry.id } + entry
        _customFonts.value = updated
        appPrefs.saveCustomFonts(updated)
        selectFont(entry.id)
        entry
    }

    fun deleteCustomFont(fontId: String) {
        val target = _customFonts.value.firstOrNull { it.id == fontId }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val updated = _customFonts.value.filterNot { it.id == fontId }
        _customFonts.value = updated
        appPrefs.saveCustomFonts(updated)
        if (_activeFontId.value == fontId) {
            selectFont(AppPreferences.DEFAULT_FONT_ID)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    private fun loadTypefaceFor(fonts: List<CustomFontEntry>, activeId: String): Typeface {
        val app = getApplication<Application>()
        if (activeId != AppPreferences.DEFAULT_FONT_ID) {
            val match = fonts.firstOrNull { it.id == activeId }
            if (match != null) {
                val file = File(match.filePath)
                if (file.exists()) {
                    val custom = runCatching { Typeface.createFromFile(file) }.getOrNull()
                    if (custom != null) return custom
                }
            }
        }
        return runCatching {
            ResourcesCompat.getFont(app, R.font.maple_mono_nf_regular)
        }.getOrNull() ?: Typeface.MONOSPACE
    }

    fun addSnippet(command: String, autoSend: Boolean = false) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        val existing = _snippets.value.firstOrNull { it.command == trimmed }
        val item = existing?.copy(autoSend = autoSend) ?: SnippetItem(command = trimmed, autoSend = autoSend)
        val updated = sortSnippets((_snippets.value.filterNot { it.command == trimmed } + item).takeLast(30))
        _snippets.value = updated
        appPrefs.saveSnippets(updated)
    }

    fun toggleSnippetPinned(command: String) {
        val updated = sortSnippets(
            _snippets.value.map { if (it.command == command) it.copy(pinned = !it.pinned) else it }
        )
        _snippets.value = updated
        appPrefs.saveSnippets(updated)
    }

    fun toggleSnippetAutoSend(command: String) {
        val updated = _snippets.value.map {
            if (it.command == command) it.copy(autoSend = !it.autoSend) else it
        }
        _snippets.value = updated
        appPrefs.saveSnippets(updated)
    }

    fun removeSnippet(command: String) {
        val updated = _snippets.value.filterNot { it.command == command }
        _snippets.value = updated
        appPrefs.saveSnippets(updated)
    }

    fun useSnippet(snippet: SnippetItem) {
        dismissSuggestions()
        historyRecallIndex = -1
        lastRecalledText = null
        if (snippet.autoSend && connectionState.value is ConnectionState.Connected && !isPasswordMode.value) {
            SshSessionManager.sendCommand(snippet.command, isPassword = false)
            appPrefs.saveHistory(SshSessionManager.commandHistory.value)
        } else {
            pushComposerText(snippet.command, snippet.command.length)
        }
    }

    private fun sortSnippets(list: List<SnippetItem>): List<SnippetItem> =
        list.sortedByDescending { it.pinned }

    fun clearCommandHistory() {
        SshSessionManager.clearCommandHistory()
        appPrefs.saveHistory(emptyList())
    }

    fun insertIntoComposer(text: String) {
        dismissSuggestions()
        pushComposerText(text, text.length)
    }

    fun sendCurrentCommand() {
        val text = _composerText.value
        val passwordMode = isPasswordMode.value
        dismissSuggestions()
        historyRecallIndex = -1
        lastRecalledText = null
        pushComposerText("", 0)
        _manualPasswordMode.value = false
        SshSessionManager.sendCommand(text, isPassword = passwordMode)
        if (!passwordMode && text.isNotBlank()) {
            appPrefs.saveHistory(SshSessionManager.commandHistory.value)
        }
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
        _ptyCols.value = cols.coerceIn(20, 240)
        SshSessionManager.resizePty(cols, rows)
    }

    fun clearOutput() {
        SshSessionManager.clearOutput()
    }

    fun connect(profile: ConnectionProfile, secret: String, passphrase: String = "") {
        profileStore.saveProfile(profile, if (profile.saveSecret) secret else null)
        _savedProfiles.value = profileStore.loadProfiles()
        appPrefs.markHostConnected(profile.id)
        _lastConnected.value = appPrefs.loadLastConnected()
        syncLauncherShortcuts()
        _viewingHosts.value = false
        _showTerminalAfterDrop.value = true
        SshSessionManager.connect(
            context = getApplication(),
            profile = profile,
            secret = secret,
            passphrase = passphrase
        )
    }

    fun connectByProfileId(profileId: String) {
        val profile = _savedProfiles.value.firstOrNull { it.id == profileId } ?: return
        val stored = profileStore.loadSecret(profile.id)
        if (stored.isNotEmpty()) {
            connect(profile, stored)
        }
    }

    /**
     * Runs quick non-blocking TCP reachability checks against saved hosts so the home screen
     * can display a subtle online/offline dot without waiting on full SSH handshakes.
     */
    fun probeSavedHosts() {
        val profiles = _savedProfiles.value
        if (profiles.isEmpty()) return
        val pending = profiles.associate { it.id to null as Boolean? }
        _hostReachability.value = pending
        profiles.forEach { profile ->
            viewModelScope.launch(Dispatchers.IO) {
                val reachable = runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(profile.host, profile.port), 900)
                    }
                    true
                }.getOrDefault(false)
                _hostReachability.value = _hostReachability.value.toMutableMap().apply {
                    put(profile.id, reachable)
                }
            }
        }
    }

    private fun syncLauncherShortcuts() {
        runCatching {
            val app = getApplication<Application>()
            val profiles = _savedProfiles.value.take(3)
            val shortcuts = profiles.map { profile ->
                val intent = Intent(app, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    putExtra(MainActivity.EXTRA_PROFILE_ID, profile.id)
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                ShortcutInfoCompat.Builder(app, "host_${profile.id}")
                    .setShortLabel(profile.label.take(18))
                    .setLongLabel("Connect to ${profile.label}")
                    .setIcon(IconCompat.createWithResource(app, R.mipmap.ic_launcher))
                    .setIntent(intent)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(app, shortcuts)
        }
    }

    fun reconnectLast(): Boolean {
        val profile = activeProfile.value ?: return false
        val savedSecret = profileStore.loadSecret(profile.id)
        if (savedSecret.isEmpty()) {
            _showTerminalAfterDrop.value = false
            return false
        }
        _viewingHosts.value = false
        SshSessionManager.connect(
            context = getApplication(),
            profile = profile,
            secret = savedSecret
        )
        return true
    }

    fun returnToHosts() {
        _showTerminalAfterDrop.value = false
        _viewingHosts.value = true
    }

    fun loadSecretFor(profileId: String): String = profileStore.loadSecret(profileId)

    fun deleteProfile(profileId: String) {
        profileStore.deleteProfile(profileId)
        _savedProfiles.value = profileStore.loadProfiles()
        syncLauncherShortcuts()
    }

    fun disconnect() {
        _ctrlSticky.value = false
        _altSticky.value = false
        _manualPasswordMode.value = false
        dismissSuggestions()
        _composerText.value = ""
        _showTerminalAfterDrop.value = false
        _viewingHosts.value = false
        SshSessionManager.disconnect(getApplication())
    }
}
