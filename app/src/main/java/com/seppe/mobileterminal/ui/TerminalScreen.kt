package com.seppe.mobileterminal.ui

import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.text.method.ScrollingMovementMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ui.theme.TerminalColors
import kotlinx.coroutines.launch

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    profile: ConnectionProfile,
    connectionState: ConnectionState
) {
    val outputText by viewModel.outputText.collectAsState()
    val composerText by viewModel.composerText.collectAsState()
    val composerSync by viewModel.composerSync.collectAsState()
    val pathSuggestions by viewModel.pathSuggestions.collectAsState()
    val ctrlSticky by viewModel.ctrlSticky.collectAsState()
    val altSticky by viewModel.altSticky.collectAsState()
    val isPasswordMode by viewModel.isPasswordMode.collectAsState()
    val autoPasswordDetected by viewModel.passwordPromptDetected.collectAsState()

    val isConnected = connectionState is ConnectionState.Connected
    val outputScroll = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    // Compact proportional sizing: sleek extra-key strip (~5.5% height), composer capped at 20%.
    val keyStripHeight = (screenHeight * 0.055f).coerceIn(40.dp, 50.dp)
    val maxComposerHeight = (screenHeight * 0.20f).coerceIn(110.dp, 184.dp)

    val outputTextStyle = remember {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
    val charMetrics = remember(textMeasurer, outputTextStyle) {
        textMeasurer.measure(text = "M", style = outputTextStyle).size
    }

    // Only auto-scroll if the user is already near the bottom, so reading logs stays steady.
    val isNearBottom by remember {
        derivedStateOf { outputScroll.maxValue - outputScroll.value < 140 }
    }
    LaunchedEffect(outputText.length) {
        if (isNearBottom) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
    }

    val latestCtrl by rememberUpdatedState(ctrlSticky)
    val latestAlt by rememberUpdatedState(altSticky)
    val latestPasswordMode by rememberUpdatedState(isPasswordMode)

    // Hold reference to native EditText so taps anywhere keep Gboard permanently up.
    val editTextHolder = remember { arrayOfNulls<EditText>(1) }
    val suppressWatcher = remember { BooleanArray(1) }
    val lastSyncVersion = remember { IntArray(1) }
    val showKeyboard = remember {
        {
            editTextHolder[0]?.let { et ->
                et.requestFocus()
                val imm = et.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
            }
            Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Minimal top status bar: dot, host label, sticky badge, clear & disconnect.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) TerminalColors.Success else TerminalColors.Error)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = profile.label,
                color = TerminalColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (ctrlSticky || altSticky) {
                val badge = buildString {
                    if (ctrlSticky) append("CTRL+")
                    if (altSticky) append("ALT+")
                }
                Text(
                    text = badge,
                    color = TerminalColors.Accent,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TerminalColors.AccentContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            IconButton(
                onClick = { viewModel.clearOutput() },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "Clear output",
                    tint = TerminalColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { viewModel.disconnect() },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = "Disconnect",
                    tint = TerminalColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Inline status banner for reconnecting or dropped connection (keeps previous output visible).
        if (connectionState is ConnectionState.Error || connectionState is ConnectionState.Connecting) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (connectionState is ConnectionState.Connecting) {
                            TerminalColors.Accent.copy(alpha = 0.14f)
                        } else {
                            TerminalColors.Error.copy(alpha = 0.16f)
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (connectionState) {
                        is ConnectionState.Connecting -> "Reconnecting to ${connectionState.target}..."
                        is ConnectionState.Error -> connectionState.message
                        else -> ""
                    },
                    color = if (connectionState is ConnectionState.Connecting) {
                        TerminalColors.Accent
                    } else {
                        TerminalColors.Error
                    },
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (connectionState is ConnectionState.Error) {
                    TextButton(onClick = { viewModel.reconnectLast() }) {
                        Text("Reconnect", color = TerminalColors.Accent, fontSize = 12.sp)
                    }
                    TextButton(onClick = { viewModel.returnToHosts() }) {
                        Text("Hosts", color = TerminalColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        HorizontalDivider(color = TerminalColors.Border, thickness = 1.dp)

        // Output area: dynamically fills ALL remaining space above the shrinking composer box.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(TerminalColors.Background)
                .onSizeChanged { size ->
                    val horizontalPadPx = with(density) { 20.dp.roundToPx() }
                    val verticalPadPx = with(density) { 16.dp.roundToPx() }
                    val charW = charMetrics.width.coerceAtLeast(1)
                    val charH = charMetrics.height.coerceAtLeast(1)
                    val cols = ((size.width - horizontalPadPx) / charW).coerceIn(20, 240)
                    val rows = ((size.height - verticalPadPx) / charH).coerceIn(6, 120)
                    viewModel.resizePty(cols, rows)
                }
                .clickable { showKeyboard() }
        ) {
            SelectionContainer {
                val placeholderText = when (connectionState) {
                    is ConnectionState.Connected -> "Connected to ${profile.endpoint}\nWaiting for output..."
                    is ConnectionState.Connecting -> "Connecting to ${profile.endpoint}..."
                    is ConnectionState.Error -> "Not connected to ${profile.endpoint}\n${connectionState.message}"
                    else -> "Disconnected from ${profile.endpoint}"
                }
                Text(
                    text = outputText.ifEmpty { placeholderText },
                    color = if (outputText.isEmpty()) TerminalColors.TextSecondary else TerminalColors.TextPrimary,
                    style = outputTextStyle,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(outputScroll)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (!isNearBottom && outputText.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(TerminalColors.SurfaceElevated.copy(alpha = 0.95f))
                        .border(1.dp, TerminalColors.Border, RoundedCornerShape(16.dp))
                        .clickable {
                            coroutineScope.launch {
                                outputScroll.animateScrollTo(outputScroll.maxValue)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Jump to bottom",
                        tint = TerminalColors.Accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Latest",
                        color = TerminalColors.TextPrimary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        HorizontalDivider(color = TerminalColors.Border, thickness = 1.dp)

        // Compact horizontal path suggestion strip shown after pressing Tab with multiple matches.
        if (pathSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TerminalColors.SurfaceElevated)
                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pathSuggestions.forEach { entry ->
                        val isDir = entry.endsWith("/")
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(TerminalColors.Background)
                                .border(
                                    width = 1.dp,
                                    color = if (isDir) TerminalColors.Accent.copy(alpha = 0.6f) else TerminalColors.Border,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    viewModel.applySuggestion(entry)
                                    showKeyboard()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = entry,
                                color = if (isDir) TerminalColors.Accent else TerminalColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        viewModel.dismissSuggestions()
                        showKeyboard()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss suggestions",
                        tint = TerminalColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = TerminalColors.Border, thickness = 0.5.dp)
        }

        // Command composer box: native EditText for rock-solid Gboard compatibility:
        // - Shrinks to 1 row when empty, grows up to 4 rows (max 20%), scrolls internally after 4
        //   while keeping the cursor on the active row.
        // - Disables Gboard autocorrect & personalized learning via VISIBLE_PASSWORD/PASSWORD.
        // - Intercepts sticky Ctrl/Alt right inside TextWatcher without erasing typed text.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.Surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = {
                    viewModel.toggleManualPasswordMode()
                    showKeyboard()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isPasswordMode) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = "Password mode",
                    tint = when {
                        autoPasswordDetected -> TerminalColors.Warning
                        isPasswordMode -> TerminalColors.Accent
                        else -> TerminalColors.TextSecondary
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = maxComposerHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalColors.Background)
                    .border(
                        width = 1.dp,
                        color = if (isPasswordMode) TerminalColors.Warning else TerminalColors.Border,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { context ->
                        EditText(context).apply {
                            editTextHolder[0] = this
                            background = null
                            setPadding(0, 2, 0, 2)
                            setTextColor(TerminalColors.TextPrimary.toArgb())
                            setHintTextColor(TerminalColors.TextSecondary.toArgb())
                            typeface = Typeface.MONOSPACE
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            minLines = 1
                            maxLines = 4
                            isVerticalScrollBarEnabled = true
                            movementMethod = ScrollingMovementMethod.getInstance()
                            imeOptions = EditorInfo.IME_ACTION_SEND or
                                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                                EditorInfo.IME_FLAG_NO_EXTRACT_UI
                            inputType = commandInputType(passwordMode = false)
                            setHorizontallyScrolling(false)
                            isFocusable = true
                            isFocusableInTouchMode = true

                            addTextChangedListener(object : TextWatcher {
                                override fun beforeTextChanged(
                                    s: CharSequence?,
                                    start: Int,
                                    count: Int,
                                    after: Int
                                ) = Unit

                                override fun onTextChanged(
                                    s: CharSequence?,
                                    start: Int,
                                    before: Int,
                                    count: Int
                                ) {
                                    if (suppressWatcher[0] || s == null) return
                                    // When sticky Ctrl/Alt is armed, intercept the exact inserted
                                    // character and remove only that character from the composer.
                                    if ((latestCtrl || latestAlt) && count == 1 && before == 0) {
                                        val ch = s[start]
                                        suppressWatcher[0] = true
                                        (s as? Editable)?.delete(start, start + 1)
                                        suppressWatcher[0] = false
                                        viewModel.consumeModifiedChar(ch)
                                        return
                                    }
                                    viewModel.updateComposerText(s.toString())
                                }

                                override fun afterTextChanged(s: Editable?) = Unit
                            })

                            setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_SEND ||
                                    actionId == EditorInfo.IME_ACTION_DONE
                                ) {
                                    viewModel.sendCurrentCommand()
                                    // Keep focus and Gboard permanently open after sending.
                                    post {
                                        requestFocus()
                                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                        imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }

                            post {
                                requestFocus()
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                            }
                        }
                    },
                    update = { et ->
                        editTextHolder[0] = et

                        val desiredType = commandInputType(latestPasswordMode)
                        if (et.inputType != desiredType) {
                            val selStart = et.selectionStart.coerceAtLeast(0)
                            val selEnd = et.selectionEnd.coerceAtLeast(0)
                            et.inputType = desiredType
                            et.imeOptions = EditorInfo.IME_ACTION_SEND or
                                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                                EditorInfo.IME_FLAG_NO_EXTRACT_UI
                            et.typeface = Typeface.MONOSPACE
                            et.transformationMethod = if (latestPasswordMode) {
                                PasswordTransformationMethod.getInstance()
                            } else {
                                null
                            }
                            et.maxLines = if (latestPasswordMode) 1 else 4
                            et.setHorizontallyScrolling(latestPasswordMode)
                            et.movementMethod = ScrollingMovementMethod.getInstance()
                            val safeEnd = selEnd.coerceAtMost(et.text.length)
                            val safeStart = selStart.coerceAtMost(safeEnd)
                            et.setSelection(safeStart, safeEnd)
                        }

                        et.hint = when {
                            ctrlSticky && altSticky -> "Tap next key for Ctrl+Alt+..."
                            ctrlSticky -> "Tap next key for Ctrl+..."
                            altSticky -> "Tap next key for Alt+..."
                            isPasswordMode -> "Enter password..."
                            else -> "Type command..."
                        }
                        et.setHintTextColor(
                            if (ctrlSticky || altSticky) {
                                TerminalColors.Accent.toArgb()
                            } else {
                                TerminalColors.TextSecondary.toArgb()
                            }
                        )

                        // Sync programmatic text changes (Tab completion, chip tap, or Send clear).
                        val sync = composerSync
                        if (sync != null && sync.version != lastSyncVersion[0]) {
                            lastSyncVersion[0] = sync.version
                            suppressWatcher[0] = true
                            et.setText(sync.text)
                            et.setSelection(sync.cursor.coerceIn(0, et.text.length))
                            suppressWatcher[0] = false
                        } else if (composerText.isEmpty() && et.text.isNotEmpty()) {
                            suppressWatcher[0] = true
                            et.setText("")
                            suppressWatcher[0] = false
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = {
                    viewModel.sendCurrentCommand()
                    showKeyboard()
                },
                enabled = isConnected,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isConnected) TerminalColors.AccentContainer else TerminalColors.SurfaceElevated
                    )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send command",
                    tint = if (isConnected) TerminalColors.Accent else TerminalColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Swipeable 10% extra-key strip sitting flush above Gboard.
        // Page 1 holds only the core missing keys + sticky Ctrl & Alt.
        val pagerState = rememberPagerState(pageCount = { 1 })
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(keyStripHeight)
                .background(TerminalColors.Surface)
                .border(width = 0.5.dp, color = TerminalColors.Border)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StripKeyChip(
                        label = "Ctrl",
                        active = ctrlSticky,
                        modifier = Modifier.weight(1.2f),
                        onClick = {
                            viewModel.toggleCtrl()
                            showKeyboard()
                        }
                    )
                    StripKeyChip(
                        label = "Alt",
                        active = altSticky,
                        modifier = Modifier.weight(1.2f),
                        onClick = {
                            viewModel.toggleAlt()
                            showKeyboard()
                        }
                    )
                    SpecialKey.entries.forEach { key ->
                        val isTextKey = key == SpecialKey.ESC || key == SpecialKey.TAB
                        StripKeyChip(
                            label = key.label,
                            active = false,
                            modifier = Modifier.weight(if (isTextKey) 1.2f else 0.9f),
                            onClick = {
                                if (key == SpecialKey.TAB) {
                                    val cursor = editTextHolder[0]?.selectionStart
                                        ?.coerceAtLeast(0) ?: composerText.length
                                    viewModel.handleTabKey(cursor)
                                } else {
                                    viewModel.sendSpecialKey(key)
                                }
                                showKeyboard()
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun commandInputType(passwordMode: Boolean): Int {
    return if (passwordMode) {
        InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    } else {
        // VISIBLE_PASSWORD + NO_SUGGESTIONS reliably disables Gboard autocorrect & auto-spacing
        // while keeping the normal keyboard layout and symbols. Leaving out TYPE_TEXT_FLAG_MULTI_LINE
        // keeps Gboard's Send key active; setHorizontallyScrolling(false) handles 1->4 row wrapping.
        InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    }
}

@Composable
private fun StripKeyChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (active) TerminalColors.Accent else TerminalColors.SurfaceElevated
    val fg = if (active) TerminalColors.Background else TerminalColors.TextPrimary
    val border = if (active) TerminalColors.Accent else TerminalColors.Border

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
