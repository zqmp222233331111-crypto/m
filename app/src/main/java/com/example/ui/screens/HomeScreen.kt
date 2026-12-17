package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.AssistantConfig
import com.example.ui.components.AudioWaveformLine
import com.example.ui.components.characterDrawableForId
import com.example.ui.theme.LocalLiaColors
import com.example.ui.theme.PacificoFontFamily

@Composable
fun HomeScreen(
    config: AssistantConfig,
    isListening: Boolean,
    isLiveCallActive: Boolean,
    audioLevel: Float,
    partialTranscript: String,
    onOpenMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartLiveCall: () -> Unit,
    onAskAnythingSubmit: (String) -> Unit,
    onOpenChatMode: () -> Unit,
    onOpenCreateImageMode: () -> Unit,
    onOpenWriteMode: () -> Unit,
    onOpenPersonality: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    var promptInput by remember { mutableStateOf("") }
    var micPermissionMessage by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionMessage = null
            onStartLiveCall()
        } else {
            micPermissionMessage = "Microphone permission is needed for live calls with ${config.assistantName}."
        }
    }

    val triggerLiveCall = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            micPermissionMessage = null
            onStartLiveCall()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(1.dp, liaColors.cardBorder)
                ) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.testTag("home_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open menu",
                            tint = liaColors.textPrimary
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = liaColors.textPrimary, fontWeight = FontWeight.Bold)) {
                                append(config.assistantName.uppercase())
                                append(" ")
                            }
                            withStyle(SpanStyle(color = liaColors.accentViolet, fontWeight = FontWeight.Bold)) {
                                append("AI")
                            }
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        letterSpacing = 2.5.sp
                    )
                    Text(
                        text = "YOUR AI ASSISTANT",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.textSecondary,
                        letterSpacing = 2.sp,
                        fontSize = 10.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(1.dp, liaColors.cardBorder)
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Open settings",
                            tint = liaColors.textPrimary
                        )
                    }
                }
            }

            // Hero Character + Overlapping Mic Trigger
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(335.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .align(Alignment.TopCenter)
                ) {
                    Image(
                        painter = painterResource(id = characterDrawableForId(config.homeCharacter)),
                        contentDescription = "${config.assistantName} avatar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    // Gradient fade at bottom into background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        liaColors.background.copy(alpha = 0.72f),
                                        liaColors.background
                                    )
                                )
                            )
                    )

                    // Glowing purple curved waves at bottom of portrait
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val wavePath = Path().apply {
                            moveTo(0f, h * 0.78f)
                            cubicTo(w * 0.25f, h * 0.92f, w * 0.4f, h * 0.70f, w * 0.5f, h * 0.74f)
                            cubicTo(w * 0.6f, h * 0.70f, w * 0.75f, h * 0.92f, w, h * 0.78f)
                        }
                        drawPath(
                            path = wavePath,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    liaColors.accentPurple.copy(alpha = 0.2f),
                                    liaColors.accentViolet.copy(alpha = 0.85f),
                                    liaColors.accentPurple.copy(alpha = 0.2f)
                                )
                            ),
                            style = Stroke(width = 3.5f)
                        )
                    }

                    // Handwritten floating captions
                    Text(
                        text = "Hi,\nI'm\n${config.assistantName.uppercase()}\n♡",
                        fontFamily = PacificoFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 20.dp, top = 44.dp)
                            .rotate(-6f)
                    )

                    Text(
                        text = "Always\nHere\nFor You\n♡",
                        fontFamily = PacificoFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.End,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 20.dp, top = 26.dp)
                            .rotate(6f)
                    )
                }

                // Glowing Circular Live Call Button
                Box(
                    modifier = Modifier
                        .size(98.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    if (isLiveCallActive || isListening) liaColors.accentMagenta.copy(alpha = 0.35f)
                                    else liaColors.accentPurple.copy(alpha = 0.25f),
                                    Color(0xFF150E2E)
                                )
                            )
                        )
                        .border(
                            width = 3.dp,
                            brush = Brush.sweepGradient(
                                listOf(
                                    liaColors.accentViolet,
                                    liaColors.accentMagenta,
                                    Color.White.copy(alpha = 0.85f),
                                    liaColors.orbCyan,
                                    liaColors.accentViolet
                                )
                            ),
                            shape = CircleShape
                        )
                        .clickable(onClick = triggerLiveCall)
                        .testTag("home_live_call_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLiveCallActive) Icons.Rounded.GraphicEq else Icons.Rounded.PhoneInTalk,
                        contentDescription = "Start Live Call",
                        tint = if (isLiveCallActive || isListening) liaColors.accentGold else Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when {
                    isLiveCallActive && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    isLiveCallActive -> "Live Call Active • Tap to Open"
                    else -> "Start Live Call"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (isLiveCallActive) liaColors.accentGold else liaColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Text(
                text = "Tap once for continuous voice conversation & phone control",
                style = MaterialTheme.typography.labelSmall,
                color = liaColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
            )

            if (micPermissionMessage != null) {
                Text(
                    text = micPermissionMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = liaColors.dangerRed,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            AudioWaveformLine(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(22.dp),
                isActive = isLiveCallActive || isListening,
                audioLevel = audioLevel,
                reduceMotion = config.reduceMotion
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Input Bar: "Ask me anything..."
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = liaColors.surfaceCard,
                border = BorderStroke(1.dp, liaColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = liaColors.surfaceElevated
                    ) {
                        IconButton(
                            onClick = onOpenPersonality,
                            modifier = Modifier.testTag("home_personality_quick_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Switch personality",
                                tint = liaColors.accentViolet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptInput.isEmpty()) {
                            Text(
                                text = "Ask me anything...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = liaColors.textSecondary
                            )
                        }
                        BasicTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            textStyle = TextStyle(
                                color = liaColors.textPrimary,
                                fontSize = 15.sp,
                                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
                            ),
                            cursorBrush = SolidColor(liaColors.accentViolet),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_ask_input")
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = liaColors.accentPurple,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (promptInput.isNotBlank()) {
                                    val text = promptInput
                                    promptInput = ""
                                    onAskAnythingSubmit(text)
                                } else {
                                    onOpenChatMode()
                                }
                            }
                            .testTag("home_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send prompt",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Quick Action Cards Row: Chat | Create Image | Write
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    title = "Chat",
                    subtitle = "Get instant answers",
                    icon = Icons.Outlined.ChatBubbleOutline,
                    iconTint = liaColors.orbCyan,
                    testTag = "home_card_chat",
                    onClick = onOpenChatMode,
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    title = "Create Image",
                    subtitle = "Photos into sketches",
                    icon = Icons.Outlined.Image,
                    iconTint = Color(0xFFA78BFA),
                    testTag = "home_card_image",
                    onClick = onOpenCreateImageMode,
                    modifier = Modifier.weight(1f)
                )
                QuickActionCard(
                    title = "Write",
                    subtitle = "Notes, code, content",
                    icon = Icons.Outlined.Description,
                    iconTint = liaColors.accentMagenta,
                    testTag = "home_card_write",
                    onClick = onOpenWriteMode,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    Surface(
        modifier = modifier
            .height(118.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = liaColors.surfaceCard,
        border = BorderStroke(1.dp, liaColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(PaddingValues(horizontal = 8.dp, vertical = 12.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(liaColors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = liaColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
