package com.seppe.mobileterminal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seppe.mobileterminal.ssh.AuthType
import com.seppe.mobileterminal.ssh.ConnectionProfile
import com.seppe.mobileterminal.ssh.ConnectionState
import com.seppe.mobileterminal.ui.theme.TerminalColors

@Composable
fun ConnectScreen(
    viewModel: TerminalViewModel,
    connectionState: ConnectionState
) {
    val savedProfiles by viewModel.savedProfiles.collectAsState()
    val availableThemes by viewModel.availableThemes.collectAsState()
    val activePalette by viewModel.activePalette.collectAsState()
    var showThemeSheet by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("") }
    var authType by remember { mutableStateOf(AuthType.PASSWORD) }
    var secret by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var saveSecret by remember { mutableStateOf(true) }

    val isConnecting = connectionState is ConnectionState.Connecting

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TerminalColors.Background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Terminal,
                contentDescription = null,
                tint = TerminalColors.Accent,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Mobile Terminal",
                color = TerminalColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showThemeSheet = true }) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = "Change theme",
                    tint = TerminalColors.Accent
                )
            }
        }

        if (connectionState is ConnectionState.Error) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TerminalColors.Error.copy(alpha = 0.14f))
                    .border(1.dp, TerminalColors.Error, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = connectionState.message,
                    color = TerminalColors.Error,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Label (optional)") },
            placeholder = { Text("Home PC") },
            singleLine = true,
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
                placeholder = { Text("100.x.y.z") },
                singleLine = true,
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(92.dp)
            )
        }

        OutlinedTextField(
            value = username,
            onValueChange = { username = it.trim() },
            label = { Text("Username") },
            placeholder = { Text("seppe") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = authType == AuthType.PASSWORD,
                onClick = {
                    authType = AuthType.PASSWORD
                    secret = ""
                },
                label = { Text("Password") }
            )
            FilterChip(
                selected = authType == AuthType.PRIVATE_KEY,
                onClick = {
                    authType = AuthType.PRIVATE_KEY
                    secret = ""
                },
                label = { Text("Private Key") }
            )
        }

        if (authType == AuthType.PASSWORD) {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                label = { Text("SSH Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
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
                placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----") },
                minLines = 3,
                maxLines = 5,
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
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Save securely on device",
                color = TerminalColors.TextSecondary,
                fontSize = 13.sp
            )
            Switch(
                checked = saveSecret,
                onCheckedChange = { saveSecret = it }
            )
        }

        Button(
            onClick = {
                val profile = ConnectionProfile(
                    name = name.trim(),
                    host = host.trim(),
                    port = port.toIntOrNull() ?: 22,
                    username = username.trim(),
                    authType = authType,
                    saveSecret = saveSecret
                )
                viewModel.connect(profile, secret, passphrase)
            },
            enabled = !isConnecting && host.isNotBlank() && username.isNotBlank() && secret.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = TerminalColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    color = TerminalColors.Background,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connecting...", color = TerminalColors.Background)
            } else {
                Text("Connect", color = TerminalColors.Background, fontWeight = FontWeight.Bold)
            }
        }

        if (savedProfiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Saved Hosts",
                color = TerminalColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            savedProfiles.forEach { profile ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(TerminalColors.Surface)
                        .border(1.dp, TerminalColors.Border, RoundedCornerShape(8.dp))
                        .clickable {
                            name = profile.name
                            host = profile.host
                            port = profile.port.toString()
                            username = profile.username
                            authType = profile.authType
                            saveSecret = profile.saveSecret
                            val stored = viewModel.loadSecretFor(profile.id)
                            secret = stored
                            if (stored.isNotEmpty()) {
                                viewModel.connect(profile, stored)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = profile.label,
                                color = TerminalColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (profile.authType == AuthType.PRIVATE_KEY) "KEY" else "PWD",
                                color = TerminalColors.Accent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(TerminalColors.AccentContainer)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = profile.endpoint,
                            color = TerminalColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { viewModel.deleteProfile(profile.id) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete host",
                            tint = TerminalColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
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
}
