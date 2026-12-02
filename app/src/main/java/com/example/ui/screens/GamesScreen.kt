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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.GamePromptTemplate
import com.example.data.model.GameSession
import com.example.data.model.PrivateRoom
import com.example.data.model.UiState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryButtonGradient
import com.example.ui.theme.RosePink

private val GAME_TABS = listOf(
    "truth_or_dare" to "Truth or Dare",
    "would_you_rather" to "Would You Rather",
    "quick_quiz" to "Quick Quiz",
    "daily_challenge" to "Daily Challenges"
)

@Composable
fun GamesScreen(
    room: PrivateRoom,
    currentUserId: String,
    sessionsState: UiState<List<GameSession>>,
    onStartRound: (GamePromptTemplate) -> Unit,
    onSubmitResponse: (sessionId: String, response: String) -> Unit
) {
    var selectedGame by remember { mutableStateOf("truth_or_dare") }
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val filteredSessions = remember(sessions, selectedGame) {
        sessions.filter { it.gameType == selectedGame }
    }
    val partnerUid = room.partnerUid(currentUserId)
    val partnerName = room.partnerName(currentUserId)

    fun dealNextPrompt() {
        val pool = when (selectedGame) {
            "truth_or_dare" -> CuratedPrompts.truthOrDare
            "would_you_rather" -> CuratedPrompts.wouldYouRather
            "quick_quiz" -> CuratedPrompts.quickQuiz
            else -> CuratedPrompts.dailyChallenges
        }
        val used = filteredSessions.map { it.prompt }.toSet()
        val next = pool.firstOrNull { it.prompt !in used } ?: pool.random()
        onStartRound(next)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text("Play Together", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Synced couple games stored live in your private room",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GAME_TABS) { (key, label) ->
                FilterChip(
                    selected = selectedGame == key,
                    onClick = { selectedGame = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("game_tab_$key")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PrimaryButtonGradient)
        ) {
            Button(
                onClick = { dealNextPrompt() },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("deal_game_card_button")
            ) {
                Icon(Icons.Filled.Casino, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Deal New Prompt Card", color = Color.White)
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filteredSessions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = ElectricViolet.copy(alpha = 0.75f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No Rounds Started Yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap \"Deal New Prompt Card\" to launch a round for both of you!",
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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filteredSessions, key = { it.id }) { session ->
                    GameSessionCard(
                        session = session,
                        currentUserId = currentUserId,
                        partnerUid = partnerUid,
                        partnerName = partnerName,
                        onSubmitResponse = { resp -> onSubmitResponse(session.id, resp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GameSessionCard(
    session: GameSession,
    currentUserId: String,
    partnerUid: String?,
    partnerName: String,
    onSubmitResponse: (String) -> Unit
) {
    val myResp = session.responses[currentUserId]
    val partnerResp = partnerUid?.let { session.responses[it] }
    var textInput by remember(session.id) { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = session.prompt,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (myResp == null) {
                if (!session.optionA.isNullOrBlank() && !session.optionB.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSubmitResponse(session.optionA) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(session.optionA)
                        }
                        OutlinedButton(
                            onClick = { onSubmitResponse(session.optionB) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(session.optionB)
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it.take(300) },
                            placeholder = { Text("Type your answer or mark done...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (textInput.isNotBlank()) {
                                    onSubmitResponse(textInput.trim())
                                    textInput = ""
                                }
                            },
                            enabled = textInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Send")
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricViolet.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Your pick", style = MaterialTheme.typography.labelSmall, color = ElectricViolet)
                        Text(myResp, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (partnerResp != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RosePink.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("$partnerName's pick", style = MaterialTheme.typography.labelSmall, color = RosePink)
                            Text(partnerResp, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    Text(
                        text = "Waiting for $partnerName to respond...",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlue
                    )
                }
            }
        }
    }
}
