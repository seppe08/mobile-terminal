package com.seppe.mobileterminal.ui

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.ArrowKeyMovementMethod
import android.text.method.PasswordTransformationMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.seppe.mobileterminal.R
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ssh.buildAnsiAnnotatedString
import com.seppe.mobileterminal.ui.theme.LocalTerminalPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    profile: ConnectionProfile,
    connectionState: ConnectionState
) {
    val palette = LocalTerminalPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current

    val outputText by viewModel.outputText.collectAsState()
    val ansiOutput by viewModel.ansiOutput.collectAsState()
    val remoteCwd by viewModel.remoteCwd.collectAsState()
    val commandHistory by viewModel.commandHistory.collectAsState()
    val availableThemes by viewModel.availableThemes.collectAsState()
    val fontSizeSp by viewModel.fontSizeSp.collectAsState()
    val ptyCols by viewModel.ptyCols.collectAsState()
    val customFonts by viewModel.customFonts.collectAsState()
    val activeFontId by viewModel.activeFontId.collectAsState()
    val activeTypeface by viewModel.activeTypeface.collectAsState()
    val snippets by viewModel.snippets.collectAsState()

    val composerText by viewModel.composerText.collectAsState()
    val composerSync by viewModel.composerSync.collectAsState()
    val pathSuggestions by viewModel.pathSuggestions.collectAsState()
    val ctrlSticky by viewModel.ctrlSticky.collectAsState()
    val altSticky by viewModel.altSticky.collectAsState()
    val isPasswordMode by viewModel.isPasswordMode.collectAsState()
    val autoPasswordDetected by viewModel.passwordPromptDetected.collectAsState()
    val isAlternateScreen by viewModel.isAlternateScreen.collectAsState()
    var tuiBannerDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(isAlternateScreen) {
        if (!isAlternateScreen) tuiBannerDismissed = false
    }

    var showMenu by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showSnippetsSheet by remember { mutableStateOf(false) }

    val isConnected = connectionState is ConnectionState.Connected
    val isConnecting = connectionState is ConnectionState.Connecting
    val outputScroll = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    // Compact proportional sizing: sleek extra-key strip (~5.5% height), composer capped at 20%.
    val keyStripHeight = (screenHeight * 0.055f).coerceIn(42.dp, 52.dp)
    val maxComposerHeight = (screenHeight * 0.20f).coerceIn(110.dp, 184.dp)

    // Use the baked-in Maple Mono NF (Regular + SemiBold) by default, or the user's imported
    // .ttf/.otf font. Both rendering and PTY column measurement share the exact same Typeface.
    val terminalTypeface = activeTypeface
    val terminalFontFamily = remember(activeFontId, terminalTypeface) {
        if (activeFontId == AppPreferences.DEFAULT_FONT_ID) {
            FontFamily(
                Font(R.font.maple_mono_nf_regular, weight = FontWeight.Normal),
                Font(R.font.maple_mono_nf_semibold, weight = FontWeight.Bold)
            )
        } else {
            FontFamily(terminalTypeface)
        }
    }

    val lineHeightSp = (fontSizeSp * 1.38f)
    val outputTextStyle = remember(fontSizeSp, terminalFontFamily) {
        TextStyle(
            fontFamily = terminalFontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = lineHeightSp.sp
        )
    }
    // Measure using the exact same Typeface instance that renders the terminal output so
    // calculated PTY columns match the visible screen width sub-pixel for sub-pixel.
    val charWidthPx = remember(terminalTypeface, density, fontSizeSp) {
        val paint = android.text.TextPaint().apply {
            typeface = terminalTypeface
            textSize = with(density) { fontSizeSp.sp.toPx() }
        }
        (paint.measureText("0123456789".repeat(4)) / 40f).coerceAtLeast(1f)
    }
    val charHeightPx = remember(textMeasurer, outputTextStyle) {
        textMeasurer.measure(
            text = "Mg",
            style = outputTextStyle,
            softWrap = false,
            maxLines = 1
        ).size.height.toFloat().coerceAtLeast(1f)
    }
    var outputBoxWidthPx by remember { mutableIntStateOf(0) }
    var outputBoxHeightPx by remember { mutableIntStateOf(0) }

    // Recompute PTY cols/rows whenever EITHER the box dimensions OR the font size change.
    LaunchedEffect(outputBoxWidthPx, outputBoxHeightPx, charWidthPx, charHeightPx) {
        if (outputBoxWidthPx <= 0 || outputBoxHeightPx <= 0) return@LaunchedEffect
        val horizontalPadPx = with(density) { 24.dp.toPx() }
        val verticalPadPx = with(density) { 20.dp.toPx() }
        val cols = ((outputBoxWidthPx - horizontalPadPx) / charWidthPx).toInt().coerceIn(20, 240)
        val rows = ((outputBoxHeightPx - verticalPadPx) / charHeightPx).toInt().coerceIn(6, 120)
        viewModel.resizePty(cols, rows)
    }

    // Parse SGR color/style codes with the active theme palette so theme switches re-color live.
    // Hide leading `<user>@<host>` prompt prefix since the top bar displays `[Machine] : [user]`.
    val annotatedOutput = remember(ansiOutput, palette, profile.username) {
        buildAnsiAnnotatedString(ansiOutput, palette, hidePromptUser = profile.username)
    }

    // Pulse the status dot smoothly while connecting.
    val pulseTransition = rememberInfiniteTransition(label = "conn_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    // Only auto-scroll if the user is already near the bottom, so reading/selecting logs stays steady.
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

    // Hold reference to native EditText so composer/strip taps keep Gboard permanently up.
    val editTextHolder = remember { arrayOfNulls<EditText>(1) }
    val suppressWatcher = remember { BooleanArray(1) }
    val lastSyncVersion = remember { IntArray(1) }
    val clearComposerNow = remember {
        {
            editTextHolder[0]?.let { et ->
                suppressWatcher[0] = true
                et.clearComposingText()
                et.editableText?.clear()
                et.setText("")
                et.setSelection(0)
                et.scrollTo(0, 0)
                et.requestLayout()
                suppressWatcher[0] = false
            }
            Unit
        }
    }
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
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Upgraded status bar: pulsing dot, host + live cwd pill, sticky badge, history & menu.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (isConnecting) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(
                        when {
                            isConnected -> palette.success
                            isConnecting -> palette.warning
                            else -> palette.error
                        }
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.label,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = " : ",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                    Text(
                        text = profile.username,
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                if (isConnected) {
                    Text(
                        text = remoteCwd,
                        color = palette.textPrimary.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.surfaceElevated)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            if (ctrlSticky || altSticky) {
                val badge = buildString {
                    if (ctrlSticky) append("CTRL+")
                    if (altSticky) append("ALT+")
                }
                Text(
                    text = badge,
                    color = palette.accent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.accentContainer)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            IconButton(
                onClick = { showHistorySheet = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "Command history",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Copy all output", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        enabled = outputText.isNotEmpty(),
                        onClick = {
                            showMenu = false
                            clipboard.setText(AnnotatedString(outputText))
                            Toast.makeText(context, "Copied terminal output", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share output", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        enabled = outputText.isNotEmpty(),
                        onClick = {
                            showMenu = false
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${profile.label} output")
                                putExtra(Intent.EXTRA_TEXT, outputText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share terminal output"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Clear output", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            viewModel.clearOutput()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            val fontLabel = customFonts.firstOrNull { it.id == activeFontId }?.displayName ?: "Maple Mono NF"
                            Text("Font ($fontLabel · ${fontSizeSp.roundToInt()})", color = palette.textPrimary)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.TextFields,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            showFontSheet = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Theme (${palette.displayName})", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            showThemeSheet = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Quick snippets", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            showSnippetsSheet = true
                        }
                    )
                    HorizontalDivider(color = palette.border)
                    DropdownMenuItem(
                        text = { Text("Disconnect", color = palette.error) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = null,
                                tint = palette.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMenu = false
                            viewModel.disconnect()
                        }
                    )
                }
            }
        }

        // Inline status banner for reconnecting or dropped connection (keeps previous output visible).
        AnimatedVisibility(
            visible = connectionState is ConnectionState.Error || connectionState is ConnectionState.Connecting,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (connectionState is ConnectionState.Connecting) {
                            palette.accent.copy(alpha = 0.14f)
                        } else {
                            palette.error.copy(alpha = 0.16f)
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (connectionState) {
                        is ConnectionState.Connecting -> "Connecting to ${connectionState.target}..."
                        is ConnectionState.Error -> connectionState.message
                        else -> ""
                    },
                    color = if (connectionState is ConnectionState.Connecting) palette.accent else palette.error,
                    fontSize = 12.sp,
                    fontFamily = terminalFontFamily,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (connectionState is ConnectionState.Error) {
                    TextButton(onClick = { viewModel.reconnectLast() }) {
                        Text("Reconnect", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { viewModel.returnToHosts() }) {
                        Text("Hosts", color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        // Friendly helper when remote shell enters alternate-screen TUI mode (nvim, htop, less).
        AnimatedVisibility(
            visible = isAlternateScreen && !tuiBannerDismissed,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.warning.copy(alpha = 0.14f))
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "TUI app active",
                    color = palette.warning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Esc :qa!",
                    color = palette.textPrimary,
                    fontFamily = terminalFontFamily,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.sendTuiEscapeQuit()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = "q",
                    color = palette.textPrimary,
                    fontFamily = terminalFontFamily,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.sendRawString("q")
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                IconButton(
                    onClick = { tuiBannerDismissed = true },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss TUI hint",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = palette.border, thickness = 1.dp)

        val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
        var pinchAccum by remember { mutableStateOf(1f) }

        // Output area: smooth native vertical scrolling + unobstructed long-press text selection & copy
        // + 2-finger pinch-to-zoom font size (1-finger gestures are never intercepted!).
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(palette.background)
                .onSizeChanged { size ->
                    outputBoxWidthPx = size.width
                    outputBoxHeightPx = size.height
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var zooming = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) {
                                pinchAccum = 1f
                                break
                            }
                            if (pressedCount >= 2) {
                                zooming = true
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    pinchAccum *= zoom
                                    if (pinchAccum >= 1.12f) {
                                        viewModel.adjustFontSize(1f)
                                        pinchAccum = 1f
                                    } else if (pinchAccum <= 0.89f) {
                                        viewModel.adjustFontSize(-1f)
                                        pinchAccum = 1f
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (zooming) {
                                // Still lifting second finger; wait for full release.
                            }
                        }
                    }
                }
        ) {
            if (ansiOutput.isEmpty()) {
                val placeholderText = when (connectionState) {
                    is ConnectionState.Connected -> "Waiting for output..."
                    is ConnectionState.Connecting -> "Connecting to ${profile.label}..."
                    is ConnectionState.Error -> "Not connected\n${connectionState.message}"
                    else -> "Disconnected"
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = placeholderText,
                        color = palette.textSecondary,
                        style = outputTextStyle
                    )
                    if (isConnected) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("ls -la", "git status", "pwd").forEach { starter ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.insertIntoComposer(starter)
                                            showKeyboard()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = starter,
                                        color = palette.accent,
                                        fontFamily = terminalFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Placing verticalScroll inside SelectionContainer lets long-press drag selection
                // and native Copy/Select All work reliably without a competing clickable handler.
                SelectionContainer(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(outputScroll)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = annotatedOutput,
                            color = palette.textPrimary,
                            style = outputTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isKeyboardOpen,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 48.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showKeyboard()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = "Show keyboard",
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Keyboard",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = !isNearBottom && outputText.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            coroutineScope.launch {
                                outputScroll.animateScrollTo(outputScroll.maxValue)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Jump to bottom",
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Latest",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        HorizontalDivider(color = palette.border, thickness = 1.dp)

        // Compact horizontal path suggestion strip shown after pressing Tab with multiple matches.
        if (pathSuggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated)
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
                                .background(palette.background)
                                .border(
                                    width = 1.dp,
                                    color = if (isDir) palette.accent.copy(alpha = 0.65f) else palette.border,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.applySuggestion(entry)
                                    showKeyboard()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = entry,
                                color = if (isDir) palette.accent else palette.textPrimary,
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
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            HorizontalDivider(color = palette.border, thickness = 0.5.dp)
        }

        // Smoothly animated border color for password / sticky modifier states.
        val composerBorderColor by animateColorAsState(
            targetValue = when {
                isPasswordMode -> palette.warning
                ctrlSticky || altSticky -> palette.accent
                else -> palette.border
            },
            animationSpec = tween(durationMillis = 180),
            label = "composer_border"
        )
        val lockTint by animateColorAsState(
            targetValue = when {
                autoPasswordDetected -> palette.warning
                isPasswordMode -> palette.accent
                else -> palette.textSecondary
            },
            animationSpec = tween(durationMillis = 180),
            label = "lock_tint"
        )

        // Refined pill-style command composer using native EditText for rock-solid Gboard compatibility.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.toggleManualPasswordMode()
                    showKeyboard()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isPasswordMode) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = "Password mode",
                    tint = lockTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = maxComposerHeight)
                    .clip(RoundedCornerShape(19.dp))
                    .background(palette.background)
                    .border(
                        width = if (isPasswordMode || ctrlSticky || altSticky) 1.35.dp else 1.dp,
                        color = composerBorderColor,
                        shape = RoundedCornerShape(19.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { ctx ->
                        ComposerEditText(ctx).apply {
                            editTextHolder[0] = this
                            background = null
                            setPadding(0, 2, 0, 2)
                            setTextColor(palette.textPrimary.toArgb())
                            setHintTextColor(palette.textSecondary.toArgb())
                            typeface = terminalTypeface
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            isSingleLine = false
                            inputType = commandInputType(passwordMode = false)
                            setHorizontallyScrolling(false)
                            minLines = 1
                            maxLines = 4
                            isVerticalScrollBarEnabled = true
                            scrollBarStyle = View.SCROLLBARS_INSIDE_INSET
                            overScrollMode = View.OVER_SCROLL_ALWAYS
                            movementMethod = ArrowKeyMovementMethod.getInstance()
                            imeOptions = EditorInfo.IME_ACTION_SEND or
                                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                                EditorInfo.IME_FLAG_NO_EXTRACT_UI
                            isFocusable = true
                            isFocusableInTouchMode = true

                            // Allow smooth vertical drag-scrolling inside the 4-row box.
                            setOnTouchListener { v, event ->
                                if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                                    v.parent?.requestDisallowInterceptTouchEvent(true)
                                    if (event.action == MotionEvent.ACTION_UP ||
                                        event.action == MotionEvent.ACTION_CANCEL
                                    ) {
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
                                }
                                false
                            }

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
                                    if ((latestCtrl || latestAlt) && count == 1 && before == 0) {
                                        val ch = s[start]
                                        suppressWatcher[0] = true
                                        (s as? Editable)?.delete(start, start + 1)
                                        suppressWatcher[0] = false
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.consumeModifiedChar(ch)
                                        return
                                    }
                                    viewModel.updateComposerText(s.toString())
                                }

                                override fun afterTextChanged(s: Editable?) {
                                    // Keep cursor visible at the latest row once text exceeds 4 lines.
                                    post {
                                        val pos = selectionEnd.coerceIn(0, text?.length ?: 0)
                                        bringPointIntoView(pos)
                                    }
                                }
                            })

                            setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_SEND ||
                                    actionId == EditorInfo.IME_ACTION_DONE
                                ) {
                                    viewModel.sendCurrentCommand()
                                    clearComposerNow()
                                    post {
                                        requestFocus()
                                        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                        imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }

                            post {
                                requestFocus()
                                val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
                            }
                        }
                    },
                    update = { et ->
                        editTextHolder[0] = et
                        et.setTextColor(palette.textPrimary.toArgb())
                        if (et.typeface != terminalTypeface) {
                            et.typeface = terminalTypeface
                        }

                        val desiredType = commandInputType(latestPasswordMode)
                        if (et.inputType != desiredType) {
                            val selStart = et.selectionStart.coerceAtLeast(0)
                            val selEnd = et.selectionEnd.coerceAtLeast(0)
                            et.isSingleLine = latestPasswordMode
                            et.inputType = desiredType
                            et.imeOptions = EditorInfo.IME_ACTION_SEND or
                                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                                EditorInfo.IME_FLAG_NO_EXTRACT_UI
                            et.typeface = terminalTypeface
                            et.transformationMethod = if (latestPasswordMode) {
                                PasswordTransformationMethod.getInstance()
                            } else {
                                null
                            }
                            et.setHorizontallyScrolling(latestPasswordMode)
                            et.minLines = 1
                            et.maxLines = if (latestPasswordMode) 1 else 4
                            et.movementMethod = ArrowKeyMovementMethod.getInstance()
                            val safeEnd = selEnd.coerceAtMost(et.text.length)
                            val safeStart = selStart.coerceAtMost(safeEnd)
                            et.setSelection(safeStart, safeEnd)
                        }

                        et.hint = when {
                            ctrlSticky && altSticky -> "Tap key for Ctrl+Alt+..."
                            ctrlSticky -> "Tap key for Ctrl+..."
                            altSticky -> "Tap key for Alt+..."
                            isPasswordMode -> "Enter password..."
                            else -> "Type command..."
                        }
                        et.setHintTextColor(
                            if (ctrlSticky || altSticky) palette.accent.toArgb() else palette.textSecondary.toArgb()
                        )

                        val sync = composerSync
                        if (sync != null && sync.version != lastSyncVersion[0]) {
                            lastSyncVersion[0] = sync.version
                            suppressWatcher[0] = true
                            et.clearComposingText()
                            if (sync.text.isEmpty()) {
                                et.editableText?.clear()
                                et.setText("")
                                et.setSelection(0)
                            } else {
                                et.setText(sync.text)
                                et.setSelection(sync.cursor.coerceIn(0, et.text.length))
                            }
                            suppressWatcher[0] = false
                            et.requestLayout()
                            et.post {
                                val pos = et.selectionEnd.coerceIn(0, et.text?.length ?: 0)
                                et.bringPointIntoView(pos)
                            }
                        } else if (composerText.isEmpty() && et.text.isNotEmpty()) {
                            suppressWatcher[0] = true
                            et.clearComposingText()
                            et.editableText?.clear()
                            et.setText("")
                            suppressWatcher[0] = false
                            et.requestLayout()
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.sendCurrentCommand()
                    clearComposerNow()
                    showKeyboard()
                },
                enabled = isConnected,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) palette.accentContainer else palette.surfaceElevated)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send command",
                    tint = if (isConnected) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 2-page swipeable compact extra-key strip sitting flush above Gboard:
        // Page 1: Sticky Ctrl/Alt + Esc, Tab (path suggestions), arrow keys.
        // Page 2: Customizable 1-tap quick-snippet chips.
        val pagerState = rememberPagerState(pageCount = { 2 })
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .border(width = 0.5.dp, color = palette.border)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(keyStripHeight)
            ) { page ->
                if (page == 0) {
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
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleCtrl()
                                showKeyboard()
                            }
                        )
                        StripKeyChip(
                            label = "Alt",
                            active = altSticky,
                            modifier = Modifier.weight(1.2f),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (key) {
                                        SpecialKey.TAB -> {
                                            val cursor = editTextHolder[0]?.selectionStart
                                                ?.coerceAtLeast(0) ?: composerText.length
                                            viewModel.handleTabKey(cursor)
                                        }
                                        SpecialKey.UP -> {
                                            if (!viewModel.recallHistory(directionUp = true)) {
                                                viewModel.sendSpecialKey(key)
                                            }
                                        }
                                        SpecialKey.DOWN -> {
                                            if (!viewModel.recallHistory(directionUp = false)) {
                                                viewModel.sendSpecialKey(key)
                                            }
                                        }
                                        else -> viewModel.sendSpecialKey(key)
                                    }
                                    showKeyboard()
                                }
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        snippets.forEach { snippet ->
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (snippet.pinned) palette.accentContainer.copy(alpha = 0.7f) else palette.surfaceElevated)
                                    .border(
                                        1.dp,
                                        if (snippet.pinned) palette.accent.copy(alpha = 0.55f) else palette.border,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(
                                            if (snippet.autoSend) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                                        )
                                        viewModel.useSnippet(snippet)
                                        showKeyboard()
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (snippet.autoSend) {
                                        Text(
                                            text = "▸",
                                            color = palette.warning,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = snippet.command,
                                        color = palette.accent,
                                        fontFamily = terminalFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.background)
                                .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .clickable { showSnippetsSheet = true }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Manage snippets",
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Add",
                                    color = palette.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Smooth animated 2-dot indicator with comfortable breathing room above Android's gesture bar.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(2) { idx ->
                    val selected = pagerState.currentPage == idx
                    val pillWidth by animateDpAsState(
                        targetValue = if (selected) 16.dp else 5.dp,
                        animationSpec = tween(durationMillis = 180),
                        label = "dot_width"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) palette.accent else palette.border,
                        animationSpec = tween(durationMillis = 180),
                        label = "dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(pillWidth)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(dotColor)
                    )
                }
            }
        }
    }

    if (showHistorySheet) {
        CommandHistorySheet(
            history = commandHistory,
            onSelect = { cmd ->
                viewModel.insertIntoComposer(cmd)
                showKeyboard()
            },
            onClear = { viewModel.clearCommandHistory() },
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            themes = availableThemes,
            currentPalette = palette,
            onSelect = { id -> viewModel.selectTheme(id) },
            onImportJson = { raw -> viewModel.importThemeJson(raw) },
            onDeleteTheme = { id -> viewModel.deleteCustomTheme(id) },
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showFontSheet) {
        FontPickerSheet(
            customFonts = customFonts,
            activeFontId = activeFontId,
            fontSizeSp = fontSizeSp,
            currentCols = ptyCols,
            onAdjustFontSize = { delta -> viewModel.adjustFontSize(delta) },
            onSelectFont = { id -> viewModel.selectFont(id) },
            onImportFont = { uri -> viewModel.importFontUri(uri) },
            onDeleteFont = { id -> viewModel.deleteCustomFont(id) },
            onDismiss = { showFontSheet = false }
        )
    }

    if (showSnippetsSheet) {
        SnippetsSheet(
            snippets = snippets,
            onAdd = { cmd, autoSend -> viewModel.addSnippet(cmd, autoSend) },
            onTogglePin = { cmd -> viewModel.toggleSnippetPinned(cmd) },
            onToggleAutoSend = { cmd -> viewModel.toggleSnippetAutoSend(cmd) },
            onRemove = { cmd -> viewModel.removeSnippet(cmd) },
            onUse = { snippet ->
                viewModel.useSnippet(snippet)
                showKeyboard()
            },
            onDismiss = { showSnippetsSheet = false }
        )
    }
}

/**
 * Native multi-line EditText subclass that keeps Gboard's Send key active even with
 * TYPE_TEXT_FLAG_MULTI_LINE enabled (the classic chat-composer pattern).
 * Grows dynamically from 1 to 4 rows, shrinks back when cleared, and scrolls internally
 * past 4 rows while keeping the cursor visible on the active line.
 */
private class ComposerEditText(context: Context) : EditText(context) {
    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val connection = super.onCreateInputConnection(outAttrs)
        if ((inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            outAttrs.imeOptions = outAttrs.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION.inv()
            outAttrs.imeOptions = (outAttrs.imeOptions and EditorInfo.IME_MASK_ACTION.inv()) or
                EditorInfo.IME_ACTION_SEND
        }
        return connection
    }
}

private fun commandInputType(passwordMode: Boolean): Int {
    return if (passwordMode) {
        InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    } else {
        // MULTI_LINE enables true 1->4 row dynamic wrapping & vertical internal scroll;
        // ComposerEditText.onCreateInputConnection restores Gboard's Send key.
        InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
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
    val palette = LocalTerminalPalette.current
    val bg by animateColorAsState(
        targetValue = if (active) palette.accent else palette.surfaceElevated,
        animationSpec = tween(durationMillis = 120),
        label = "chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) palette.background else palette.textPrimary,
        animationSpec = tween(durationMillis = 120),
        label = "chip_fg"
    )
    val border by animateColorAsState(
        targetValue = if (active) palette.accent else palette.border,
        animationSpec = tween(durationMillis = 120),
        label = "chip_border"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(7.dp))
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
