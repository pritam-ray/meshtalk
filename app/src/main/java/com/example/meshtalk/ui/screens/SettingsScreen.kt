package com.example.meshtalk.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SignalCellular4Bar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.meshtalk.theme.MeshCyan
import com.example.meshtalk.theme.MeshGreen
import com.example.meshtalk.theme.MeshOnSurfaceDim
import com.example.meshtalk.theme.MeshPurple
import com.example.meshtalk.theme.MeshSurfaceElevated
import com.example.meshtalk.theme.MeshWarning
import com.example.meshtalk.ui.viewmodels.SettingsViewModel

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onDisplayNameChanged: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayName by viewModel.displayName.collectAsState()
    val connectedPeers by viewModel.connectedPeers.collectAsState()
    val allPeers by viewModel.allPeers.collectAsState()
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf(displayName) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MeshOnSurfaceDim
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile section
            item {
                SectionHeader("Profile")
            }

            item {
                SettingsCard {
                    Column {
                        // Display name
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Display Name",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeshOnSurfaceDim
                                )
                                if (editingName) {
                                    OutlinedTextField(
                                        value = nameInput,
                                        onValueChange = { nameInput = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MeshPurple,
                                            unfocusedBorderColor = MeshSurfaceElevated,
                                            cursorColor = MeshPurple,
                                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                } else {
                                    Text(
                                        displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (editingName) {
                                        if (viewModel.updateDisplayName(nameInput)) {
                                            onDisplayNameChanged()
                                        }
                                        editingName = false
                                    } else {
                                        nameInput = displayName
                                        editingName = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeshPurple.copy(alpha = 0.2f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    if (editingName) "Save" else "Edit",
                                    color = MeshPurple
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MeshSurfaceElevated
                        )

                        // Key Fingerprint
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Cryptographic Fingerprint (Identity)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeshOnSurfaceDim
                                )
                                Text(
                                    "#${viewModel.fingerprint} (ECDSA P-256)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MeshGreen
                                )
                            }
                            IconButton(onClick = {
                                clipboardManager.setText(AnnotatedString("#${viewModel.fingerprint}"))
                                Toast.makeText(context, "Fingerprint copied!", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy Fingerprint",
                                    tint = MeshOnSurfaceDim
                                )
                            }
                        }

                        // Device ID
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Device ID",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeshOnSurfaceDim
                                )
                                Text(
                                    viewModel.deviceId.take(12) + "...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = {
                                clipboardManager.setText(AnnotatedString(viewModel.deviceId))
                                Toast.makeText(context, "Device ID copied!", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = MeshOnSurfaceDim
                                )
                            }
                        }
                    }
                }
            }

            // Mesh Network section
            item {
                SectionHeader("Mesh Network")
            }

            item {
                SettingsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        StatItem(
                            value = connectedPeers.size.toString(),
                            label = "Connected",
                            color = if (connectedPeers.isNotEmpty()) MeshGreen else MeshOnSurfaceDim
                        )
                        StatItem(
                            value = allPeers.size.toString(),
                            label = "Total Seen",
                            color = MeshCyan
                        )
                    }
                }
            }

            // Connected Peers
            if (connectedPeers.isNotEmpty()) {
                item {
                    SectionHeader("Connected Peers")
                }

                items(connectedPeers, key = { it.deviceId }) { peer ->
                    SettingsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MeshGreen.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MeshGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    peer.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "ID: ${peer.deviceId.take(8)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MeshOnSurfaceDim
                                )
                            }
                            Icon(
                                Icons.Default.SignalCellular4Bar,
                                contentDescription = null,
                                tint = MeshGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // About section
            item {
                SectionHeader("About")
            }

            item {
                SettingsCard {
                    Column {
                        Text(
                            "MeshTalk v1.0",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MeshPurple
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Offline mesh messaging for crowds, rallies, and emergencies. No internet required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MeshOnSurfaceDim
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MeshPurple,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsCard(
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        tonalElevation = 1.dp
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun StatItem(
    value: String,
    label: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MeshOnSurfaceDim
        )
    }
}
