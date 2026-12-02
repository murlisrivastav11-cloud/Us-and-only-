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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.SharedSpaceItem
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.RosePink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun SharedSpaceScreen(
    sharedItemsState: UiState<List<SharedSpaceItem>>,
    onAddItem: (kind: String, title: String, content: String, eventDateMs: Long) -> Unit,
    onToggleTodo: (SharedSpaceItem) -> Unit,
    onUpdateNote: (itemId: String, title: String, content: String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onPinCountdown: (String, Long) -> Unit
) {
    var selectedKind by remember { mutableStateOf("note") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<SharedSpaceItem?>(null) }

    val allItems = (sharedItemsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allItems, selectedKind) {
        allItems.filter { it.kind == selectedKind }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ElectricBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_shared_item_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add to shared space")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text("Shared Space", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Collaborative notes, to-dos & important dates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("note" to "Notes", "todo" to "To-Do", "date" to "Dates").forEach { (kind, label) ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { selectedKind = kind },
                        label = { Text(label) },
                        modifier = Modifier.testTag("shared_tab_$kind")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = when (selectedKind) {
                                "todo" -> Icons.Filled.CheckCircle
                                "date" -> Icons.Filled.Event
                                else -> Icons.AutoMirrored.Filled.StickyNote2
                            },
                            contentDescription = null,
                            tint = ElectricBlue.copy(alpha = 0.75f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when (selectedKind) {
                                "todo" -> "No Shared Tasks Yet"
                                "date" -> "No Important Dates Yet"
                                else -> "No Shared Notes Yet"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap + to add your first shared ${if (selectedKind == "todo") "task" else selectedKind}.",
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
                    items(filtered, key = { it.id }) { item ->
                        when (item.kind) {
                            "todo" -> {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleTodo(item) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (item.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = "Toggle task",
                                            tint = if (item.completed) OnlineEmerald else ElectricViolet,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (item.content.isNotBlank()) {
                                                Text(
                                                    text = item.content,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteItem(item.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete task",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            "date" -> {
                                val daysAway = if (item.eventDateMs > 0L) {
                                    TimeUnit.MILLISECONDS.toDays(item.eventDateMs - System.currentTimeMillis())
                                } else 0L
                                val dateStr = remember(item.eventDateMs) {
                                    if (item.eventDateMs > 0L) SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(item.eventDateMs))
                                    else "No date"
                                }
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, RosePink.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "$dateStr · ${if (daysAway >= 0) "$daysAway days left" else "${-daysAway} days ago"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = RosePink
                                            )
                                            if (item.content.isNotBlank()) {
                                                Text(
                                                    text = item.content,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { onPinCountdown(item.title, item.eventDateMs) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.PushPin,
                                                    contentDescription = "Pin to dashboard countdown",
                                                    tint = ElectricBlue
                                                )
                                            }
                                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "Delete date",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingNote = item }
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(item.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "Delete note",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (item.content.isNotBlank()) {
                                            Text(
                                                text = item.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Updated by ${item.updatedByName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue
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

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var dateText by remember { mutableStateOf("2027-02-14") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = {
                Text(
                    when (selectedKind) {
                        "todo" -> "New Shared Task"
                        "date" -> "Add Important Date"
                        else -> "New Shared Note"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120); error = null },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("shared_item_title_input")
                    )
                    if (selectedKind == "date") {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it.take(10); error = null },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("shared_item_date_input")
                        )
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it.take(3000) },
                        label = { Text("Details (optional)") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("shared_item_content_input")
                    )
                    if (error != null) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isBlank()) {
                            error = "Title cannot be empty."
                        } else if (selectedKind == "date") {
                            val parsed = try {
                                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateText.trim())
                            } catch (_: Exception) {
                                null
                            }
                            if (parsed == null) {
                                error = "Use YYYY-MM-DD format."
                            } else {
                                onAddItem("date", title.trim(), content.trim(), parsed.time)
                                showCreateDialog = false
                            }
                        } else {
                            onAddItem(selectedKind, title.trim(), content.trim(), 0L)
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("shared_item_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    val noteToEdit = editingNote
    if (noteToEdit != null) {
        var title by remember(noteToEdit) { mutableStateOf(noteToEdit.title) }
        var content by remember(noteToEdit) { mutableStateOf(noteToEdit.content) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Edit Shared Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(120) },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it.take(3000) },
                        label = { Text("Note content") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            onUpdateNote(noteToEdit.id, title.trim(), content.trim())
                            editingNote = null
                        }
                    }
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = null }) { Text("Cancel") }
            }
        )
    }
}
