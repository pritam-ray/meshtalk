package com.example.meshtalk.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.theme.AnnouncementBg
import com.example.meshtalk.theme.AnnouncementBorder
import com.example.meshtalk.theme.BubbleIncoming
import com.example.meshtalk.theme.BubbleOutgoing
import com.example.meshtalk.theme.MeshCyan
import com.example.meshtalk.theme.MeshError
import com.example.meshtalk.theme.MeshGreen
import com.example.meshtalk.theme.MeshOnSurfaceDim
import com.example.meshtalk.theme.MeshSuccess
import com.example.meshtalk.theme.MeshWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessageBubble(
    message: MessageEntity,
    modifier: Modifier = Modifier
) {
    when (message.messageType) {
        "ANNOUNCEMENT" -> AnnouncementMessage(message, modifier)
        "JOIN", "LEAVE" -> SystemMessage(message, modifier)
        else -> ChatBubble(message, modifier)
    }
}

@Composable
private fun ChatBubble(
    message: MessageEntity,
    modifier: Modifier = Modifier
) {
    val isFromMe = message.isFromMe
    val alignment = if (isFromMe) Alignment.End else Alignment.Start
    val bubbleShape = if (isFromMe) {
        RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = bubbleShape,
            color = if (isFromMe) BubbleOutgoing else BubbleIncoming,
            tonalElevation = if (isFromMe) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp, 8.dp)) {
                // Sender name + Digital Signature Fingerprint + Verification Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    val displayName = if (isFromMe) "You" else message.senderDisplayName.ifBlank { "User" }
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFromMe) MeshGreen else MeshCyan,
                        fontWeight = FontWeight.Bold
                    )

                    if (message.senderFingerprint.isNotBlank()) {
                        Text(
                            text = " #${message.senderFingerprint.take(4)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshOnSurfaceDim
                        )
                    }

                    // Anti-Impersonation Badge
                    if (message.isVerified) {
                        Text(
                            text = " ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshGreen,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = " ⚠️ IMPERSONATOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Message text
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp)
                )

                // Bottom row: time + status + hops
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.hopCount > 0) {
                        Text(
                            text = "${message.hopCount}⇢",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeshOnSurfaceDim,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }

                    Text(
                        text = formatTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MeshOnSurfaceDim
                    )

                    if (isFromMe) {
                        Text(
                            text = when (message.status) {
                                "PENDING" -> " ⏳"
                                "SENT" -> " ✓"
                                "DELIVERED" -> " ✓✓"
                                else -> " ✓"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (message.status) {
                                "DELIVERED" -> MeshSuccess
                                "PENDING" -> MeshWarning
                                else -> MeshOnSurfaceDim
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementMessage(
    message: MessageEntity,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AnnouncementBg,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnnouncementBorder.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "📢",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "Verified Announcement",
                    style = MaterialTheme.typography.labelLarge,
                    color = AnnouncementBorder,
                    fontWeight = FontWeight.Bold
                )
                if (message.isVerified) {
                    Text(
                        text = " ✓ VERIFIED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MeshGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                } else {
                    Text(
                        text = " ⚠️ UNVERIFIED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MeshError,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "from ${message.senderDisplayName} #${message.senderFingerprint.take(4)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MeshOnSurfaceDim
                )
                Text(
                    text = formatTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MeshOnSurfaceDim
                )
            }
        }
    }
}

@Composable
private fun SystemMessage(
    message: MessageEntity,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message.content,
            style = MaterialTheme.typography.labelSmall,
            color = MeshOnSurfaceDim,
            modifier = Modifier
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun MeshStatusIndicator(
    isActive: Boolean,
    peerCount: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val dotColor by animateColorAsState(
        targetValue = when {
            peerCount > 0 -> MeshGreen
            isActive -> MeshWarning
            else -> MeshOnSurfaceDim
        },
        label = "dotColor"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(if (peerCount > 0 || isActive) alpha else 1f)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = when {
                peerCount > 0 -> "$peerCount peer${if (peerCount > 1) "s" else ""}"
                isActive -> "Scanning..."
                else -> "Offline"
            },
            style = MaterialTheme.typography.labelMedium,
            color = dotColor,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
