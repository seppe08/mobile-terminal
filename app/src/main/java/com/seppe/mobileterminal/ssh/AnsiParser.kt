package com.seppe.mobileterminal.ssh

/**
 * Cleans ANSI/VT escape sequences for readable command output while preserving
 * line breaks, handling carriage-return (\r) progress-bar overwrites, clearing
 * on ESC[2J / ESC[3J, holding back incomplete trailing escape sequences across
 * socket read chunks, and detecting interactive password prompts.
 */
class TerminalOutputParser(private val maxChars: Int = 200_000) {
    private val buffer = StringBuilder()
    private val pendingEscape = StringBuilder()
    private var pendingCarriageReturn = false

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
    }

    /**
     * Feeds a raw decoded UTF-8 chunk from SSH and returns the updated display text.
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

        // Walk the string so we can act on clear-screen (ESC[2J) and erase-line (ESC[2K).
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

    fun isPasswordPrompt(): Boolean {
        val lastLineStart = buffer.lastIndexOf('\n') + 1
        val tail = buffer.substring(lastLineStart).takeLast(140)
        return passwordPromptRegex.containsMatchIn(tail)
    }

    private fun handleEscapeSequence(match: MatchResult) {
        val params = match.groupValues.getOrNull(1).orEmpty()
        val finalPart = match.groupValues.getOrNull(2).orEmpty()
        if (finalPart.isEmpty()) return

        when (finalPart) {
            "J" -> {
                // ESC[2J or ESC[3J clears the screen (used by `clear` and Ctrl+L).
                if (params == "2" || params == "3") {
                    buffer.setLength(0)
                    pendingCarriageReturn = false
                }
            }
            "K" -> {
                // ESC[2K clears the current line.
                if (params == "2") {
                    val lastNewline = buffer.lastIndexOf('\n')
                    buffer.setLength(lastNewline + 1)
                    pendingCarriageReturn = false
                }
            }
            else -> Unit // Ignore color/style/title/cursor sequences.
        }
    }

    private fun appendPlainText(text: String) {
        for (ch in text) {
            if (pendingCarriageReturn) {
                pendingCarriageReturn = false
                when (ch) {
                    '\n' -> {
                        // Normal CRLF line ending — keep the line and emit newline.
                        buffer.append('\n')
                        continue
                    }
                    '\r' -> {
                        // Double CR — keep pending.
                        pendingCarriageReturn = true
                        continue
                    }
                    else -> {
                        // Standalone CR (e.g. progress bar overwrite) — rewind current line.
                        val lastNewline = buffer.lastIndexOf('\n')
                        buffer.setLength(lastNewline + 1)
                    }
                }
            }

            when (ch) {
                '\r' -> pendingCarriageReturn = true
                '\b' -> {
                    if (buffer.isNotEmpty() && buffer[buffer.length - 1] != '\n') {
                        buffer.deleteCharAt(buffer.length - 1)
                    }
                }
                '\u0007' -> Unit // ignore bell
                else -> buffer.append(ch)
            }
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
}
