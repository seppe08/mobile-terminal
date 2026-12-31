package com.seppe.mobileterminal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ui.ConnectScreen
import com.seppe.mobileterminal.ui.TerminalScreen
import com.seppe.mobileterminal.ui.TerminalViewModel
import com.seppe.mobileterminal.ui.theme.MobileTerminalTheme

class MainActivity : ComponentActivity() {

    private var pendingShortcutProfileId: String? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Foreground service still runs; notification only needs permission on API 33+. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        pendingShortcutProfileId = intent?.getStringExtra(EXTRA_PROFILE_ID)

        setContent {
            val vm: TerminalViewModel = viewModel()
            val activePalette by vm.activePalette.collectAsState()

            LaunchedEffect(pendingShortcutProfileId) {
                val targetId = pendingShortcutProfileId
                if (!targetId.isNullOrBlank()) {
                    pendingShortcutProfileId = null
                    vm.connectByProfileId(targetId)
                }
            }

            MobileTerminalTheme(palette = activePalette) {
                val connectionState by vm.connectionState.collectAsState()
                val activeProfile by vm.activeProfile.collectAsState()
                val showAfterDrop by vm.showTerminalAfterDrop.collectAsState()
                val viewingHosts by vm.viewingHosts.collectAsState()
                val outputText by vm.outputText.collectAsState()
                val pendingHostKey by vm.pendingHostKey.collectAsState()

                val profileForTerminal = if (viewingHosts) {
                    null
                } else {
                    when (val state = connectionState) {
                        is ConnectionState.Connected -> state.profile
                        is ConnectionState.Error -> if (showAfterDrop) activeProfile else null
                        is ConnectionState.Connecting -> if (showAfterDrop && outputText.isNotEmpty()) activeProfile else null
                        else -> null
                    }
                }

                if (profileForTerminal != null) {
                    TerminalScreen(
                        viewModel = vm,
                        profile = profileForTerminal,
                        connectionState = connectionState
                    )
                } else {
                    ConnectScreen(
                        viewModel = vm,
                        connectionState = connectionState
                    )
                }

                // Interactive TOFU host-key fingerprint verification dialog (unknown or changed key).
                pendingHostKey?.let { prompt ->
                    val titleText = if (prompt.isMismatch) {
                        "WARNING: Host Key Changed"
                    } else {
                        "Verify SSH Host Key"
                    }
                    AlertDialog(
                        onDismissRequest = { vm.respondToHostKeyPrompt(false) },
                        containerColor = activePalette.surfaceElevated,
                        titleContentColor = if (prompt.isMismatch) activePalette.error else activePalette.textPrimary,
                        textContentColor = activePalette.textSecondary,
                        title = { Text(titleText, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (prompt.isMismatch) {
                                        "The host key for ${prompt.hostname}:${prompt.port} has changed! This could mean a server reinstall or a man-in-the-middle attack."
                                    } else {
                                        "First time connecting to ${prompt.hostname}:${prompt.port}. Verify the fingerprint before trusting it:"
                                    },
                                    fontSize = 13.sp,
                                    color = activePalette.textPrimary
                                )
                                Text(
                                    text = "${prompt.algorithm}\n${prompt.fingerprint}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = activePalette.accent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(activePalette.background)
                                        .padding(10.dp)
                                )
                                if (prompt.isMismatch && prompt.previousFingerprint != null) {
                                    Text(
                                        text = "Previous: ${prompt.previousFingerprint}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = activePalette.error
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { vm.respondToHostKeyPrompt(true) }) {
                                Text(
                                    text = if (prompt.isMismatch) "Replace & Trust" else "Trust & Connect",
                                    color = if (prompt.isMismatch) activePalette.error else activePalette.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { vm.respondToHostKeyPrompt(false) }) {
                                Text("Reject", color = activePalette.textSecondary)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingShortcutProfileId = intent.getStringExtra(EXTRA_PROFILE_ID)
    }

    companion object {
        const val EXTRA_PROFILE_ID = "extra_profile_id"
    }
}
