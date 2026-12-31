package com.seppe.mobileterminal.ssh

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.seppe.mobileterminal.ui.theme.TerminalPalette

private val SGR_REGEX = Regex("""\u001B\[([0-9;]*)m""")

/**
 * Cleans non-SGR ANSI/VT escape sequences for readable command output while:
 * - preserving SGR color/style codes (`ESC[...m`) so Compose renders real terminal colors
 *   and re-colors live when the user switches themes
 * - handling CRLF line endings and standalone CR progress-bar overwrites
 * - clearing on ESC[2J / ESC[3J and erasing lines on ESC[2K
 * - holding back incomplete trailing escape sequences split across TCP reads
 * - detecting interactive sudo/password prompts on plain stripped text
 */
class TerminalOutputParser(private val maxChars: Int = 80_000) {
    private val buffer = StringBuilder()
    private val pendingEscape = StringBuilder()
    private var pendingCarriageReturn = false
    private var alternateScreen = false

    private val passwordPromptRegex = Regex(
        """(?i)(\[sudo[^\]]*\]\s*password[^:]*:|password\s+for\s+[^:]+:|enter\s+passphrase[^:]*:|passphrase\s+for\s+[^:]+:|verification\s+code:|otp\s*code:|^\s*password\s*:)\s*$"""
    )

    // Matches complete CSI, OSC, or 2-byte ESC sequences.
    private val completeEscRegex = Regex(
        """\u001B\[([0-9;?]*)([ -/]*[@-~])|\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B[@-Z\\-_]"""
    )

    // Matches an incomplete ESC sequence at the very end of a chunk.
    private val trailingIncompleteEscRegex = Regex(
        """\u001B(?:\[[0-9;?]*[ -/]*|\][^\u0007\u001B]*)?$"""
    )

    fun clear() {
        buffer.setLength(0)
        pendingEscape.setLength(0)
        pendingCarriageReturn = false
        alternateScreen = false
    }

    fun isAlternateScreen(): Boolean = alternateScreen

    /**
     * Feeds a raw decoded UTF-8 chunk from SSH and returns the updated buffer with SGR codes intact.
     */
    fun append(rawChunk: String): String {
        val combined = if (pendingEscape.isNotEmpty()) {
            val s = pendingEscape.toString() + rawChunk
            pendingEscape.setLength(0)
            s
        } else {
            rawChunk
        }

        // Hold back any partial ANSI escape sequence split across TCP reads (check last 64 chars only).
        val tailStart = (combined.length - 64).coerceAtLeast(0)
        val tail = combined.substring(tailStart)
        val incompleteMatch = trailingIncompleteEscRegex.find(tail)
        val processable = if (incompleteMatch != null && incompleteMatch.range.last == tail.lastIndex) {
            pendingEscape.append(incompleteMatch.value)
            combined.substring(0, tailStart + incompleteMatch.range.first)
        } else {
            combined
        }

        var cursor = 0
        for (match in completeEscRegex.findAll(processable)) {
            if (match.range.first > cursor) {
                appendPlainText(processable.substring(cursor, match.range.first))
            }
            handleEscapeSequence(match)
            cursor = match.range.last + 1
        }
        if (cursor < processable.length) {
            appendPlainText(processable.substring(cursor))
        }

        trimToMaxChars()
        return buffer.toString()
    }

    fun plainText(): String = stripSgr(buffer.toString())

    fun isPasswordPrompt(): Boolean {
        val lastLineStart = buffer.lastIndexOf('\n') + 1
        val rawTail = buffer.substring(lastLineStart).takeLast(240)
        val plainTail = stripSgr(rawTail).takeLast(140)
        return passwordPromptRegex.containsMatchIn(plainTail)
    }

    private fun handleEscapeSequence(match: MatchResult) {
        val params = match.groupValues.getOrNull(1).orEmpty()
        val finalPart = match.groupValues.getOrNull(2).orEmpty()
        if (finalPart.isEmpty()) return

        when (finalPart) {
            "m" -> {
                // Keep valid SGR color/style codes (ignore private '?' params).
                if (!params.contains('?')) {
                    buffer.append(match.value)
                }
            }
            "J" -> {
                if (params == "2" || params == "3") {
                    buffer.setLength(0)
                    pendingCarriageReturn = false
                }
            }
            "K" -> {
                if (params == "2") {
                    val lastNewline = buffer.lastIndexOf('\n')
                    buffer.setLength(lastNewline + 1)
                    pendingCarriageReturn = false
                }
            }
            "h" -> {
                // Entering alternate screen buffer (nvim, vim, htop, less, etc.).
                if (params == "?1049" || params == "?1047" || params == "?47") {
                    alternateScreen = true
                }
            }
            "l" -> {
                // Exiting alternate screen buffer back to normal shell.
                if (params == "?1049" || params == "?1047" || params == "?47") {
                    alternateScreen = false
                }
            }
            else -> Unit // Ignore cursor movement / OSC titles / non-display codes.
        }
    }

    private fun appendPlainText(text: String) {
        for (ch in text) {
            if (pendingCarriageReturn) {
                pendingCarriageReturn = false
                when (ch) {
                    '\n' -> {
                        buffer.append('\n')
                        continue
                    }
                    '\r' -> {
                        pendingCarriageReturn = true
                        continue
                    }
                    else -> {
                        val lastNewline = buffer.lastIndexOf('\n')
                        buffer.setLength(lastNewline + 1)
                    }
                }
            }

            when (ch) {
                '\r' -> pendingCarriageReturn = true
                '\t' -> expandTabStop()
                '\b' -> deleteLastVisibleChar()
                '\u0007' -> Unit // ignore bell
                else -> buffer.append(ch)
            }
        }
    }

    /**
     * Expands a literal tab (`\t`) to spaces up to the next 8-column terminal tab stop,
     * counting only visible characters since the last newline (ignoring SGR color escapes).
     * Fixes misaligned/squished `ls` columns in Compose Text.
     */
    private fun expandTabStop() {
        val lastNewline = buffer.lastIndexOf('\n')
        val lineRaw = buffer.substring(lastNewline + 1)
        val visibleCol = stripSgr(lineRaw).length
        val spaces = 8 - (visibleCol % 8)
        repeat(spaces) { buffer.append(' ') }
    }

    private fun deleteLastVisibleChar() {
        var idx = buffer.length - 1
        while (idx >= 0) {
            // Skip backwards over any trailing SGR sequence so backspace deletes a real character.
            if (buffer[idx] == 'm') {
                val escIdx = buffer.lastIndexOf("\u001B[", idx)
                if (escIdx >= 0 && idx - escIdx <= 24) {
                    val segment = buffer.substring(escIdx, idx + 1)
                    if (SGR_REGEX.matches(segment)) {
                        idx = escIdx - 1
                        continue
                    }
                }
            }
            if (buffer[idx] == '\n') return
            buffer.deleteCharAt(idx)
            return
        }
    }

    private fun trimToMaxChars() {
        if (buffer.length > maxChars) {
            val dropCount = buffer.length - maxChars
            val nextNewline = buffer.indexOf('\n', dropCount)
            val cutAt = if (nextNewline in 0 until buffer.length) nextNewline + 1 else dropCount
            buffer.delete(0, cutAt)
        }
    }

    companion object {
        fun stripSgr(input: String): String = SGR_REGEX.replace(input, "")
    }
}

private data class ActiveSgrStyle(
    val fg: Color? = null,
    val bg: Color? = null,
    val bold: Boolean = false,
    val dim: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val inverse: Boolean = false
) {
    fun isDefault(): Boolean =
        fg == null && bg == null && !bold && !dim && !italic && !underline && !inverse

    fun toSpanStyle(palette: TerminalPalette): SpanStyle {
        val rawFg = if (inverse) (bg ?: palette.background) else fg
        val rawBg = if (inverse) (fg ?: palette.textPrimary) else bg
        val effectiveFg = if (dim && rawFg != null) {
            rawFg.copy(alpha = 0.65f)
        } else if (dim) {
            palette.textSecondary
        } else {
            rawFg
        }

        return SpanStyle(
            color = effectiveFg ?: Color.Unspecified,
            background = rawBg ?: Color.Unspecified,
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            textDecoration = if (underline) TextDecoration.Underline else null
        )
    }
}

/**
 * Converts a string containing SGR (`ESC[...m`) sequences into a Compose [AnnotatedString]
 * colored using the active [TerminalPalette].
 * When [hidePromptUser] is provided, leading `<user>@<host>` prefixes on shell prompt lines
 * are hidden because the top bar already displays `[Machine] : [user]`.
 */
fun buildAnsiAnnotatedString(
    raw: String,
    palette: TerminalPalette,
    hidePromptUser: String? = null
): AnnotatedString {
    if (raw.isEmpty()) return AnnotatedString("")
    val cleaned = if (!hidePromptUser.isNullOrBlank()) {
        val escapedUser = Regex.escape(hidePromptUser)
        val promptPrefix = Regex(
            """(?m)^(?:\u001B\[[0-9;]*m)*$escapedUser@[A-Za-z0-9._-]+(?:\u001B\[[0-9;]*m)*(?:\s+|:)(?=(?:\u001B\[[0-9;]*m)*[~/])"""
        )
        promptPrefix.replace(raw, "")
    } else {
        raw
    }
    if (!cleaned.contains('\u001B')) return AnnotatedString(cleaned)

    return buildAnnotatedString {
        var style = ActiveSgrStyle()
        var cursor = 0

        for (match in SGR_REGEX.findAll(cleaned)) {
            if (match.range.first > cursor) {
                val segment = cleaned.substring(cursor, match.range.first)
                if (style.isDefault()) {
                    append(segment)
                } else {
                    val start = length
                    append(segment)
                    addStyle(style.toSpanStyle(palette), start, length)
                }
            }
            val paramsStr = match.groupValues[1]
            style = applySgrCodes(style, paramsStr, palette)
            cursor = match.range.last + 1
        }

        if (cursor < cleaned.length) {
            val tail = cleaned.substring(cursor)
            if (style.isDefault()) {
                append(tail)
            } else {
                val start = length
                append(tail)
                addStyle(style.toSpanStyle(palette), start, length)
            }
        }
    }
}

private fun applySgrCodes(
    current: ActiveSgrStyle,
    paramsStr: String,
    palette: TerminalPalette
): ActiveSgrStyle {
    if (paramsStr.isEmpty()) return ActiveSgrStyle()
    val codes = paramsStr.split(';').map { it.toIntOrNull() ?: 0 }
    var state = current
    var i = 0
    while (i < codes.size) {
        when (val code = codes[i]) {
            0 -> state = ActiveSgrStyle()
            1 -> state = state.copy(bold = true)
            2 -> state = state.copy(dim = true)
            3 -> state = state.copy(italic = true)
            4 -> state = state.copy(underline = true)
            7 -> state = state.copy(inverse = true)
            22 -> state = state.copy(bold = false, dim = false)
            23 -> state = state.copy(italic = false)
            24 -> state = state.copy(underline = false)
            27 -> state = state.copy(inverse = false)
            in 30..37 -> state = state.copy(fg = palette.ansi.getOrNull(code - 30))
            39 -> state = state.copy(fg = null)
            in 40..47 -> state = state.copy(bg = palette.ansi.getOrNull(code - 40))
            49 -> state = state.copy(bg = null)
            in 90..97 -> state = state.copy(fg = palette.ansi.getOrNull(8 + (code - 90)))
            in 100..107 -> state = state.copy(bg = palette.ansi.getOrNull(8 + (code - 100)))
            38, 48 -> {
                val isFg = code == 38
                val mode = codes.getOrNull(i + 1)
                when (mode) {
                    5 -> {
                        val colorIdx = codes.getOrNull(i + 2)
                        if (colorIdx != null) {
                            val color = ansi256Color(colorIdx, palette)
                            state = if (isFg) state.copy(fg = color) else state.copy(bg = color)
                            i += 2
                        }
                    }
                    2 -> {
                        val r = codes.getOrNull(i + 2)
                        val g = codes.getOrNull(i + 3)
                        val b = codes.getOrNull(i + 4)
                        if (r != null && g != null && b != null) {
                            val color = Color(
                                red = r.coerceIn(0, 255),
                                green = g.coerceIn(0, 255),
                                blue = b.coerceIn(0, 255)
                            )
                            state = if (isFg) state.copy(fg = color) else state.copy(bg = color)
                            i += 4
                        }
                    }
                }
            }
        }
        i++
    }
    return state
}

private fun ansi256Color(index: Int, palette: TerminalPalette): Color {
    return when (index) {
        in 0..15 -> palette.ansi.getOrElse(index) { palette.textPrimary }
        in 16..231 -> {
            val idx = index - 16
            val r = idx / 36
            val g = (idx % 36) / 6
            val b = idx % 6
            fun component(v: Int): Int = if (v == 0) 0 else 55 + v * 40
            Color(component(r), component(g), component(b))
        }
        in 232..255 -> {
            val gray = 8 + (index - 232) * 10
            Color(gray, gray, gray)
        }
        else -> palette.textPrimary
    }
}
