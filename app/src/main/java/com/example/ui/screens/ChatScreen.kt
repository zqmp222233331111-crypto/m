package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AssistantConfig
import com.example.data.ChatMessage
import com.example.data.PersonalityCatalog
import com.example.ui.AiStreamState
import com.example.ui.ImageGenState
import com.example.ui.theme.LocalLiaColors

@Composable
fun ChatScreen(
    config: AssistantConfig,
    chatMode: String,
    messages: List<ChatMessage>,
    aiStreamState: AiStreamState,
    imageGenState: ImageGenState,
    onModeChanged: (String) -> Unit,
    onNewChat: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onGenerateImage: (String, Bitmap?) -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenPersonality: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    val activePersona = PersonalityCatalog.findById(config.personalityId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .imePadding()
            .padding(bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = when (chatMode) {
                            "image" -> "Create Image"
                            "write" -> "Write Studio"
                            else -> "${config.assistantName} Chat"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = liaColors.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(onClick = onOpenPersonality)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = liaColors.accentViolet,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${activePersona.title} mode • ${config.language}",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(1.dp, liaColors.cardBorder)
                ) {
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("chat_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New conversation",
                            tint = liaColors.textPrimary
                        )
                    }
                }
            }

            // Mode Switcher Chips: Chat | Write | Create Image
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeChip(
                    label = "Chat",
                    icon = Icons.Rounded.ChatBubbleOutline,
                    selected = chatMode == "chat",
                    onClick = { onModeChanged("chat") }
                )
                ModeChip(
                    label = "Write",
                    icon = Icons.Rounded.Description,
                    selected = chatMode == "write",
                    onClick = { onModeChanged("write") }
                )
                ModeChip(
                    label = "Create Image",
                    icon = Icons.Rounded.Image,
                    selected = chatMode == "image",
                    onClick = { onModeChanged("image") }
                )
            }

            if (chatMode == "image") {
                ImageCreationPanel(
                    imageGenState = imageGenState,
                    onGenerateImage = onGenerateImage,
                    modifier = Modifier.weight(1f)
                )
            } else {
                TextChatPanel(
                    config = config,
                    chatMode = chatMode,
                    messages = messages,
                    aiStreamState = aiStreamState,
                    onSendPrompt = onSendPrompt,
                    onSpeakText = onSpeakText,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = liaColors.accentPurple,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            containerColor = liaColors.surfaceCard,
            labelColor = liaColors.textSecondary,
            iconColor = liaColors.textSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = liaColors.cardBorder,
            selectedBorderColor = liaColors.accentViolet
        )
    )
}

@Composable
private fun TextChatPanel(
    config: AssistantConfig,
    chatMode: String,
    messages: List<ChatMessage>,
    aiStreamState: AiStreamState,
    onSendPrompt: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(messages.size, aiStreamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (messages.isEmpty() && aiStreamState is AiStreamState.Idle) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = liaColors.accentViolet,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (chatMode == "write") {
                            "Draft emails, notes, code, or creative stories"
                        } else {
                            "Ask ${config.assistantName} anything"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = liaColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (config.personalityId == "custom" &&
                            config.secretPartTwoCustomPrompt.isBlank() &&
                            config.customPersonalityPrompt.isBlank()
                        ) {
                            "Custom Mode is active. Add your own instructions in Personality -> Custom or Secret Settings."
                        } else {
                            "Using ${PersonalityCatalog.findById(config.personalityId).title} personality."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id.ifBlank { "${it.sender}_${it.text.hashCode()}" } }) { msg ->
                    val isUser = msg.sender == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isUser) 18.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 18.dp
                            ),
                            color = if (isUser) liaColors.accentPurple else liaColors.surfaceCard,
                            border = if (isUser) null else BorderStroke(1.dp, liaColors.cardBorder),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isUser) Color.White else liaColors.textPrimary
                                )
                                if (!isUser) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onSpeakText(msg.text) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = "Speak reply",
                                                tint = liaColors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(msg.text)) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy reply",
                                                tint = liaColors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                when (aiStreamState) {
                    is AiStreamState.Loading -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = liaColors.surfaceCard,
                                border = BorderStroke(1.dp, liaColors.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = liaColors.accentViolet,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "${config.assistantName} is thinking...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = liaColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    is AiStreamState.Streaming -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = liaColors.surfaceCard,
                                border = BorderStroke(1.dp, liaColors.accentViolet),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(
                                    text = aiStreamState.partialText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = liaColors.textPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    is AiStreamState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = liaColors.dangerRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, liaColors.dangerRed)
                            ) {
                                Text(
                                    text = aiStreamState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = liaColors.dangerRed,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    else -> {}
                }
            }
        }

        if (chatMode == "write") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Write a polite follow-up email",
                    "Summarize my meeting notes",
                    "Write clean Kotlin coroutine code",
                    "Draft a creative caption"
                ).forEach { suggestion ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = liaColors.surfaceElevated,
                        border = BorderStroke(1.dp, liaColors.cardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { inputText = suggestion }
                    ) {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (chatMode == "write") "What would you like to write?" else "Message ${config.assistantName}...",
                        color = liaColors.textSecondary
                    )
                },
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = liaColors.surfaceCard,
                    unfocusedContainerColor = liaColors.surfaceCard,
                    focusedBorderColor = liaColors.accentViolet,
                    unfocusedBorderColor = liaColors.cardBorder,
                    focusedTextColor = liaColors.textPrimary,
                    unfocusedTextColor = liaColors.textPrimary
                ),
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = liaColors.accentPurple,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (inputText.isNotBlank() && aiStreamState !is AiStreamState.Loading) {
                            val text = inputText
                            inputText = ""
                            onSendPrompt(text)
                        }
                    }
                    .testTag("chat_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageCreationPanel(
    imageGenState: ImageGenState,
    onGenerateImage: (String, Bitmap?) -> Unit,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    var prompt by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedBitmap = decodeBitmapFromUri(context, uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = liaColors.surfaceCard,
            border = BorderStroke(1.dp, liaColors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "AI Image & Sketch Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = liaColors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Generate artwork from text or pick a photo to transform it into a sketch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = liaColors.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, liaColors.cardBorder),
                        modifier = Modifier.testTag("image_pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = liaColors.accentViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo", color = liaColors.textPrimary)
                    }

                    if (selectedBitmap != null) {
                        OutlinedButton(
                            onClick = { selectedBitmap = null },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, liaColors.dangerRed.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = liaColors.dangerRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear Photo", color = liaColors.dangerRed)
                        }
                    }
                }

                if (selectedBitmap != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected photo for sketch",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = {
                        Text(
                            text = if (selectedBitmap != null) {
                                "Optional style (e.g., charcoal pencil sketch)..."
                            } else {
                                "Describe the image you want to create..."
                            },
                            color = liaColors.textSecondary
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = liaColors.accentViolet,
                        unfocusedBorderColor = liaColors.cardBorder,
                        focusedTextColor = liaColors.textPrimary,
                        unfocusedTextColor = liaColors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_prompt_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onGenerateImage(prompt, selectedBitmap) },
                    enabled = imageGenState !is ImageGenState.Loading && (prompt.isNotBlank() || selectedBitmap != null),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = liaColors.accentPurple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("image_generate_button")
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedBitmap != null) "Convert Photo to Sketch" else "Create Image",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        when (imageGenState) {
            is ImageGenState.Loading -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(1.dp, liaColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = liaColors.accentViolet)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Creating artwork (may take 30-60s)...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = liaColors.textSecondary
                        )
                    }
                }
            }
            is ImageGenState.Success -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(1.dp, liaColors.accentViolet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Image(
                            bitmap = imageGenState.bitmap.asImageBitmap(),
                            contentDescription = imageGenState.prompt,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = imageGenState.prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                }
            }
            is ImageGenState.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = liaColors.dangerRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, liaColors.dangerRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = imageGenState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = liaColors.dangerRed,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            else -> {}
        }
    }
}

private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val maxDim = 1024
        if (raw.width <= maxDim && raw.height <= maxDim) {
            raw
        } else {
            val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        }
    } catch (_: Exception) {
        null
    }
}
