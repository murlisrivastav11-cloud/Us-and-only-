package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.PrivateRoom
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryButtonGradient
import com.example.ui.theme.RosePink
import com.example.ui.theme.SentBubbleGradient
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

private val QUICK_EMOJIS = listOf(
    "❤️", "✨", "🥰", "😘", "🥺", "🔥", "🎉", "🌙", "☕", "🌸", "💌", "🫶", "😂", "🤩", "🎶", "💫"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    room: PrivateRoom,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    onSendMessage: (String, String, ChatMessage?) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onBookmarkMemory: (ChatMessage) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }
    var showEmojiPicker by remember { mutableStateOf(false) }

    // Media picker preview + Firebase Storage setup info (zero-permission Android Photo Picker)
    var pickedMediaUri by remember { mutableStateOf<Uri?>(null) }
    var pickedMediaSummary by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mimeType = context.contentResolver.getType(uri) ?: "image/*"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeCol = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst() && sizeCol >= 0) {
                    sizeBytes = cursor.getLong(sizeCol)
                }
            }
            val sizeMb = sizeBytes / (1024.0 * 1024.0)
            val validSize = sizeBytes <= 10L * 1024L * 1024L
            pickedMediaUri = uri
            pickedMediaSummary = buildString {
                append("Type: $mimeType · Size: ${String.format(Locale.US, "%.2f", sizeMb)} MB ")
                append(if (validSize) "(Valid)" else "(Exceeds 10 MB limit)")
            }
        }
    }

    val partnerName = room.partnerName(currentUserId)
    val partnerOnline = room.partnerOnline(currentUserId)
    val partnerTyping = room.partnerTyping(currentUserId)
    val isPaired = room.memberUids.size == 2

    // Debounced typing indicator
    LaunchedEffect(inputText) {
        if (inputText.isNotBlank()) {
            onTypingChange(true)
            delay(2500)
            onTypingChange(false)
        } else {
            onTypingChange(false)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onTypingChange(false) }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            onMarkRead(messages)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(SentBubbleGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isPaired) partnerName.firstOrNull()?.uppercase() ?: "P" else "U",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isPaired) partnerName else "Private Room (${room.inviteCode})",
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
                                            partnerTyping -> RosePink
                                            partnerOnline -> OnlineEmerald
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        }
                                    )
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    !isPaired -> "Waiting for partner to join"
                                    partnerTyping -> "Typing..."
                                    partnerOnline -> "Online now"
                                    else -> "Offline"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (partnerTyping) RosePink else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = onStartAudioCall,
                        modifier = Modifier.size(48.dp).testTag("chat_audio_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Start audio call",
                            tint = ElectricBlue
                        )
                    }
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier.size(48.dp).testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Start video call",
                            tint = ElectricViolet
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        // Messages List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = ElectricViolet
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = RosePink.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Your Private Conversation Begins Here",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Messages sync in real time via Firestore. Long-press any message to reply, save as a Memory, or delete.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val isReadByPartner = msg.readBy.size >= 2
                                MessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    isReadByPartner = isReadByPartner,
                                    onTapOrLongPress = { selectedMessageForActions = msg }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reply Preview Bar
        AnimatedVisibility(visible = replyingTo != null) {
            val reply = replyingTo
            if (reply != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to ${reply.senderName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                            Text(
                                text = reply.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyingTo = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply")
                        }
                    }
                }
            }
        }

        // Quick Emoji Picker Drawer
        AnimatedVisibility(visible = showEmojiPicker) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(QUICK_EMOJIS) { emoji ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { inputText += emoji },
                                    onLongClick = {
                                        onSendMessage(emoji, "emoji", replyingTo)
                                        replyingTo = null
                                        showEmojiPicker = false
                                    }
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }

        // Message Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showEmojiPicker = !showEmojiPicker },
                    modifier = Modifier.size(48.dp).testTag("chat_emoji_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEmotions,
                        contentDescription = "Toggle emoji picker",
                        tint = if (showEmojiPicker) RosePink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.size(48.dp).testTag("chat_media_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = "Share photo or video",
                        tint = ElectricBlue
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(2000) },
                    placeholder = { Text("Write a private message...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Spacer(Modifier.width(8.dp))

                val canSend = inputText.trim().isNotEmpty()
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) PrimaryButtonGradient
                            else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceVariant)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = {
                            if (canSend) {
                                onSendMessage(inputText.trim(), "text", replyingTo)
                                inputText = ""
                                replyingTo = null
                                showEmojiPicker = false
                            }
                        },
                        enabled = canSend,
                        modifier = Modifier.fillMaxSize().testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Message Action Dialog (Reply, Save to Memories, Delete own)
    val actionMsg = selectedMessageForActions
    if (actionMsg != null) {
        val isMine = actionMsg.senderId == currentUserId
        AlertDialog(
            onDismissRequest = { selectedMessageForActions = null },
            title = { Text("Message Options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "\"${actionMsg.text.take(120)}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            replyingTo = actionMsg
                            selectedMessageForActions = null
                        },
                        modifier = Modifier.fillMaxWidth().testTag("msg_action_reply")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reply to message")
                    }
                    TextButton(
                        onClick = {
                            onBookmarkMemory(actionMsg)
                            selectedMessageForActions = null
                        },
                        modifier = Modifier.fillMaxWidth().testTag("msg_action_save_memory")
                    ) {
                        Icon(Icons.Filled.BookmarkAdded, contentDescription = null, tint = RosePink)
                        Spacer(Modifier.width(8.dp))
                        Text("Save to Memories")
                    }
                    if (isMine) {
                        TextButton(
                            onClick = {
                                onDeleteMessage(actionMsg.id)
                                selectedMessageForActions = null
                            },
                            modifier = Modifier.fillMaxWidth().testTag("msg_action_delete")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete my message", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessageForActions = null }) { Text("Close") }
            }
        )
    }

    // Media Preview + Firebase Storage Setup Notice Dialog
    if (pickedMediaUri != null) {
        AlertDialog(
            onDismissRequest = { pickedMediaUri = null },
            title = { Text("Firebase Storage Required for Media") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = pickedMediaUri,
                        contentDescription = "Selected media preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = pickedMediaSummary.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricBlue
                    )
                    Text(
                        text = "Cloud media uploads require Firebase Storage to be enabled manually in your Firebase Console (Blaze plan may be required). " +
                            "To avoid activating any paid service silently, upload is paused. Publish the included storage.rules file in Firebase Console once Storage is enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { pickedMediaUri = null }) { Text("Understood") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isReadByPartner: Boolean,
    onTapOrLongPress: () -> Unit
) {
    val timeText = remember(message.createdAt) {
        val date = (message.createdAt ?: Timestamp.now()).toDate()
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        val shape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isMine) 20.dp else 6.dp,
            bottomEnd = if (isMine) 6.dp else 20.dp
        )

        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .then(
                    if (isMine) Modifier.background(SentBubbleGradient)
                    else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                )
                .combinedClickable(
                    onClick = onTapOrLongPress,
                    onLongClick = onTapOrLongPress
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.22f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(
                                text = message.replyToSender.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMine) Color.White.copy(alpha = 0.85f) else ElectricBlue
                            )
                            Text(
                                text = message.replyToText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = if (message.type == "emoji") {
                        MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp)
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.savedToMemories) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdded,
                            contentDescription = "Saved to memories",
                            tint = if (isMine) Color.White.copy(alpha = 0.85f) else RosePink,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isMine) {
                        Icon(
                            imageVector = if (isReadByPartner) Icons.Filled.DoneAll else Icons.Filled.Done,
                            contentDescription = if (isReadByPartner) "Read" else "Sent",
                            tint = if (isReadByPartner) ElectricBlue else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
