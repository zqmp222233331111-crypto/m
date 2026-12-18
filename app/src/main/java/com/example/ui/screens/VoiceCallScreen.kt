package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AssistantConfig
import com.example.data.PersonalityCatalog
import com.example.data.VoiceFilterCatalog
import com.example.data.VoiceFilterProfile
import com.example.data.VoiceProfile
import com.example.ui.AiStreamState
import com.example.ui.components.AudioWaveformLine
import com.example.ui.components.CustomModeEditorDialog
import com.example.ui.components.GlowingOrbCanvas
import com.example.ui.theme.LocalLiaColors

@Composable
fun VoiceCallScreen(
    config: AssistantConfig,
    isListening: Boolean,
    isSpeechDetected: Boolean,
    isSpeaking: Boolean,
    isLiveCallActive: Boolean,
    isMuted: Boolean,
    isEarpieceMode: Boolean,
    isAccessibilityEnabled: Boolean,
    hasGeminiKey: Boolean,
    previewingVoiceName: String?,
    audioLevel: Float,
    partialTranscript: String,
    lastVoiceReply: String,
    aiStreamState: AiStreamState,
    voiceError: String?,
    onStartLiveCall: () -> Unit,
    onSetMuted: (Boolean) -> Unit,
    onInterruptAndListen: () -> Unit,
    onToggleEarpiece: () -> Unit,
    onOpenPermissionsWizard: () -> Unit,
    onOpenConnections: () -> Unit,
    onSelectPersonality: (String) -> Unit,
    onSaveCustomMode: (userName: String, relationship: String, description: String) -> Unit,
    onPreviewVoice: (VoiceProfile, VoiceFilterProfile) -> Unit,
    onSelectVoiceAndFilter: (voiceName: String, filterId: String) -> Unit,
    onEndCall: () -> Unit,
    onMinimize: () -> Unit
) {
    BackHandler { onMinimize() }

    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    var showPersonalityPicker by remember { mutableStateOf(false) }
    var showCustomEditor by remember { mutableStateOf(false) }
    var showVoiceFilterPicker by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val activeFilter = VoiceFilterCatalog.findById(config.voiceFilter)

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            onStartLiveCall()
        } else {
            permissionDenied = true
        }
    }

    LaunchedEffect(Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            permissionDenied = false
            if (!isLiveCallActive) {
                onStartLiveCall()
            }
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF06040E),
                        Color(0xFF100A24),
                        Color(0xFF070512)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Assistant & Personality Pill + Cute Voice Filter Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = liaColors.surfaceCard.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, liaColors.cardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { showPersonalityPicker = true }
                        .testTag("voice_call_personality_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = config.assistantName,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• ${PersonalityCatalog.findById(config.personalityId).title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.accentViolet
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change personality",
                            tint = liaColors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = liaColors.accentPurple.copy(alpha = 0.22f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(liaColors.accentMagenta, liaColors.accentViolet))
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            onSetMuted(true)
                            showVoiceFilterPicker = true
                        }
                        .testTag("voice_call_filter_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = liaColors.accentGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${config.voiceName} • ${activeFilter.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change voice & cute filter",
                            tint = liaColors.accentViolet,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isAccessibilityEnabled) {
                        liaColors.readyTeal.copy(alpha = 0.16f)
                    } else {
                        liaColors.badgeAmberBg
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isAccessibilityEnabled) liaColors.readyTeal.copy(alpha = 0.5f)
                        else liaColors.accentGold.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenPermissionsWizard)
                        .testTag("voice_call_control_status_pill")
                ) {
                    Text(
                        text = if (isAccessibilityEnabled) {
                            "Phone Control Active • Speak any command"
                        } else {
                            "Enable Full Phone Control"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAccessibilityEnabled) liaColors.readyTeal else liaColors.badgeAmberText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // Center 3D Animated Orb
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(CircleShape)
                        .clickable {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPerm) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (isSpeaking) {
                                onInterruptAndListen()
                            } else if (!isLiveCallActive) {
                                onStartLiveCall()
                            } else {
                                onSetMuted(!isMuted)
                            }
                        }
                        .testTag("voice_call_orb"),
                    contentAlignment = Alignment.Center
                ) {
                    GlowingOrbCanvas(
                        modifier = Modifier.fillMaxSize(),
                        orbStyle = config.orbStyle,
                        audioLevel = if (isSpeaking) 0.55f else audioLevel,
                        isActive = isListening || isSpeaking || aiStreamState is AiStreamState.Loading || (isLiveCallActive && !isMuted),
                        reduceMotion = config.reduceMotion
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                val statusLabel = when {
                    permissionDenied -> "Microphone permission required"
                    isMuted -> "Call muted"
                    aiStreamState is AiStreamState.Error -> "Connection needed"
                    aiStreamState is AiStreamState.Loading -> "${config.assistantName} is thinking..."
                    aiStreamState is AiStreamState.Streaming -> "${config.assistantName} is replying..."
                    isSpeaking -> if (activeFilter.id == "natural") {
                        "${config.assistantName} is speaking..."
                    } else {
                        "${config.assistantName} is speaking (${activeFilter.title})..."
                    }
                    isSpeechDetected -> "Hearing your voice..."
                    isListening -> "Listening silently..."
                    isLiveCallActive -> "Live call active..."
                    else -> "Tap the orb to start live call"
                }

                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = when {
                        permissionDenied -> "Grant microphone access to talk hands-free."
                        aiStreamState is AiStreamState.Error -> "Check your key in Connections or speak again"
                        isMuted -> "Tap Mute or the orb to continue talking"
                        isSpeaking -> "Tap the orb anytime to interrupt"
                        isEarpieceMode -> "Live call • Private earpiece • No mic beeps"
                        else -> "Live call • Speak naturally anytime, zero mic beeps"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEarpieceMode) liaColors.accentGold else liaColors.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                AudioWaveformLine(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(24.dp),
                    isActive = isListening || isSpeaking || isSpeechDetected,
                    audioLevel = if (isSpeaking) 0.6f else audioLevel,
                    reduceMotion = config.reduceMotion
                )

                val displayMessage = when {
                    aiStreamState is AiStreamState.Error -> aiStreamState.message
                    voiceError != null -> voiceError
                    !hasGeminiKey -> "Add your free Gemini API key in Settings → Connections for live voice & real Gemini voices."
                    aiStreamState is AiStreamState.Streaming -> aiStreamState.partialText
                    isListening && partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    lastVoiceReply.isNotBlank() -> lastVoiceReply
                    else -> ""
                }
                if (displayMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = liaColors.surfaceCard.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, liaColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = displayMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    aiStreamState is AiStreamState.Error -> liaColors.dangerRed
                                    !hasGeminiKey -> liaColors.accentGold
                                    else -> liaColors.textPrimary
                                },
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            if (aiStreamState is AiStreamState.Error || !hasGeminiKey) {
                                TextButton(onClick = onOpenConnections) {
                                    Text("Open Connections", color = liaColors.accentViolet)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Call Controls: Mute | Earpiece/Speaker | End | Minimize
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = if (isMuted) liaColors.accentPurple else liaColors.surfaceElevated,
                        border = BorderStroke(1.dp, liaColors.cardBorder),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    onSetMuted(!isMuted)
                                }
                            }
                            .testTag("voice_call_mute_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isMuted) "Muted" else "Mute",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.textSecondary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEarpieceMode) liaColors.accentPurple else liaColors.surfaceElevated,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isEarpieceMode) liaColors.accentGold else liaColors.cardBorder
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleEarpiece)
                            .testTag("voice_call_earpiece_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isEarpieceMode) {
                                    Icons.Rounded.PhoneInTalk
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isEarpieceMode) {
                                    "Switch to loudspeaker"
                                } else {
                                    "Switch to private earpiece"
                                },
                                tint = if (isEarpieceMode) liaColors.accentGold else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isEarpieceMode) "Private" else "Speaker",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEarpieceMode) liaColors.accentGold else liaColors.textSecondary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = liaColors.dangerRed,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable { onEndCall() }
                            .testTag("voice_call_end_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "End call",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "End",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.textSecondary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = liaColors.surfaceElevated,
                        border = BorderStroke(1.dp, liaColors.cardBorder),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onMinimize)
                            .testTag("voice_call_minimize_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CloseFullscreen,
                                contentDescription = "Minimize",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Minimize",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.textSecondary
                    )
                }
            }
        }
    }

    if (showPersonalityPicker) {
        AlertDialog(
            onDismissRequest = { showPersonalityPicker = false },
            containerColor = liaColors.surfaceCard,
            title = {
                Text("Switch Personality", color = liaColors.textPrimary)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PersonalityCatalog.presets.forEach { preset ->
                        val isCustom = preset.id == "custom"
                        val openPreset: () -> Unit = {
                            onSelectPersonality(preset.id)
                            showPersonalityPicker = false
                            if (isCustom) {
                                if (isLiveCallActive) onSetMuted(true)
                                showCustomEditor = true
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = openPreset)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("switch_personality_${preset.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = config.personalityId == preset.id,
                                onClick = openPreset
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isCustom) liaColors.accentViolet else liaColors.textPrimary,
                                    fontWeight = if (isCustom) FontWeight.SemiBold else FontWeight.Normal
                                )
                                if (isCustom) {
                                    val customSummary = buildList {
                                        if (config.customUserName.isNotBlank()) add(config.customUserName)
                                        if (config.customRelationship.isNotBlank()) add(config.customRelationship)
                                    }.joinToString(" • ").ifBlank {
                                        "Set Name, Relationship & Full Details"
                                    }
                                    Text(
                                        text = customSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = liaColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isCustom) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit Custom Mode",
                                    tint = liaColors.accentViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPersonalityPicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }

    if (showCustomEditor) {
        CustomModeEditorDialog(
            assistantName = config.assistantName,
            initialUserName = config.customUserName,
            initialRelationship = config.customRelationship,
            initialDescription = config.customPersonalityPrompt,
            onDismiss = {
                showCustomEditor = false
                if (isLiveCallActive) onSetMuted(false)
            },
            onSave = { name, rel, desc ->
                onSaveCustomMode(name, rel, desc)
            }
        )
    }

    if (showVoiceFilterPicker) {
        VoiceAndFilterPickerDialog(
            initialVoiceName = config.voiceName,
            initialFilterId = config.voiceFilter,
            previewingVoiceName = previewingVoiceName,
            hasGeminiKey = hasGeminiKey,
            onDismiss = {
                showVoiceFilterPicker = false
                if (isLiveCallActive) onSetMuted(false)
            },
            onPreview = onPreviewVoice,
            onConfirm = { chosenVoice, chosenFilter ->
                onSelectVoiceAndFilter(chosenVoice, chosenFilter)
                showVoiceFilterPicker = false
                if (isLiveCallActive) onSetMuted(false)
            }
        )
    }
}
