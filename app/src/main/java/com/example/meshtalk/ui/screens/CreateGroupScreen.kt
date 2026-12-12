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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.meshtalk.theme.MeshCyan
import com.example.meshtalk.theme.MeshGreen
import com.example.meshtalk.theme.MeshOnSurfaceDim
import com.example.meshtalk.theme.MeshPurple
import com.example.meshtalk.theme.MeshSurfaceElevated
import com.example.meshtalk.theme.MeshSurfaceVariant
import com.example.meshtalk.ui.viewmodels.CreateGroupViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    viewModel: CreateGroupViewModel,
    onBack: () -> Unit,
    onGroupCreated: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val error by viewModel.error.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.navigationEvent.collect { group ->
            onGroupCreated(group.groupId)
        }
    }

    LaunchedEffect(error) {
        error?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearError()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "New Group / Channel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.resetState()
                        onBack()
                    }) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Modern Segmented Tab Toggle
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTab = 0 },
                        color = if (selectedTab == 0) MeshPurple else Color.Transparent
                    ) {
                        Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Create Channel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedTab == 0) Color.White else MeshOnSurfaceDim
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTab = 1 },
                        color = if (selectedTab == 1) MeshCyan else Color.Transparent
                    ) {
                        Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "Join Channel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedTab == 1) Color.Black else MeshOnSurfaceDim
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> CreateGroupTab(viewModel)
                1 -> JoinGroupTab(viewModel)
            }
        }
    }
}

@Composable
private fun CreateGroupTab(viewModel: CreateGroupViewModel) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }
    var isBroadcast by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Group Type",
            style = MaterialTheme.typography.titleSmall,
            color = MeshOnSurfaceDim
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TypeCard(
                icon = { Icon(Icons.Default.Forum, null, tint = MeshPurple, modifier = Modifier.padding(bottom = 4.dp)) },
                title = "Chat",
                subtitle = "Everyone can send",
                isSelected = !isBroadcast,
                onClick = { isBroadcast = false },
                modifier = Modifier.weight(1f)
            )
            TypeCard(
                icon = { Icon(Icons.Default.Campaign, null, tint = MeshCyan, modifier = Modifier.padding(bottom = 4.dp)) },
                title = "Broadcast",
                subtitle = "One-to-many",
                isSelected = isBroadcast,
                onClick = { isBroadcast = true },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Group Name") },
            placeholder = { Text("e.g., Student Group Alpha", color = MeshOnSurfaceDim) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MeshPurple,
                unfocusedBorderColor = MeshSurfaceElevated,
                cursorColor = MeshPurple,
                focusedLabelColor = MeshPurple,
                unfocusedLabelColor = MeshOnSurfaceDim,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        OutlinedTextField(
            value = secretKey,
            onValueChange = { secretKey = it },
            label = { Text("Secret Passphrase (Optional E2EE)") },
            placeholder = { Text("Pre-shared secret key for decryption", color = MeshOnSurfaceDim) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            trailingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MeshGreen) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MeshGreen,
                unfocusedBorderColor = MeshSurfaceElevated,
                cursorColor = MeshGreen,
                focusedLabelColor = MeshGreen,
                unfocusedLabelColor = MeshOnSurfaceDim,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description (optional)") },
            placeholder = { Text("Channel objective or meeting point", color = MeshOnSurfaceDim) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            maxLines = 2,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MeshPurple,
                unfocusedBorderColor = MeshSurfaceElevated,
                cursorColor = MeshPurple,
                focusedLabelColor = MeshPurple,
                unfocusedLabelColor = MeshOnSurfaceDim,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                viewModel.createGroup(
                    name = name.trim(),
                    description = description.trim(),
                    type = if (isBroadcast) "BROADCAST" else "CHAT",
                    secretKey = secretKey.trim()
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MeshPurple),
            enabled = name.isNotBlank()
        ) {
            Text(
                "Create Group",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun JoinGroupTab(viewModel: CreateGroupViewModel) {
    var joinCode by remember { mutableStateOf("") }
    var secretKey by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MeshCyan.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = null,
                tint = MeshCyan,
                modifier = Modifier.size(36.dp)
            )
        }

        Text(
            text = "Enter Join Code",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "Enter the 6-character code shared by your group leader",
            style = MaterialTheme.typography.bodyMedium,
            color = MeshOnSurfaceDim,
            textAlign = TextAlign.Center
        )

        OutlinedTextField(
            value = joinCode,
            onValueChange = { if (it.length <= 6) joinCode = it.uppercase() },
            label = { Text("Join Code") },
            placeholder = { Text("ABC123", color = MeshOnSurfaceDim) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                letterSpacing = androidx.compose.ui.unit.TextUnit(8f, androidx.compose.ui.unit.TextUnitType.Sp)
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MeshCyan,
                unfocusedBorderColor = MeshSurfaceElevated,
                cursorColor = MeshCyan,
                focusedLabelColor = MeshCyan,
                unfocusedLabelColor = MeshOnSurfaceDim,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        OutlinedTextField(
            value = secretKey,
            onValueChange = { secretKey = it },
            label = { Text("Secret Passphrase (Optional E2EE)") },
            placeholder = { Text("Pre-shared key if channel is encrypted", color = MeshOnSurfaceDim) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            trailingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MeshGreen) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MeshGreen,
                unfocusedBorderColor = MeshSurfaceElevated,
                cursorColor = MeshGreen,
                focusedLabelColor = MeshGreen,
                unfocusedLabelColor = MeshOnSurfaceDim,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = { viewModel.joinGroup(joinCode.trim(), secretKey.trim()) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MeshCyan),
            enabled = joinCode.length == 6
        ) {
            Text(
                "Join Group",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black
            )
        }
    }
}

@Composable
private fun TypeCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MeshPurple.copy(alpha = 0.15f) else MeshSurfaceVariant,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MeshPurple) else null,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            icon()
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MeshOnSurfaceDim
            )
        }
    }
}
