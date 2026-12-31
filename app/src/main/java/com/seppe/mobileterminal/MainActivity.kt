package com.seppe.mobileterminal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ui.ConnectScreen
import com.seppe.mobileterminal.ui.TerminalScreen
import com.seppe.mobileterminal.ui.TerminalViewModel
import com.seppe.mobileterminal.ui.theme.MobileTerminalTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Foreground service still runs; notification only needs permission on API 33+. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val vm: TerminalViewModel = viewModel()
            val activePalette by vm.activePalette.collectAsState()

            MobileTerminalTheme(palette = activePalette) {
                val connectionState by vm.connectionState.collectAsState()
                val activeProfile by vm.activeProfile.collectAsState()
                val showAfterDrop by vm.showTerminalAfterDrop.collectAsState()
                val outputText by vm.outputText.collectAsState()

                val profileForTerminal = when (val state = connectionState) {
                    is ConnectionState.Connected -> state.profile
                    is ConnectionState.Error -> if (showAfterDrop) activeProfile else null
                    is ConnectionState.Connecting -> if (showAfterDrop && outputText.isNotEmpty()) activeProfile else null
                    else -> null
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
}
