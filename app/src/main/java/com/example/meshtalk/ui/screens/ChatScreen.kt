package com.example.meshtalk.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.meshtalk.mesh.MeshService
import com.example.meshtalk.theme.BubbleOutgoing
import com.example.meshtalk.theme.MeshCyan
import com.example.meshtalk.theme.MeshGreen
import com.example.meshtalk.theme.MeshOnSurfaceDim
import com.example.meshtalk.theme.MeshPurple
import com.example.meshtalk.theme.MeshSurfaceElevated
import com.example.meshtalk.theme.MeshSurfaceVariant
import com.example.meshtalk.ui.components.MessageBubble
import com.example.meshtalk.ui.viewmodels.ChatViewModel

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    groupId: String,
    meshService: MeshService?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LaunchedEffect(groupId) {
        viewModel.loadGroup(groupId)
    }

    DisposableEffect(groupId) {
        viewModel.setChatVisible(true, groupId)
        onDispose {
            viewModel.setChatVisible(false, groupId)
        }
    }

    LaunchedEffect(meshService) {
        meshService?.sendError?.collect { err ->
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
        }
    }

    val messages by viewModel.messages.collectAsState()
    val group by viewModel.group.collectAsState()
    var messageText by remember { mutableStateOf("") }
    var isAnnouncement by remember { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var secretKeyInput by remember { mutableStateOf("") }

    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        modifier = modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = if (group?.groupType == "BROADCAST")
                                            listOf(MeshCyan, MeshGreen)
                                        else
                                            listOf(MeshPurple, BubbleOutgoing)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (group?.groupName?.firstOrNull() ?: "?").toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = group?.groupName ?: "Loading...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // 1-CLICK COPY JOIN CODE CHIP
                                Surface(
                                    modifier = Modifier.clickable {
                                        val code = group?.joinCode ?: ""
                                        if (code.isNotBlank()) {
                                            clipboardManager.setText(AnnotatedString(code))
                                            Toast.makeText(context, "Join Code '$code' copied to clipboard!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    color = MeshPurple.copy(alpha = 0.2f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Code: ${group?.joinCode ?: "..."}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MeshCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copy Join Code",
                                            tint = MeshCyan,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }

                                if (!group?.secretKey.isNullOrBlank()) {
                                    Text(
                                        text = " • 🔒 E2EE Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeshGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 4.dp)
                                    )
                                }
                            }
                        }
                    }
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
                actions = {
                    IconButton(onClick = {
                        secretKeyInput = group?.secretKey ?: ""
                        showKeyDialog = true
                    }) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Set Secret Key",
                            tint = if (!group?.secretKey.isNullOrBlank()) MeshGreen else MeshOnSurfaceDim
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                reverseLayout = false
            ) {
                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MeshGreen.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MeshGreen,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Encrypted Mesh Channel",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MeshOnSurfaceDim
                                )
                                Text(
                                    text = "Set a secret passphrase with the 🔒 icon\nto enable end-to-end encryption",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MeshOnSurfaceDim
                                )
                            }
                        }
                    }
                }
                items(messages, key = { it.messageId }) { message ->
                    MessageBubble(message = message)
                }
            }

            // Input bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column {
                    if (isAnnouncement) {
                        Text(
                            text = "📢 Announcement mode — message will be highlighted for all members",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = { isAnnouncement = !isAnnouncement },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                Icons.Default.Campaign,
                                contentDescription = "Toggle Announcement",
                                tint = if (isAnnouncement) MeshCyan else MeshOnSurfaceDim,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        TextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = {
                                Text(
                                    if (isAnnouncement) "Type announcement..."
                                    else "Type message...",
                                    color = MeshOnSurfaceDim
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MeshSurfaceVariant,
                                unfocusedContainerColor = MeshSurfaceVariant,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = MeshPurple,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            maxLines = 4,
                            singleLine = false
                        )

                        IconButton(
                            onClick = {
                                if (messageText.isNotBlank()) {
                                    if (meshService == null) {
                                        Toast.makeText(context, "Connecting to mesh service, please try again", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val type = if (isAnnouncement) "ANNOUNCEMENT" else "TEXT"
                                        meshService.sendMessage(groupId, messageText.trim(), type)
                                        messageText = ""
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (messageText.isNotBlank()) MeshPurple
                                    else MeshSurfaceVariant
                                )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (messageText.isNotBlank())
                                    MaterialTheme.colorScheme.onPrimary
                                else MeshOnSurfaceDim,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Secret Key Dialog with 1-Click Copy
        if (showKeyDialog) {
            AlertDialog(
                onDismissRequest = { showKeyDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MeshGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pre-Shared Secret Key")
                    }
                },
                text = {
                    Column {
                        Text(
                            "Agree on a secret passphrase with your group/partner beforehand. Only people with this key can read messages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MeshOnSurfaceDim
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = secretKeyInput,
                            onValueChange = { secretKeyInput = it },
                            label = { Text("Secret Passphrase") },
                            placeholder = { Text("e.g. SecretPassword123") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            trailingIcon = {
                                if (secretKeyInput.isNotBlank()) {
                                    IconButton(onClick = {
                                        clipboardManager.setText(AnnotatedString(secretKeyInput))
                                        Toast.makeText(context, "Passphrase copied!", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Passphrase", tint = MeshGreen)
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MeshGreen,
                                unfocusedBorderColor = MeshSurfaceElevated,
                                cursorColor = MeshGreen,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.updateSecretKey(secretKeyInput.trim())
                            showKeyDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MeshGreen)
                    ) {
                        Text("Save Key", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showKeyDialog = false }) {
                        Text("Cancel", color = MeshOnSurfaceDim)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }
    }
}
