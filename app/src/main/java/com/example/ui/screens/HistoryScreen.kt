package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatSession
import com.example.data.PersonalityCatalog
import com.example.ui.UiState
import com.example.ui.components.LiaIconTile
import com.example.ui.theme.LocalLiaColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryScreen(
    chatsState: UiState<List<ChatSession>>,
    onOpenChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit
) {
    val liaColors = LocalLiaColors.current
    var searchQuery by remember { mutableStateOf("") }
    val dateFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .padding(bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "History",
                style = MaterialTheme.typography.headlineMedium,
                color = liaColors.textPrimary
            )
            Text(
                text = "Saved conversations & voice sessions",
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats", color = liaColors.textSecondary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = liaColors.textSecondary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = liaColors.surfaceCard,
                    unfocusedContainerColor = liaColors.surfaceCard,
                    focusedBorderColor = liaColors.accentViolet,
                    unfocusedBorderColor = liaColors.cardBorder,
                    focusedTextColor = liaColors.textPrimary,
                    unfocusedTextColor = liaColors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (chatsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = liaColors.accentViolet)
                    }
                }
                is UiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = liaColors.dangerRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, liaColors.dangerRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = chatsState.message,
                            color = liaColors.dangerRed,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = chatsState.data.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = liaColors.accentViolet,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No saved conversations yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = liaColors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Start chatting or tap the center orb to talk.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = liaColors.textSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { session ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = liaColors.surfaceCard,
                                    border = BorderStroke(1.dp, liaColors.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenChat(session.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LiaIconTile(
                                            icon = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = session.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = liaColors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (session.lastMessagePreview.isNotBlank()) {
                                                Text(
                                                    text = session.lastMessagePreview,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = liaColors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            val timeText = session.updatedAt?.toDate()?.let {
                                                dateFormatter.format(it)
                                            }.orEmpty()
                                            Text(
                                                text = "${PersonalityCatalog.findById(session.personality).title} • ${session.messageCount} msgs • $timeText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = liaColors.accentViolet
                                            )
                                        }
                                        IconButton(onClick = { onDeleteChat(session.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete conversation",
                                                tint = liaColors.textSecondary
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
