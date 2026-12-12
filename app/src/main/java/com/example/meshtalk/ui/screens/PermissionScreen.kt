package com.example.meshtalk.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.meshtalk.mesh.MeshService
import com.example.meshtalk.theme.MeshCyan
import com.example.meshtalk.theme.MeshError
import com.example.meshtalk.theme.MeshGreen
import com.example.meshtalk.theme.MeshOnSurfaceDim
import com.example.meshtalk.theme.MeshPurple
import com.example.meshtalk.theme.MeshPurpleDark
import com.example.meshtalk.theme.MeshSurfaceVariant
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun PermissionScreen(
    onAllGranted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var deniedPermanently by remember { mutableStateOf(false) }
    var deniedOnce by remember { mutableStateOf(false) }

    val permissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    LaunchedEffect(Unit) {
        if (MeshService.hasPermissions(context)) {
            onAllGranted()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (MeshService.hasPermissions(context)) {
            onAllGranted()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (MeshService.hasPermissions(context)) {
            onAllGranted()
        } else {
            deniedOnce = true
            val activity = context as? Activity
            val missingRequired = permissions.filter { perm ->
                perm != Manifest.permission.POST_NOTIFICATIONS &&
                    perm != Manifest.permission.ACCESS_COARSE_LOCATION &&
                    ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
            }
            deniedPermanently = activity != null && missingRequired.any { perm ->
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bg")
    val bgAlpha by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(tween(3000), RepeatMode.Reverse),
        label = "bgPulse"
    )

    Scaffold(
        modifier = modifier.navigationBarsPadding(),
        bottomBar = {
            // FIXED VISIBLE START BUTTON AT BOTTOM
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (deniedOnce) {
                        Text(
                            text = if (deniedPermanently) {
                                "Permissions were denied. Enable Bluetooth and Location in App Settings."
                            } else {
                                "Bluetooth and Location permissions are required for offline mesh."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MeshError,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Button(
                        onClick = { launcher.launch(permissions.toTypedArray()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MeshPurple)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CellTower, contentDescription = null, tint = MeshCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GRANT PERMISSIONS & START MESH",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (deniedPermanently) {
                        TextButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            }
                        ) {
                            Text("Open App Settings", color = MeshCyan)
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .drawBehind {
                    val dotColor = MeshPurple.copy(alpha = bgAlpha)
                    val spacing = 60.dp.toPx()
                    for (x in 0..((size.width / spacing).toInt() + 1)) {
                        for (y in 0..((size.height / spacing).toInt() + 1)) {
                            drawCircle(
                                color = dotColor,
                                radius = 2.dp.toPx(),
                                center = Offset(x * spacing, y * spacing)
                            )
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val pulseAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.5f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
                    label = "iconPulse"
                )

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(MeshPurple, MeshPurpleDark, MaterialTheme.colorScheme.background)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CellTower,
                        contentDescription = null,
                        tint = MeshCyan,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "MeshTalk",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MeshPurple,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Offline Multi-Layer Encrypted Mesh",
                    style = MaterialTheme.typography.titleSmall,
                    color = MeshCyan,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // --- HOW MESHTALK WORKS QUICK GUIDE ---
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MeshSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MeshPurple.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.HelpOutline, contentDescription = null, tint = MeshCyan, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "How MeshTalk Works (Quick Guide)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        GuidePoint(
                            icon = Icons.Default.Key,
                            title = "1-Click Copy Join Codes",
                            desc = "Share 6-character codes (e.g. ABC123) with nearby friends. Tap any code to copy instantly!"
                        )
                        GuidePoint(
                            icon = Icons.Default.Lock,
                            title = "Pre-Shared Secret Encryption",
                            desc = "Set a secret passphrase beforehand. Only people with the key can decrypt and read messages."
                        )
                        GuidePoint(
                            icon = Icons.Default.VerifiedUser,
                            title = "Anti-Impersonation Fingerprint",
                            desc = "Every message carries an ECDSA digital signature. Real leader messages show ✓ Verified (#A7F2)."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Required Android Radio Permissions:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MeshOnSurfaceDim,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )

                PermissionItem(Icons.Default.Bluetooth, "Bluetooth LE", "Discover and link with nearby devices")
                PermissionItem(Icons.Default.LocationOn, "Location Access", "Required by Android for BLE radio scanning")
                PermissionItem(Icons.Default.Wifi, "Wi-Fi Direct", "High-speed peer-to-peer data transport")
                PermissionItem(Icons.Default.Notifications, "Mesh Foreground Service", "Keeps mesh connection active in crowded zones")

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun GuidePoint(icon: ImageVector, title: String, desc: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = MeshGreen, modifier = Modifier
            .size(18.dp)
            .padding(top = 2.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MeshCyan)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MeshOnSurfaceDim)
        }
    }
}

@Composable
private fun PermissionItem(icon: ImageVector, title: String, description: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MeshPurple.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MeshCyan, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MeshOnSurfaceDim
                )
            }
        }
    }
}
