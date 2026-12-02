package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PersonalLetter
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RosePink
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun LettersScreen(
    currentUserId: String,
    lettersState: UiState<List<PersonalLetter>>,
    onSaveLetter: (draftId: String?, title: String, content: String, sendNow: Boolean) -> Unit,
    onOpenLetter: (PersonalLetter) -> Unit,
    onDeleteLetter: (String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("received") }
    var editingLetter by remember { mutableStateOf<PersonalLetter?>(null) }
    var showComposer by remember { mutableStateOf(false) }
    var readingLetter by remember { mutableStateOf<PersonalLetter?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingLetter = null
                    showComposer = true
                },
                containerColor = ElectricViolet,
                contentColor = Color.White,
                modifier = Modifier.testTag("write_letter_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Write a letter")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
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
                    Text("Letters", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Heartfelt letters & private drafts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Segmented Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("received" to "Received", "sent" to "Sent", "drafts" to "Drafts").forEach { (key, label) ->
                    FilterChip(
                        selected = selectedTab == key,
                        onClick = { selectedTab = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("letters_tab_$key")
                    )
                }
            }

            when (lettersState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricViolet)
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(lettersState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(lettersState.data, selectedTab, currentUserId) {
                        when (selectedTab) {
                            "received" -> lettersState.data.filter { it.status == "sent" && it.senderId != currentUserId }
                            "sent" -> lettersState.data.filter { it.status == "sent" && it.senderId == currentUserId }
                            else -> lettersState.data.filter { it.status == "draft" && it.senderId == currentUserId }
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mail,
                                    contentDescription = null,
                                    tint = ElectricBlue.copy(alpha = 0.7f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = when (selectedTab) {
                                        "received" -> "No Received Letters Yet"
                                        "sent" -> "No Sent Letters Yet"
                                        else -> "No Saved Drafts"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Tap + to write a personal letter. Drafts stay completely private until you send them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 680.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { letter ->
                                val isUnread = letter.status == "sent" && letter.senderId != currentUserId && !letter.opened
                                val dateStr = remember(letter.updatedAt, letter.createdAt) {
                                    val date = (letter.updatedAt ?: letter.createdAt ?: Timestamp.now()).toDate()
                                    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
                                }
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isUnread) RosePink else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (letter.status == "draft") {
                                                editingLetter = letter
                                                showComposer = true
                                            } else {
                                                onOpenLetter(letter)
                                                readingLetter = letter
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = when {
                                                        letter.status == "draft" -> Icons.Filled.Edit
                                                        isUnread -> Icons.Filled.MarkEmailUnread
                                                        else -> Icons.Filled.Drafts
                                                    },
                                                    contentDescription = null,
                                                    tint = if (isUnread) RosePink else ElectricBlue,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = if (letter.status == "draft") "Private Draft" else "From ${letter.senderName}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isUnread) RosePink else ElectricBlue
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = dateStr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (letter.senderId == currentUserId) {
                                                    IconButton(
                                                        onClick = { onDeleteLetter(letter.id) },
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Delete,
                                                            contentDescription = "Delete letter",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = letter.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = letter.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (letter.status == "sent" && letter.senderId == currentUserId) {
                                            Spacer(Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (letter.opened) OnlineEmerald.copy(alpha = 0.16f) else ElectricViolet.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = if (letter.opened) "Opened by partner" else "Delivered · Sealed",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (letter.opened) OnlineEmerald else ElectricViolet,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
        }
    }

    if (showComposer) {
        val draft = editingLetter
        var title by remember(draft) { mutableStateOf(draft?.title.orEmpty()) }
        var content by remember(draft) { mutableStateOf(draft?.content.orEmpty()) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text(if (draft == null) "Write a Letter" else "Edit Draft") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120); error = null },
                        label = { Text("Subject") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("letter_title_input")
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it.take(5000); error = null },
                        label = { Text("Your letter") },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("letter_content_input")
                    )
                    if (error != null) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            if (title.isBlank() || content.isBlank()) {
                                error = "Enter both subject and content."
                            } else {
                                onSaveLetter(draft?.id, title.trim(), content.trim(), false)
                                showComposer = false
                            }
                        },
                        modifier = Modifier.testTag("letter_save_draft_button")
                    ) {
                        Text("Save Draft")
                    }
                    TextButton(
                        onClick = {
                            if (title.isBlank() || content.isBlank()) {
                                error = "Enter both subject and content."
                            } else {
                                onSaveLetter(draft?.id, title.trim(), content.trim(), true)
                                showComposer = false
                            }
                        },
                        modifier = Modifier.testTag("letter_send_button")
                    ) {
                        Text("Send", color = RosePink)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text("Cancel") }
            }
        )
    }

    val openLetter = readingLetter
    if (openLetter != null) {
        AlertDialog(
            onDismissRequest = { readingLetter = null },
            title = {
                Column {
                    Text(openLetter.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "From ${openLetter.senderName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RosePink
                    )
                }
            },
            text = {
                Text(
                    text = openLetter.content,
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                TextButton(onClick = { readingLetter = null }) { Text("Close") }
            }
        )
    }
}
