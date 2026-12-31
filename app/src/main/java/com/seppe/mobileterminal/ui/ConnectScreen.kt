package com.seppe.mobileterminal.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seppe.mobileterminal.ssh.AuthType
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ui.theme.LocalTerminalPalette

@Composable
fun ConnectScreen(
    viewModel: TerminalViewModel,
    connectionState: ConnectionState
) {
    val palette = LocalTerminalPalette.current
    val haptics = LocalHapticFeedback.current

    val savedProfiles by viewModel.savedProfiles.collectAsState()
    val availableThemes by viewModel.availableThemes.collectAsState()
    val activePalette by viewModel.activePalette.collectAsState()
    val customFonts by viewModel.customFonts.collectAsState()
    val activeFontId by viewModel.activeFontId.collectAsState()
    val fontSizeSp by viewModel.fontSizeSp.collectAsState()
    val ptyCols by viewModel.ptyCols.collectAsState()
    val lastConnected by viewModel.lastConnected.collectAsState()
    val hostReachability by viewModel.hostReachability.collectAsState()
    val activeProfile by viewModel.activeProfile.collectAsState()
    val remoteCwd by viewModel.remoteCwd.collectAsState()
    val connectedProfile = (connectionState as? ConnectionState.Connected)?.profile

    LaunchedEffect(savedProfiles.size) {
        viewModel.probeSavedHosts()
    }

    var showThemeSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showHostSheet by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ConnectionProfile?>(null) }
    var pendingDelete by remember { mutableStateOf<ConnectionProfile?>(null) }

    val isConnecting = connectionState is ConnectionState.Connecting
    val fontLabel = customFonts.firstOrNull { it.id == activeFontId }?.displayName ?: "Maple Mono NF"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero header: PocketSH brand badge + wordmark + compact status tagline.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PocketSH",
                    color = palette.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "One-handed SSH composer",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
            if (savedProfiles.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accent)
                        .clickable(enabled = !isConnecting) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingProfile = null
                            showHostSheet = true
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New host",
                            tint = palette.background,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "New",
                            color = palette.background,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Animated error banner when a connection attempt fails.
        AnimatedVisibility(
            visible = connectionState is ConnectionState.Error,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut()
        ) {
            if (connectionState is ConnectionState.Error) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.error.copy(alpha = 0.13f))
                        .border(1.dp, palette.error.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connection failed",
                            color = palette.error,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = connectionState.message,
                            color = palette.textPrimary.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Active session card: jump right back into a live background SSH session with one tap.
        AnimatedVisibility(
            visible = connectedProfile != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut()
        ) {
            connectedProfile?.let { live ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.accentContainer.copy(alpha = 0.55f))
                        .border(1.25.dp, palette.success.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.resumeActiveSession()
                        }
                        .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.success)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active session · ${live.label}",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${live.username} · $remoteCwd · Running",
                            color = palette.success,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.success)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Resume",
                            color = palette.background,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { viewModel.disconnect() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = "Disconnect active session",
                            tint = palette.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        // Hosts-first layout when profiles exist so launching feels instantaneous.
        if (savedProfiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "HOSTS",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.probeSavedHosts()
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check host status",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                savedProfiles.forEach { profile ->
                    val isLive = connectedProfile?.id == profile.id
                    HostCard(
                        profile = profile,
                        isLiveSession = isLive,
                        reachable = if (isLive) true else hostReachability[profile.id],
                        lastConnectedMs = lastConnected[profile.id],
                        isConnecting = isConnecting,
                        onConnect = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isLive || (activeProfile?.id == profile.id && connectionState is ConnectionState.Connected)) {
                                viewModel.resumeActiveSession()
                                return@HostCard
                            }
                            val stored = viewModel.loadSecretFor(profile.id)
                            if (stored.isNotEmpty()) {
                                viewModel.connect(profile, stored)
                            } else {
                                editingProfile = profile
                                showHostSheet = true
                            }
                        },
                        onEdit = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingProfile = profile
                            showHostSheet = true
                        },
                        onDelete = {
                            pendingDelete = profile
                        }
                    )
                }
            }
        } else {
            // Empty state: show the polished connection form directly inline.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                HostFormContent(
                    initialProfile = null,
                    initialSecret = "",
                    isConnecting = isConnecting,
                    submitLabel = "Connect",
                    onSubmit = { profile, secret, passphrase ->
                        viewModel.connect(profile, secret, passphrase)
                    }
                )
            }
        }

        // Quick appearance pills: jump straight into Theme or Font before connecting.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "APPEARANCE",
                color = palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickSettingCard(
                    icon = Icons.Default.Palette,
                    title = "Theme",
                    value = activePalette.displayName,
                    swatchColors = listOf(
                        activePalette.ansi[1],
                        activePalette.ansi[3],
                        activePalette.ansi[4],
                        activePalette.ansi[5]
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { showThemeSheet = true }
                )
                QuickSettingCard(
                    icon = Icons.Default.TextFields,
                    title = "Font",
                    value = fontLabel,
                    swatchColors = null,
                    trailingBadge = "${fontSizeSp.toInt()}",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { showFontSheet = true }
                )
            }
        }

        if (savedProfiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tip: Use Tailscale (100.x.y.z) for encrypted 5G access.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showHostSheet) {
        HostFormSheet(
            initialProfile = editingProfile,
            initialSecret = editingProfile?.let { viewModel.loadSecretFor(it.id) }.orEmpty(),
            isConnecting = isConnecting,
            onSubmit = { profile, secret, passphrase ->
                showHostSheet = false
                viewModel.connect(profile, secret, passphrase)
            },
            onDismiss = { showHostSheet = false }
        )
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            themes = availableThemes,
            currentPalette = activePalette,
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

    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Delete host?") },
            text = { Text("Remove \"${profile.label}\" (${profile.endpoint}) and its saved credentials from this device?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProfile(profile.id)
                        pendingDelete = null
                    }
                ) {
                    Text("Delete", color = palette.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun HostCard(
    profile: ConnectionProfile,
    isLiveSession: Boolean,
    reachable: Boolean?,
    lastConnectedMs: Long?,
    isConnecting: Boolean,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalTerminalPalette.current
    val isTailscale = remember(profile.host) { isTailscaleIp(profile.host) }
    val isLan = remember(profile.host) { isPrivateLanIp(profile.host) }
    var showMenu by remember { mutableStateOf(false) }

    val statusDotColor = when (reachable) {
        true -> palette.success
        false -> palette.textSecondary.copy(alpha = 0.45f)
        null -> palette.warning
    }
    val relativeUsed = remember(lastConnectedMs) { formatRelativeTime(lastConnectedMs) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .clickable(enabled = !isConnecting, onClick = onConnect)
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(42.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isTailscale) palette.accentContainer else palette.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isTailscale -> Icons.Default.VpnLock
                            isLan -> Icons.Default.Wifi
                            else -> Icons.Default.Dns
                        },
                        contentDescription = null,
                        tint = if (isTailscale) palette.accent else palette.warning,
                        modifier = Modifier.size(20.dp)
                    )
                }
                // Live TCP reachability status dot.
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(palette.surface)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.label,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = profile.endpoint,
                    color = palette.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Connect",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Host options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = palette.surfaceElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit host", color = palette.textPrimary) },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete host", color = palette.error) },
                        leadingIcon = {
                            Icon(Icons.Default.DeleteOutline, null, tint = palette.error, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }

        // Sleek compact metadata row: badges on left, relative last-used time on right.
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLiveSession) {
                HostBadge(text = "LIVE", fg = palette.background, bg = palette.success)
            }
            if (isTailscale) {
                HostBadge(text = "TAILSCALE", fg = palette.accent, bg = palette.accentContainer)
            } else if (isLan) {
                HostBadge(text = "LAN", fg = palette.warning, bg = palette.warning.copy(alpha = 0.16f))
            }
            HostBadge(
                text = if (profile.authType == AuthType.PRIVATE_KEY) "KEY" else "PWD",
                fg = palette.textSecondary,
                bg = palette.surfaceElevated
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = when {
                    relativeUsed != null -> relativeUsed
                    reachable == true -> "Online"
                    reachable == false -> "Unreachable"
                    else -> "Checking..."
                },
                color = when {
                    reachable == true -> palette.accent
                    else -> palette.textSecondary
                },
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatRelativeTime(timestampMs: Long?): String? {
    if (timestampMs == null || timestampMs <= 0L) return null
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        else -> "${diffSec / 86400}d ago"
    }
}

@Composable
private fun HostBadge(text: String, fg: Color, bg: Color) {
    Box(
        modifier = Modifier
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun QuickSettingCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    swatchColors: List<Color>?,
    trailingBadge: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalTerminalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            if (!swatchColors.isNullOrEmpty()) {
                Row(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.background)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    swatchColors.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }
            } else if (!trailingBadge.isNullOrEmpty()) {
                Box(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accentContainer)
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = trailingBadge,
                        color = palette.accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Text(
            text = title,
            color = palette.textSecondary,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostFormSheet(
    initialProfile: ConnectionProfile?,
    initialSecret: String,
    isConnecting: Boolean,
    onSubmit: (ConnectionProfile, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalTerminalPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.border) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = if (initialProfile == null) "New SSH Host" else "Edit Host",
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            HostFormContent(
                initialProfile = initialProfile,
                initialSecret = initialSecret,
                isConnecting = isConnecting,
                submitLabel = if (initialProfile == null) "Connect & Save" else "Save & Connect",
                onSubmit = onSubmit
            )
        }
    }
}

@Composable
private fun HostFormContent(
    initialProfile: ConnectionProfile?,
    initialSecret: String,
    isConnecting: Boolean,
    submitLabel: String,
    onSubmit: (ConnectionProfile, String, String) -> Unit
) {
    val palette = LocalTerminalPalette.current

    var name by remember(initialProfile) { mutableStateOf(initialProfile?.name.orEmpty()) }
    var host by remember(initialProfile) { mutableStateOf(initialProfile?.host.orEmpty()) }
    var port by remember(initialProfile) { mutableStateOf((initialProfile?.port ?: 22).toString()) }
    var username by remember(initialProfile) { mutableStateOf(initialProfile?.username.orEmpty()) }
    var authType by remember(initialProfile) { mutableStateOf(initialProfile?.authType ?: AuthType.PASSWORD) }
    var secret by remember(initialProfile, initialSecret) { mutableStateOf(initialSecret) }
    var passphrase by remember { mutableStateOf("") }
    var saveSecret by remember(initialProfile) { mutableStateOf(initialProfile?.saveSecret ?: true) }
    var showPassword by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.border,
        focusedLabelColor = palette.accent,
        unfocusedLabelColor = palette.textSecondary,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedContainerColor = palette.background,
        unfocusedContainerColor = palette.background,
        cursorColor = palette.accent
    )

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Label (optional)") },
            placeholder = { Text("Home PC", color = palette.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = host,
                onValueChange = { host = it.trim() },
                label = { Text("Host / IP") },
                placeholder = { Text("100.x.y.z", color = palette.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri
                ),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit).take(5) },
                label = { Text("Port") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(88.dp)
            )
        }

        OutlinedTextField(
            value = username,
            onValueChange = { username = it.trim() },
            label = { Text("Username") },
            placeholder = { Text("username", color = palette.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // Clean segmented pill selector for Password vs Private Key.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AuthSegmentOption(
                icon = Icons.Default.Lock,
                label = "Password",
                selected = authType == AuthType.PASSWORD,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (authType != AuthType.PASSWORD) {
                        authType = AuthType.PASSWORD
                        secret = ""
                    }
                }
            )
            AuthSegmentOption(
                icon = Icons.Default.Key,
                label = "Private Key",
                selected = authType == AuthType.PRIVATE_KEY,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (authType != AuthType.PRIVATE_KEY) {
                        authType = AuthType.PRIVATE_KEY
                        secret = ""
                    }
                }
            )
        }

        if (authType == AuthType.PASSWORD) {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                label = { Text("SSH Password") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password
                ),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                label = { Text("OpenSSH Private Key") },
                placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----", color = palette.textSecondary) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Key Passphrase (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Save securely on device",
                    color = palette.textPrimary,
                    fontSize = 13.sp
                )
                Text(
                    text = "Encrypted with Android Keystore",
                    color = palette.textSecondary,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = saveSecret,
                onCheckedChange = { saveSecret = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.accent,
                    uncheckedThumbColor = palette.textSecondary,
                    uncheckedTrackColor = palette.background,
                    uncheckedBorderColor = palette.border
                )
            )
        }

        Button(
            onClick = {
                val profile = if (initialProfile != null) {
                    initialProfile.copy(
                        name = name.trim(),
                        host = host.trim(),
                        port = port.toIntOrNull() ?: 22,
                        username = username.trim(),
                        authType = authType,
                        saveSecret = saveSecret
                    )
                } else {
                    ConnectionProfile(
                        name = name.trim(),
                        host = host.trim(),
                        port = port.toIntOrNull() ?: 22,
                        username = username.trim(),
                        authType = authType,
                        saveSecret = saveSecret
                    )
                }
                onSubmit(profile, secret, passphrase)
            },
            enabled = !isConnecting && host.isNotBlank() && username.isNotBlank() && secret.isNotEmpty(),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.background,
                disabledContainerColor = palette.surfaceElevated,
                disabledContentColor = palette.textSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    color = palette.background,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connecting...", fontWeight = FontWeight.SemiBold)
            } else {
                Text(submitLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun AuthSegmentOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalTerminalPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) palette.accentContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) palette.accent else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

private fun isTailscaleIp(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return false
    val first = parts[0].toIntOrNull() ?: return false
    val second = parts[1].toIntOrNull() ?: return false
    return first == 100 && second in 64..127
}

private fun isPrivateLanIp(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return false
    val first = parts[0].toIntOrNull() ?: return false
    val second = parts[1].toIntOrNull() ?: return false
    return first == 10 || (first == 192 && second == 168) || (first == 172 && second in 16..31)
}
