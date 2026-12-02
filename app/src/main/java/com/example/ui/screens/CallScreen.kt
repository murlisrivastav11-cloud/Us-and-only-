package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CallSignal
import com.example.data.model.PrivateRoom
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RosePink
import com.example.ui.theme.WarningAmber

@Composable
fun CallScreen(
    room: PrivateRoom,
    currentUserId: String,
    callSignalsState: UiState<List<CallSignal>>,
    onStartCall: (callType: String) -> Unit,
    onUpdateCallStatus: (callId: String, status: String) -> Unit,
    onBack: () -> Unit
) {
    val signals = (callSignalsState as? UiState.Success)?.data.orEmpty()
    val activeSignal = signals.firstOrNull { it.status == "ringing" || it.status == "accepted" }
    val partnerName = room.partnerName(currentUserId)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Text("Audio & Video Calls", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Firestore WebRTC call signaling with $partnerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Honest WebRTC STUN/TURN Configuration Notice
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "WebRTC Signaling Active · Media Relay Notice",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Call invitations, accept/reject, and hang-up signals sync live via Firestore. " +
                                    "Live peer-to-peer audio/video streams require adding an Android WebRTC peer engine with STUN/TURN ICE servers. No simulated call audio is faked here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Active Call Signal Card or Launch Buttons
            item {
                if (activeSignal != null) {
                    val isCaller = activeSignal.callerId == currentUserId
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.5.dp, ElectricViolet),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ElectricViolet.copy(alpha = 0.2f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (activeSignal.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = null,
                                        tint = RosePink,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (activeSignal.callType == "video") "Video Call Signal" else "Audio Call Signal",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = when (activeSignal.status) {
                                    "ringing" -> if (isCaller) "Ringing $partnerName..." else "Incoming from ${activeSignal.callerName}"
                                    "accepted" -> "Signaling accepted · Awaiting WebRTC STUN/TURN media transport"
                                    else -> activeSignal.status
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricBlue
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!isCaller && activeSignal.status == "ringing") {
                                    Button(
                                        onClick = { onUpdateCallStatus(activeSignal.id, "accepted") },
                                        colors = ButtonDefaults.buttonColors(containerColor = OnlineEmerald),
                                        modifier = Modifier.testTag("call_accept_button")
                                    ) {
                                        Text("Accept", color = Color.Black)
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateCallStatus(activeSignal.id, "rejected") },
                                        modifier = Modifier.testTag("call_reject_button")
                                    ) {
                                        Text("Reject", color = MaterialTheme.colorScheme.error)
                                    }
                                } else {
                                    Button(
                                        onClick = { onUpdateCallStatus(activeSignal.id, "ended") },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.testTag("call_end_button")
                                    ) {
                                        Icon(Icons.Filled.CallEnd, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("End Signal")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onStartCall("audio") },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("start_audio_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Audio Call")
                        }
                        Button(
                            onClick = { onStartCall("video") },
                            colors = ButtonDefaults.buttonColors(containerColor = RosePink),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("start_video_call_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Video Call")
                        }
                    }
                }
            }

            // Recent Signaling Log
            if (signals.isNotEmpty()) {
                item {
                    Text("Recent Call Signals", style = MaterialTheme.typography.titleMedium)
                }
                items(signals.take(10), key = { it.id }) { sig ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (sig.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                    contentDescription = null,
                                    tint = ElectricBlue
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("${sig.callerName} · ${sig.callType.uppercase()}", style = MaterialTheme.typography.titleMedium)
                                    Text("Status: ${sig.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomingCallDialog(
    signal: CallSignal,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onReject,
        title = {
            Text(
                if (signal.callType == "video") "Incoming Video Call" else "Incoming Audio Call"
            )
        },
        text = {
            Text("${signal.callerName} is inviting you to a private ${signal.callType} call signal.")
        },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag("incoming_call_accept")) {
                Text("Accept", color = OnlineEmerald)
            }
        },
        dismissButton = {
            TextButton(onClick = onReject, modifier = Modifier.testTag("incoming_call_reject")) {
                Text("Decline", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
