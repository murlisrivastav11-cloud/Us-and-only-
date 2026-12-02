package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CuratedPrompts
import com.example.data.model.DailyQuestionEntry
import com.example.data.model.PrivateRoom
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryButtonGradient
import com.example.ui.theme.RosePink

@Composable
fun DailyQuestionsScreen(
    room: PrivateRoom,
    currentUserId: String,
    todayDateKey: String,
    questionsState: UiState<List<DailyQuestionEntry>>,
    onSubmitAnswer: (dateKey: String, answer: String, existing: DailyQuestionEntry?) -> Unit,
    onBack: () -> Unit
) {
    val entries = (questionsState as? UiState.Success)?.data.orEmpty()
    val todayEntry = entries.firstOrNull { it.dateKey == todayDateKey }
    val todayQuestion = todayEntry?.question ?: CuratedPrompts.questionForDate(todayDateKey)
    val myAnswer = todayEntry?.answers?.get(currentUserId)
    val partnerUid = room.partnerUid(currentUserId)
    val partnerName = room.partnerName(currentUserId)
    val partnerAnswer = partnerUid?.let { todayEntry?.answers?.get(it) }

    var draftAnswer by remember(myAnswer) { mutableStateOf(myAnswer.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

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
                Text("Daily Question", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Answer first to reveal each other's reflections",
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
            // Today's Card
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.2.dp, ElectricViolet.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricViolet,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "TODAY · $todayDateKey",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricViolet
                            )
                        }

                        Text(
                            text = todayQuestion,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (myAnswer.isNullOrBlank()) {
                            OutlinedTextField(
                                value = draftAnswer,
                                onValueChange = { draftAnswer = it.take(1000); validationError = null },
                                label = { Text("Write your honest answer") },
                                minLines = 3,
                                maxLines = 5,
                                isError = validationError != null,
                                supportingText = validationError?.let { { Text(it) } },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_question_input")
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(PrimaryButtonGradient)
                            ) {
                                Button(
                                    onClick = {
                                        if (draftAnswer.isBlank()) {
                                            validationError = "Please write an answer before submitting."
                                        } else {
                                            onSubmitAnswer(todayDateKey, draftAnswer.trim(), todayEntry)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("daily_question_submit_button")
                                ) {
                                    Text("Submit & Seal Answer", color = Color.White)
                                }
                            }
                        } else {
                            // User submitted
                            AnswerRevealCard(
                                author = "Your Answer",
                                answer = myAnswer,
                                accent = ElectricViolet
                            )
                            if (partnerAnswer != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Visibility,
                                        contentDescription = null,
                                        tint = OnlineEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Both answers revealed!",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OnlineEmerald
                                    )
                                }
                                AnswerRevealCard(
                                    author = "$partnerName's Answer",
                                    answer = partnerAnswer,
                                    accent = RosePink
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = ElectricBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Waiting for $partnerName to submit their answer. Once both submit, both answers reveal automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Past Answered History
            val history = entries.filter { it.dateKey != todayDateKey }
            if (history.isNotEmpty()) {
                item {
                    Text(
                        text = "Past Reflections",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(history, key = { it.id }) { entry ->
                    val myPast = entry.answers[currentUserId]
                    val partnerPast = partnerUid?.let { entry.answers[it] }
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(entry.dateKey, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            Text(entry.question, style = MaterialTheme.typography.titleMedium)
                            if (myPast != null) {
                                Text("You: $myPast", style = MaterialTheme.typography.bodySmall)
                            }
                            if (myPast != null && partnerPast != null) {
                                Text(
                                    "$partnerName: $partnerPast",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RosePink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnswerRevealCard(author: String, answer: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = author, style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(Modifier.height(4.dp))
            Text(text = answer, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
