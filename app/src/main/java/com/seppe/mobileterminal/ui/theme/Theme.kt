package com.seppe.mobileterminal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

data class TerminalPalette(
    val id: String,
    val displayName: String,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentContainer: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    /** Standard 16 ANSI colors: 0..7 normal, 8..15 bright. */
    val ansi: List<Color>,
    val isBuiltIn: Boolean = false
)

/**
 * The single built-in theme: official Rosé Pine palette.
 * Additional themes can be installed by importing a JSON theme file.
 */
val RosePinePalette = TerminalPalette(
    id = "rose_pine",
    displayName = "Rosé Pine",
    background = Color(0xFF191724),      // base
    surface = Color(0xFF1F1D2E),         // surface
    surfaceElevated = Color(0xFF26233A), // overlay
    border = Color(0xFF403D52),          // highlight med
    textPrimary = Color(0xFFE0DEF4),     // text
    textSecondary = Color(0xFF908CAA),   // subtle
    accent = Color(0xFF9CCFD8),          // foam
    accentContainer = Color(0xFF293A45),
    success = Color(0xFF56C4A7),         // lifted pine/teal for crisp status readability
    warning = Color(0xFFF6C177),         // gold
    error = Color(0xFFEB6F92),           // love
    ansi = listOf(
        Color(0xFF26233A), // 0 black   (overlay)
        Color(0xFFEB6F92), // 1 red     (love)
        Color(0xFF31748F), // 2 green   (pine)
        Color(0xFFF6C177), // 3 yellow  (gold)
        Color(0xFF9CCFD8), // 4 blue    (foam)
        Color(0xFFC4A7E7), // 5 magenta (iris)
        Color(0xFFEBBCBA), // 6 cyan    (rose)
        Color(0xFFE0DEF4), // 7 white   (text)
        Color(0xFF6E6A86), // 8 bright black   (muted)
        Color(0xFFEB6F92), // 9 bright red     (love)
        Color(0xFF31748F), // 10 bright green  (pine)
        Color(0xFFF6C177), // 11 bright yellow (gold)
        Color(0xFF9CCFD8), // 12 bright blue   (foam)
        Color(0xFFC4A7E7), // 13 bright magenta(iris)
        Color(0xFFEBBCBA), // 14 bright cyan   (rose)
        Color(0xFFE0DEF4)  // 15 bright white  (text)
    ),
    isBuiltIn = true
)

object ThemeJsonCodec {
    private val HEX_REGEX = Regex("^#?([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

    fun parse(rawJson: String): Result<TerminalPalette> = runCatching {
        val obj = JSONObject(rawJson)
        val name = obj.optString("name").trim()
        require(name.isNotEmpty()) { "Missing required field: \"name\"" }

        val rawId = obj.optString("id").trim()
        val idSlug = (if (rawId.isNotEmpty()) rawId else name)
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .ifEmpty { "custom_theme" }
        val finalId = if (idSlug == RosePinePalette.id) "${idSlug}_custom" else idSlug

        val ansiArray = obj.optJSONArray("ansi")
            ?: throw IllegalArgumentException("Missing required field: \"ansi\" (array of 8 or 16 hex colors)")
        require(ansiArray.length() == 8 || ansiArray.length() == 16) {
            "\"ansi\" must contain 8 or 16 hex colors (got ${ansiArray.length()})"
        }
        val parsedAnsi = List(ansiArray.length()) { idx ->
            parseColor(ansiArray.optString(idx), "ansi[$idx]")
        }
        val fullAnsi = if (parsedAnsi.size == 8) parsedAnsi + parsedAnsi else parsedAnsi

        TerminalPalette(
            id = finalId,
            displayName = name,
            background = parseColor(obj.optString("background"), "background"),
            surface = parseColor(obj.optString("surface"), "surface"),
            surfaceElevated = parseColor(obj.optString("surfaceElevated"), "surfaceElevated"),
            border = parseColor(obj.optString("border"), "border"),
            textPrimary = parseColor(obj.optString("textPrimary"), "textPrimary"),
            textSecondary = parseColor(obj.optString("textSecondary"), "textSecondary"),
            accent = parseColor(obj.optString("accent"), "accent"),
            accentContainer = parseColor(obj.optString("accentContainer"), "accentContainer"),
            success = parseColor(obj.optString("success"), "success"),
            warning = parseColor(obj.optString("warning"), "warning"),
            error = parseColor(obj.optString("error"), "error"),
            ansi = fullAnsi,
            isBuiltIn = false
        )
    }

    fun toJson(palette: TerminalPalette, pretty: Boolean = false): String {
        val obj = JSONObject()
        obj.put("id", palette.id)
        obj.put("name", palette.displayName)
        obj.put("background", toHex(palette.background))
        obj.put("surface", toHex(palette.surface))
        obj.put("surfaceElevated", toHex(palette.surfaceElevated))
        obj.put("border", toHex(palette.border))
        obj.put("textPrimary", toHex(palette.textPrimary))
        obj.put("textSecondary", toHex(palette.textSecondary))
        obj.put("accent", toHex(palette.accent))
        obj.put("accentContainer", toHex(palette.accentContainer))
        obj.put("success", toHex(palette.success))
        obj.put("warning", toHex(palette.warning))
        obj.put("error", toHex(palette.error))
        val ansiArr = JSONArray()
        palette.ansi.forEach { ansiArr.put(toHex(it)) }
        obj.put("ansi", ansiArr)
        return if (pretty) obj.toString(2) else obj.toString()
    }

    fun demoTemplateJson(): String = toJson(
        RosePinePalette.copy(
            id = "my_custom_theme",
            displayName = "My Custom Theme",
            isBuiltIn = false
        ),
        pretty = true
    )

    private fun parseColor(raw: String, field: String): Color {
        val trimmed = raw.trim()
        val match = HEX_REGEX.matchEntire(trimmed)
            ?: throw IllegalArgumentException("Invalid hex color for \"$field\": \"$trimmed\" (use #RRGGBB)")
        val hex = match.groupValues[1]
        val argb = if (hex.length == 6) {
            "FF$hex".toLong(16)
        } else {
            hex.toLong(16)
        }
        return Color(argb)
    }

    private fun toHex(color: Color): String {
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }
}

val LocalTerminalPalette = compositionLocalOf { RosePinePalette }

/**
 * Reactive color accessor backed by Compose snapshot state so existing callers update immediately
 * whenever the user switches or imports a terminal theme.
 */
object TerminalColors {
    private var current by mutableStateOf(RosePinePalette)

    fun apply(palette: TerminalPalette) {
        current = palette
    }

    val palette: TerminalPalette get() = current
    val Background: Color get() = current.background
    val Surface: Color get() = current.surface
    val SurfaceElevated: Color get() = current.surfaceElevated
    val Border: Color get() = current.border
    val TextPrimary: Color get() = current.textPrimary
    val TextSecondary: Color get() = current.textSecondary
    val Accent: Color get() = current.accent
    val AccentContainer: Color get() = current.accentContainer
    val Success: Color get() = current.success
    val Warning: Color get() = current.warning
    val Error: Color get() = current.error
}

@Composable
fun MobileTerminalTheme(
    palette: TerminalPalette = RosePinePalette,
    content: @Composable () -> Unit
) {
    TerminalColors.apply(palette)

    val colorScheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.background,
        primaryContainer = palette.accentContainer,
        onPrimaryContainer = palette.textPrimary,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.error,
        onError = palette.background
    )

    CompositionLocalProvider(LocalTerminalPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
