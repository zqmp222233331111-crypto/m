package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AssistantConfig
import com.example.data.LocalApiKeys
import com.example.ui.components.LiaGlassCard
import com.example.ui.components.LiaIconTile
import com.example.ui.components.LiaSectionHeader
import com.example.ui.components.LiaTopBackBar
import com.example.ui.components.characterDrawableForId
import com.example.ui.theme.LocalLiaColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    config: AssistantConfig,
    localKeys: LocalApiKeys,
    savedChatsCount: Int,
    onBack: () -> Unit,
    onOpenConnections: () -> Unit,
    onOpenVoiceLanguage: () -> Unit,
    onOpenChatsMemory: () -> Unit,
    onOpenLookAndFeel: () -> Unit,
    onOpenPhoneControl: () -> Unit,
    onOpenAbout: () -> Unit,
    onUnlockSecretStudio: () -> Unit,
    onOpenSecretStudio: () -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    var tapCount by remember { mutableIntStateOf(0) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }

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
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Banner with Portrait
            Box(modifier = Modifier.fillMaxWidth()) {
                LiaTopBackBar(
                    title = "",
                    onBack = onBack,
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 56.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = liaColors.textPrimary, fontWeight = FontWeight.Bold)) {
                                    append("${config.assistantName.uppercase()} ")
                                }
                                withStyle(SpanStyle(color = liaColors.accentViolet, fontWeight = FontWeight.Bold)) {
                                    append("AI")
                                }
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            color = liaColors.textPrimary
                        )
                        Text(
                            text = "Customize your AI experience",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    listOf(liaColors.accentViolet, liaColors.accentMagenta)
                                ),
                                shape = CircleShape
                            )
                    ) {
                        Image(
                            painter = painterResource(id = characterDrawableForId(config.homeCharacter)),
                            contentDescription = "Assistant portrait",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            // Identity Card — Tap 5 times or Long Press to unlock Secret Settings
            LiaGlassCard(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = {
                            if (localKeys.secretStudioUnlocked) {
                                onOpenSecretStudio()
                            } else {
                                tapCount += 1
                                if (tapCount >= 5) {
                                    tapCount = 0
                                    onUnlockSecretStudio()
                                    onOpenSecretStudio()
                                }
                            }
                        },
                        onLongClick = {
                            onUnlockSecretStudio()
                            onOpenSecretStudio()
                        }
                    )
                    .testTag("settings_identity_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(liaColors.surfaceElevated)
                            .border(1.5.dp, liaColors.accentViolet, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Λ",
                            color = liaColors.accentViolet,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${config.assistantName.uppercase()} AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = liaColors.textPrimary
                        )
                        Text(
                            text = "Your Personal AI Assistant • v1.14",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                        if (tapCount in 2..4 && !localKeys.secretStudioUnlocked) {
                            Text(
                                text = "Tap ${5 - tapCount} more times to open Secret Prompt Studio",
                                style = MaterialTheme.typography.labelSmall,
                                color = liaColors.accentGold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            // Secret Settings Row (Visible when unlocked via 5 taps or long press)
            if (localKeys.secretStudioUnlocked) {
                LiaGlassCard(
                    borderColor = liaColors.accentGold.copy(alpha = 0.7f)
                ) {
                    SettingsRowItem(
                        title = "Secret System Prompt Studio",
                        subtitle = "Edit Part 1 (Core) & Part 2 (Custom Mode)",
                        icon = Icons.Rounded.LockOpen,
                        iconContainerColor = Color(0xFFD97706),
                        badgeText = "Secret",
                        testTag = "settings_secret_studio_row",
                        onClick = onOpenSecretStudio
                    )
                }
            }

            // Quick Guide Cards
            LiaGlassCard {
                SettingsRowItem(
                    title = "Prompting & Voice Tips",
                    subtitle = "Learn how two-part prompts & personalities work",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    iconContainerColor = liaColors.accentPurple,
                    onClick = {
                        infoDialogTitle = "Two-Part System Prompt & Tips"
                        infoDialogBody =
                            "Your AI uses a two-part system prompt:\n\n" +
                                "• Part 1 (Core): Global rules, language, response style, and base behavior.\n" +
                                "• Part 2 (Custom Mode): Your private rules defining what Custom Mode can and cannot do.\n\n" +
                                "Tap the LIA AI v1.14 card 5 times (or long-press it) anytime to open the Secret System Prompt Studio."
                    }
                )
            }

            LiaGlassCard(borderColor = liaColors.dangerRed.copy(alpha = 0.45f)) {
                SettingsRowItem(
                    title = "Setup & Permissions Guide",
                    subtitle = "Built-in Gemini AI, microphone, and optional keys",
                    icon = Icons.Rounded.PlayArrow,
                    iconContainerColor = Color(0xFFDC2626),
                    onClick = {
                        infoDialogTitle = "Setup Guide"
                        infoDialogBody =
                            "1. Built-in Gemini AI works automatically with no API key required.\n" +
                                "2. Grant Microphone permission when tapping the mic or center orb for real-time voice conversations.\n" +
                                "3. Optionally add Groq or ElevenLabs keys inside Connections (stored only on this phone)."
                    }
                )
            }

            // AI SETTINGS
            LiaSectionHeader(title = "AI SETTINGS", subtitle = "Configure your AI assistant")
            LiaGlassCard {
                val hasOptionalKey = localKeys.geminiKey.isNotBlank() ||
                    localKeys.groqKeys.isNotBlank() ||
                    localKeys.elevenLabsKey.isNotBlank()
                SettingsRowItem(
                    title = "Connections",
                    subtitle = "Gemini, Groq & ElevenLabs keys",
                    icon = Icons.Rounded.Key,
                    badgeText = if (hasOptionalKey) "Configured" else "Optional",
                    testTag = "settings_connections_row",
                    onClick = onOpenConnections
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                val activeFilterTitle = com.example.data.VoiceFilterCatalog.findById(config.voiceFilter).title
                SettingsRowItem(
                    title = "Voice & language",
                    subtitle = "${config.voiceName} ($activeFilterTitle) • ${config.language} • ${String.format("%.1fx", config.speechSpeed)}",
                    icon = Icons.Rounded.RecordVoiceOver,
                    testTag = "settings_voice_language_row",
                    onClick = onOpenVoiceLanguage
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Chats & memory",
                    subtitle = "$savedChatsCount saved chats",
                    icon = Icons.Rounded.ChatBubble,
                    testTag = "settings_chats_memory_row",
                    onClick = onOpenChatsMemory
                )
            }

            // APP SETTINGS
            LiaSectionHeader(title = "APP SETTINGS", subtitle = "Appearance and behavior")
            LiaGlassCard {
                SettingsRowItem(
                    title = "Look & feel",
                    subtitle = "${config.themeMode} • ${config.orbStyle} orb",
                    icon = Icons.Rounded.Palette,
                    testTag = "settings_look_feel_row",
                    onClick = onOpenLookAndFeel
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Voice keyboard & dictation",
                    subtitle = "Speak naturally in Bengali, Hindi & English",
                    icon = Icons.Rounded.Keyboard,
                    badgeText = "Active",
                    onClick = {
                        infoDialogTitle = "Voice Dictation"
                        infoDialogBody =
                            "Tap the microphone icon on Home or inside the Voice Call screen to dictate messages hands-free in Auto, Bengali, English, or Hindi."
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Broadcast & Voice Rooms",
                    subtitle = "Configure live voice output & hands-free mode",
                    icon = Icons.Rounded.Podcasts,
                    onClick = onOpenVoiceLanguage
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Phone control",
                    subtitle = "Quick actions and permissions",
                    icon = Icons.Rounded.Shield,
                    testTag = "settings_phone_control_row",
                    onClick = onOpenPhoneControl
                )
            }

            // ABOUT
            LiaSectionHeader(title = "ABOUT", subtitle = "App information and support")
            LiaGlassCard {
                SettingsRowItem(
                    title = "Privacy & about",
                    subtitle = "Your data, privacy & version",
                    icon = Icons.Rounded.Security,
                    testTag = "settings_about_row",
                    onClick = onOpenAbout
                )
            }
        }
    }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            containerColor = liaColors.surfaceCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = liaColors.accentViolet)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(infoDialogTitle.orEmpty(), color = liaColors.textPrimary)
                }
            },
            text = {
                Text(
                    text = infoDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = liaColors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) {
                    Text("Got it", color = liaColors.accentViolet)
                }
            }
        )
    }
}

@Composable
fun SettingsRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconContainerColor: Color = Color(0xFF6D35E8),
    badgeText: String? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiaIconTile(
            icon = icon,
            contentDescription = title,
            containerColor = iconContainerColor
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = liaColors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = liaColors.badgeAmberBg,
                border = BorderStroke(1.dp, liaColors.badgeAmberText.copy(alpha = 0.4f))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = liaColors.badgeAmberText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = liaColors.textSecondary
        )
    }
}
