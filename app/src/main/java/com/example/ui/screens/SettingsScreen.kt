package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LockMethod
import com.example.engine.LockTimeout
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SectionCard
import com.example.ui.theme.ColorDanger
import com.example.ui.theme.ColorSuccess
import com.example.viewmodel.VaultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: VaultViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val securityMgr = viewModel.repository.securityManager
    val syncMgr = viewModel.repository.syncManager

    var isLockEnabled by remember { mutableStateOf(securityMgr.isLockEnabled) }
    var selectedMethod by remember { mutableStateOf(securityMgr.lockMethod) }
    var selectedTimeout by remember { mutableStateOf(securityMgr.lockTimeout) }
    var hideSensitive by remember { mutableStateOf(securityMgr.hideSensitivePreviews) }

    var isAutoBackup by remember { mutableStateOf(syncMgr.isAutoBackupEnabled) }
    var isWifiOnly by remember { mutableStateOf(syncMgr.isWifiOnlyEnabled) }
    var isGoogleConnected by remember { mutableStateOf(syncMgr.isGoogleConnected) }

    var showPinDialog by remember { mutableStateOf(false) }
    var newPinText by remember { mutableStateOf("") }
    var showDriveDialog by remember { mutableStateOf(false) }

    var showTimeoutChooser by remember { mutableStateOf(false) }
    var showMethodChooser by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Privacy", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Account Section
            SectionCard(title = "Account & Cloud Session", icon = Icons.Default.Person) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isGoogleConnected) syncMgr.userEmail else "Local-Only Profile",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isGoogleConnected) "Google Drive Connected" else "No cloud account connected",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                if (isGoogleConnected) {
                                    syncMgr.signOut(true)
                                    isGoogleConnected = false
                                    Toast.makeText(context, "Disconnected from Google Drive", Toast.LENGTH_SHORT).show()
                                } else {
                                    syncMgr.saveSession("user@example.com", "Vault User", false)
                                    isGoogleConnected = true
                                    Toast.makeText(context, "Google Drive Connected", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isGoogleConnected) "Disconnect" else "Connect Google", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Security & App Lock Section
            SectionCard(title = "Security & App Lock", icon = Icons.Default.Security) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable App Lock", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Require PIN or biometrics before opening vault", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isLockEnabled,
                            onCheckedChange = { checked ->
                                if (checked && !securityMgr.hasPinSet()) {
                                    showPinDialog = true
                                } else {
                                    isLockEnabled = checked
                                    securityMgr.isLockEnabled = checked
                                }
                            }
                        )
                    }

                    if (isLockEnabled) {
                        HorizontalDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showMethodChooser = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Protection Method", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(selectedMethod.displayName, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("Change ›", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTimeoutChooser = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Require Lock Timing", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(selectedTimeout.displayName, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("Change ›", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPinDialog = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Change PIN", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("Update ›", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide Sensitive Previews", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Blur medical and government docs on dashboard", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = hideSensitive,
                            onCheckedChange = {
                                hideSensitive = it
                                securityMgr.hideSensitivePreviews = it
                            }
                        )
                    }
                }
            }

            // Cloud Backup Section
            SectionCard(title = "Cloud Backup (Optional)", icon = Icons.Default.CloudSync) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic Google Drive Backup", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Encrypted backup of documents & metadata", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isAutoBackup,
                            onCheckedChange = {
                                isAutoBackup = it
                                syncMgr.isAutoBackupEnabled = it
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wi-Fi Only Backup", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Conserves mobile data", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isWifiOnly,
                            onCheckedChange = {
                                isWifiOnly = it
                                syncMgr.isWifiOnlyEnabled = it
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Last Backup Status", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(syncMgr.getLastBackupFormatted(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                showDriveDialog = true
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Drive Sync", fontSize = 12.sp)
                        }
                    }
                }
            }

            // AI Preferences Section
            SectionCard(title = "AI Document Explainer Settings", icon = Icons.Default.AutoAwesome) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Model: Google Gemini 3.5 Flash", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("AI Language: English (Urdu / Roman Urdu supported)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Style: Simple & Direct for everyday comprehension", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Medical Safety Disclaimer
            MedicalDisclaimerBanner()

            // Version info
            Text(
                text = "DocExplainer v1.0 • Offline-First Personal Document Vault",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }

    // Set PIN dialog
    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit Security PIN") },
            text = {
                OutlinedTextField(
                    value = newPinText,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPinText = it },
                    label = { Text("Enter 4 digits") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPinText.length == 4) {
                            securityMgr.setPin(newPinText)
                            isLockEnabled = true
                            securityMgr.isLockEnabled = true
                            showPinDialog = false
                            newPinText = ""
                            Toast.makeText(context, "PIN Protection Enabled", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = newPinText.length == 4
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Timeout chooser dialog
    if (showTimeoutChooser) {
        AlertDialog(
            onDismissRequest = { showTimeoutChooser = false },
            title = { Text("Require Lock Timing") },
            text = {
                Column {
                    LockTimeout.entries.forEach { timeout ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedTimeout = timeout
                                    securityMgr.lockTimeout = timeout
                                    showTimeoutChooser = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timeout.displayName,
                                fontSize = 14.sp,
                                fontWeight = if (selectedTimeout == timeout) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTimeout == timeout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Method chooser dialog
    if (showMethodChooser) {
        AlertDialog(
            onDismissRequest = { showMethodChooser = false },
            title = { Text("Lock Protection Method") },
            text = {
                Column {
                    LockMethod.entries.forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMethod = method
                                    securityMgr.lockMethod = method
                                    showMethodChooser = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = method.displayName,
                                fontSize = 14.sp,
                                fontWeight = if (selectedMethod == method) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedMethod == method) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Google Drive Sync Dialog
    if (showDriveDialog) {
        var passphrase by remember { mutableStateOf("") }
        var tokenInput by remember { mutableStateOf("") }
        var isWorking by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isWorking) showDriveDialog = false },
            title = { Text("Google Drive Cloud Sync", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Backup or restore your documents, receipts, and bills using military-grade AES-256-GCM encryption linked directly to Google Drive (DocAssist_Encrypted_Backup.pvault).",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Master Passphrase (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Google OAuth Token (optional for local snapshot)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isWorking && passphrase.length >= 6,
                        onClick = {
                            isWorking = true
                            coroutineScope.launch {
                                try {
                                    val tok = tokenInput.trim().ifEmpty { null }
                                    val res = viewModel.repository.pushToGoogleDrive(passphrase, tok)
                                    res.onSuccess {
                                        Toast.makeText(context, "Drive sync success: $it", Toast.LENGTH_LONG).show()
                                        showDriveDialog = false
                                    }.onFailure { e ->
                                        Toast.makeText(context, "Drive sync failed: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                                } finally {
                                    isWorking = false
                                }
                            }
                        }
                    ) {
                        Text("Push to Drive")
                    }
                    OutlinedButton(
                        enabled = !isWorking && passphrase.length >= 6,
                        onClick = {
                            isWorking = true
                            coroutineScope.launch {
                                try {
                                    val tok = tokenInput.trim().ifEmpty { null }
                                    val res = viewModel.repository.restoreFromGoogleDrive(passphrase, tok)
                                    res.onSuccess { count ->
                                        Toast.makeText(context, "Restored $count records from Drive!", Toast.LENGTH_LONG).show()
                                        showDriveDialog = false
                                    }.onFailure { e ->
                                        Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                                } finally {
                                    isWorking = false
                                }
                            }
                        }
                    ) {
                        Text("Restore")
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !isWorking, onClick = { showDriveDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
