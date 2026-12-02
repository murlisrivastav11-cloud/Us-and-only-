package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CuratedPrompts
import com.example.data.model.PrivateRoom
import com.example.ui.theme.BrandGradient
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RosePink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun DashboardScreen(
    room: PrivateRoom,
    currentUserId: String,
    myName: String,
    unreadMessages: Int,
    memoriesCount: Int,
    unreadLettersCount: Int,
    todayDateKey: String,
    todayAnsweredByMe: Boolean,
    onOpenChat: () -> Unit,
    onOpenMemories: () -> Unit,
    onOpenLetters: () -> Unit,
    onOpenDailyQuestions: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenSharedSpace: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveCountdown: (String, Long) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var showCountdownDialog by remember { mutableStateOf(false) }

    val partnerName = room.partnerName(currentUserId)
    val isPaired = room.memberUids.size == 2
    val partnerOnline = room.partnerOnline(currentUserId)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "US & ONLY",
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.sp),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isPaired) "Private space with $partnerName" else "Your private space is ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onOpenCalls,
                            modifier = Modifier.size(48.dp).testTag("dashboard_calls_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = "Audio and video calls",
                                tint = ElectricBlue
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(48.dp).testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Couple Presence Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        ElectricViolet.copy(alpha = 0.18f),
                                        RosePink.copy(alpha = 0.14f),
                                        ElectricBlue.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarCircle(
                                        initial = myName.firstOrNull()?.uppercase() ?: "U",
                                        gradient = listOf(ElectricViolet, RosePink)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = RosePink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    AvatarCircle(
                                        initial = if (isPaired) partnerName.firstOrNull()?.uppercase() ?: "P" else "?",
                                        gradient = listOf(ElectricBlue, ElectricViolet)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (isPaired) "$myName & $partnerName" else "$myName (Waiting)",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            !isPaired -> ElectricBlue
                                                            partnerOnline -> OnlineEmerald
                                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                        }
                                                    )
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    !isPaired -> "1 of 2 accounts joined"
                                                    partnerOnline -> "$partnerName is online"
                                                    else -> "$partnerName is offline"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (!isPaired) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "PRIVATE INVITE CODE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = room.inviteCode,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    letterSpacing = 3.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = ElectricBlue
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clip.setPrimaryClip(ClipData.newPlainText("Invite Code", room.inviteCode))
                                                    onFeedback("Invite code ${room.inviteCode} copied!")
                                                },
                                                modifier = Modifier.size(48.dp).testTag("copy_invite_code_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = "Copy invite code",
                                                    tint = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(
                                                            Intent.EXTRA_TEXT,
                                                            "Join my private Us & Only room with invite code: ${room.inviteCode}"
                                                        )
                                                    }
                                                    context.startActivity(Intent.createChooser(sendIntent, "Share Invite Code"))
                                                },
                                                modifier = Modifier.size(48.dp).testTag("share_invite_code_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Share,
                                                    contentDescription = "Share invite code",
                                                    tint = RosePink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Countdown Widget
            item {
                val targetMs = room.countdownTargetMs ?: 0L
                val title = room.countdownTitle?.takeIf { it.isNotBlank() } ?: "Next Special Moment"
                val daysLeft = if (targetMs > 0L) {
                    val diff = targetMs - System.currentTimeMillis()
                    TimeUnit.MILLISECONDS.toDays(diff).coerceAtLeast(0L)
                } else null

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCountdownDialog = true }
                        .testTag("countdown_widget_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElectricBlue.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Event,
                                        contentDescription = null,
                                        tint = ElectricBlue
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (daysLeft != null) {
                                        val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(targetMs))
                                        "$dateStr · Tap to edit"
                                    } else {
                                        "Tap to set a shared countdown date"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (daysLeft != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$daysLeft",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = RosePink
                                )
                                Text(
                                    text = "days",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.EditCalendar,
                                contentDescription = "Set countdown",
                                tint = ElectricViolet
                            )
                        }
                    }
                }
            }

            // Daily Question Teaser
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDailyQuestions)
                        .testTag("dashboard_daily_question_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "TODAY'S DAILY QUESTION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricViolet
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (todayAnsweredByMe) OnlineEmerald.copy(alpha = 0.2f) else RosePink.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (todayAnsweredByMe) "Answered" else "Answer Now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (todayAnsweredByMe) OnlineEmerald else RosePink,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = CuratedPrompts.questionForDate(todayDateKey),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Bento Feature Grid (2 columns)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoTile(
                            title = "Private Chat",
                            subtitle = if (unreadMessages > 0) "$unreadMessages unread" else "Real-time messaging",
                            icon = Icons.AutoMirrored.Filled.Chat,
                            accent = ElectricViolet,
                            badgeCount = unreadMessages,
                            onClick = onOpenChat,
                            modifier = Modifier.weight(1f).testTag("tile_chat")
                        )
                        BentoTile(
                            title = "Memories",
                            subtitle = "$memoriesCount saved cards",
                            icon = Icons.Filled.PhotoAlbum,
                            accent = RosePink,
                            badgeCount = 0,
                            onClick = onOpenMemories,
                            modifier = Modifier.weight(1f).testTag("tile_memories")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoTile(
                            title = "Letters",
                            subtitle = if (unreadLettersCount > 0) "$unreadLettersCount new letter" else "Write & send notes",
                            icon = Icons.Filled.Mail,
                            accent = ElectricBlue,
                            badgeCount = unreadLettersCount,
                            onClick = onOpenLetters,
                            modifier = Modifier.weight(1f).testTag("tile_letters")
                        )
                        BentoTile(
                            title = "Games",
                            subtitle = "Truth, Would You Rather",
                            icon = Icons.Filled.SportsEsports,
                            accent = ElectricViolet,
                            badgeCount = 0,
                            onClick = onOpenGames,
                            modifier = Modifier.weight(1f).testTag("tile_games")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoTile(
                            title = "Shared Space",
                            subtitle = "Notes, to-dos & dates",
                            icon = Icons.Filled.Quiz,
                            accent = OnlineEmerald,
                            badgeCount = 0,
                            onClick = onOpenSharedSpace,
                            modifier = Modifier.weight(1f).testTag("tile_shared_space")
                        )
                        BentoTile(
                            title = "Audio & Video",
                            subtitle = "Call signaling",
                            icon = Icons.Filled.Call,
                            accent = RosePink,
                            badgeCount = 0,
                            onClick = onOpenCalls,
                            modifier = Modifier.weight(1f).testTag("tile_calls")
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showCountdownDialog) {
        CountdownEditorDialog(
            initialTitle = room.countdownTitle.orEmpty(),
            initialTargetMs = room.countdownTargetMs ?: (System.currentTimeMillis() + TimeUnit.DAYS.toMillis(30)),
            onSave = { title, targetMs ->
                onSaveCountdown(title, targetMs)
                showCountdownDialog = false
            },
            onDismiss = { showCountdownDialog = false }
        )
    }
}

@Composable
private fun AvatarCircle(initial: String, gradient: List<Color>) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
private fun BentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (badgeCount > 0) {
                    Badge(containerColor = RosePink, contentColor = Color.White) {
                        Text(badgeCount.toString())
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CountdownEditorDialog(
    initialTitle: String,
    initialTargetMs: Long,
    onSave: (String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultDateStr = remember(initialTargetMs) {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(initialTargetMs))
    }
    var title by remember { mutableStateOf(initialTitle.ifBlank { "Our Next Anniversary" }) }
    var dateText by remember { mutableStateOf(defaultDateStr) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Shared Countdown") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80); error = null },
                    label = { Text("Event title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("countdown_title_input")
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it.take(10); error = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    placeholder = { Text("2027-02-14") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("countdown_date_input")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = try {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateText.trim())
                    } catch (_: Exception) {
                        null
                    }
                    when {
                        title.isBlank() -> error = "Enter an event title."
                        parsed == null -> error = "Use YYYY-MM-DD format (e.g. 2027-02-14)."
                        else -> onSave(title.trim(), parsed.time)
                    }
                },
                modifier = Modifier.testTag("countdown_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
