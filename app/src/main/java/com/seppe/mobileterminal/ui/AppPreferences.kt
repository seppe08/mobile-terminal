package com.seppe.mobileterminal.ui

import android.content.Context
import com.seppe.mobileterminal.ui.theme.RosePinePalette
import com.seppe.mobileterminal.ui.theme.TerminalPalette
import com.seppe.mobileterminal.ui.theme.ThemeJsonCodec
import org.json.JSONArray
import org.json.JSONObject

data class CustomFontEntry(
    val id: String,
    val displayName: String,
    val filePath: String
)

data class SnippetItem(
    val command: String,
    val autoSend: Boolean = false,
    val pinned: Boolean = false
)

/**
 * Lightweight SharedPreferences store for non-secret UI customization:
 * active theme ID, imported custom themes, font size/custom fonts, quick snippets,
 * command history, and last-connected timestamps per host profile.
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("mobile_terminal_prefs", Context.MODE_PRIVATE)

    fun loadActiveThemeId(): String =
        prefs.getString(KEY_ACTIVE_THEME_ID, RosePinePalette.id) ?: RosePinePalette.id

    fun saveActiveThemeId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_THEME_ID, id).apply()
    }

    fun loadCustomThemes(): List<TerminalPalette> {
        val raw = prefs.getString(KEY_CUSTOM_THEMES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) {
                        ThemeJsonCodec.parse(item).getOrNull()?.let { add(it) }
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveCustomThemes(themes: List<TerminalPalette>) {
        val arr = JSONArray()
        themes.forEach { arr.put(ThemeJsonCodec.toJson(it)) }
        prefs.edit().putString(KEY_CUSTOM_THEMES, arr.toString()).apply()
    }

    fun loadFontSizeSp(): Float = prefs.getFloat(KEY_FONT_SIZE, 13f).coerceIn(10f, 18f)

    fun saveFontSizeSp(sizeSp: Float) {
        prefs.edit().putFloat(KEY_FONT_SIZE, sizeSp.coerceIn(10f, 18f)).apply()
    }

    fun loadActiveFontId(): String =
        prefs.getString(KEY_ACTIVE_FONT_ID, DEFAULT_FONT_ID) ?: DEFAULT_FONT_ID

    fun saveActiveFontId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_FONT_ID, id).apply()
    }

    fun loadCustomFonts(): List<CustomFontEntry> {
        val raw = prefs.getString(KEY_CUSTOM_FONTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("displayName")
                    val path = obj.optString("filePath")
                    if (id.isNotBlank() && name.isNotBlank() && path.isNotBlank()) {
                        add(CustomFontEntry(id = id, displayName = name, filePath = path))
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveCustomFonts(fonts: List<CustomFontEntry>) {
        val arr = JSONArray()
        fonts.forEach { f ->
            val obj = JSONObject()
            obj.put("id", f.id)
            obj.put("displayName", f.displayName)
            obj.put("filePath", f.filePath)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_FONTS, arr.toString()).apply()
    }

    /**
     * Backward-compatible loader: accepts both legacy string arrays and object arrays
     * containing `{ command, autoSend, pinned }`.
     */
    fun loadSnippets(): List<SnippetItem> {
        val raw = prefs.getString(KEY_SNIPPETS, null) ?: return DEFAULT_SNIPPETS
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i)
                    if (obj != null) {
                        val cmd = obj.optString("command")
                        if (cmd.isNotBlank()) {
                            add(
                                SnippetItem(
                                    command = cmd,
                                    autoSend = obj.optBoolean("autoSend", false),
                                    pinned = obj.optBoolean("pinned", false)
                                )
                            )
                        }
                    } else {
                        val str = arr.optString(i)
                        if (str.isNotBlank()) {
                            add(SnippetItem(command = str))
                        }
                    }
                }
            }
        }.getOrElse { DEFAULT_SNIPPETS }
    }

    fun saveSnippets(snippets: List<SnippetItem>) {
        val arr = JSONArray()
        snippets.forEach { s ->
            val obj = JSONObject()
            obj.put("command", s.command)
            obj.put("autoSend", s.autoSend)
            obj.put("pinned", s.pinned)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_SNIPPETS, arr.toString()).apply()
    }

    fun loadHistory(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }.filter { it.isNotBlank() }
        }.getOrElse { emptyList() }
    }

    fun saveHistory(history: List<String>) {
        val arr = JSONArray()
        history.takeLast(MAX_HISTORY).forEach { arr.put(it) }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun loadLastConnected(): Map<String, Long> {
        val raw = prefs.getString(KEY_LAST_CONNECTED, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val ts = obj.optLong(key, 0L)
                    if (ts > 0L) put(key, ts)
                }
            }
        }.getOrElse { emptyMap() }
    }

    fun markHostConnected(profileId: String, timestampMs: Long = System.currentTimeMillis()) {
        val updated = loadLastConnected().toMutableMap()
        updated[profileId] = timestampMs
        val obj = JSONObject()
        updated.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_LAST_CONNECTED, obj.toString()).apply()
    }

    companion object {
        private const val KEY_ACTIVE_THEME_ID = "active_theme_id"
        private const val KEY_CUSTOM_THEMES = "custom_themes"
        private const val KEY_FONT_SIZE = "font_size_sp"
        private const val KEY_ACTIVE_FONT_ID = "active_font_id"
        private const val KEY_CUSTOM_FONTS = "custom_fonts"
        private const val KEY_SNIPPETS = "quick_snippets"
        private const val KEY_HISTORY = "command_history"
        private const val KEY_LAST_CONNECTED = "last_connected_map"
        private const val MAX_HISTORY = 100
        const val DEFAULT_FONT_ID = "default_mono"

        val DEFAULT_SNIPPETS = listOf(
            SnippetItem("ls -la", autoSend = true, pinned = true),
            SnippetItem("git status", autoSend = true, pinned = true),
            SnippetItem("git diff"),
            SnippetItem("docker ps"),
            SnippetItem("tmux attach"),
            SnippetItem("pwd", autoSend = true),
            SnippetItem("clear", autoSend = true)
        )
    }
}
