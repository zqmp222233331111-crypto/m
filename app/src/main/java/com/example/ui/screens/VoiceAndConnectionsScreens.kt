package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AssistantConfig
import com.example.data.LanguageCatalog
import com.example.data.LocalApiKeys
import com.example.data.PersonalityCatalog
import com.example.data.VoiceCatalog
import com.example.data.VoiceFilterCatalog
import com.example.data.VoiceFilterProfile
import com.example.data.VoiceProfile
import com.example.ui.components.LiaGlassCard
import com.example.ui.components.LiaIconTile
import com.example.ui.components.LiaSectionHeader
import com.example.ui.components.LiaTopBackBar
import com.example.ui.theme.LocalLiaColors

@Composable
fun VoiceLanguageScreen(
    config: AssistantConfig,
    localKeys: LocalApiKeys,
    onBack: () -> Unit,
    onOpenPersonality: () -> Unit,
    onPreviewVoice: (VoiceProfile, VoiceFilterProfile) -> Unit,
    onUpdateConfig: ((AssistantConfig) -> AssistantConfig) -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    var showNameDialog by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showResponseStylePicker by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showSpeedSlider by remember { mutableStateOf(false) }
    var showVolumeSlider by remember { mutableStateOf(false) }

    val activePersona = PersonalityCatalog.findById(config.personalityId)
    val activeVoice = VoiceCatalog.findByName(config.voiceName)
    val activeFilter = VoiceFilterCatalog.findById(config.voiceFilter)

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
            LiaTopBackBar(
                title = "Voice & language",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            LiaGlassCard {
                SettingsRowItem(
                    title = "Assistant name",
                    subtitle = config.assistantName,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { showNameDialog = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Personality",
                    subtitle = activePersona.title,
                    icon = Icons.Rounded.Mood,
                    onClick = onOpenPersonality
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Language",
                    subtitle = config.language,
                    icon = Icons.Rounded.Language,
                    testTag = "voice_language_row",
                    onClick = { showLanguagePicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Response style",
                    subtitle = config.responseStyle,
                    icon = Icons.Rounded.Tune,
                    onClick = { showResponseStylePicker = true }
                )
            }

            LiaSectionHeader(title = "HOW SHE SOUNDS")
            LiaGlassCard {
                SettingsRowItem(
                    title = "Voice",
                    subtitle = "${activeVoice.name} - ${activeVoice.tone}",
                    icon = Icons.Rounded.RecordVoiceOver,
                    testTag = "voice_picker_row",
                    onClick = { showVoicePicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Cute voice filter",
                    subtitle = "${activeFilter.title} • ${activeFilter.subtitle}",
                    icon = Icons.Rounded.GraphicEq,
                    iconContainerColor = Color(0xFFDB2777),
                    badgeText = activeFilter.badge,
                    testTag = "voice_filter_row",
                    onClick = { showVoicePicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Voice model",
                    subtitle = config.voiceModel,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { showModelPicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "ElevenLabs voice",
                    subtitle = if (localKeys.elevenLabsKey.isNotBlank()) {
                        "Active - using ElevenLabs key"
                    } else {
                        "Off - using Gemini & device voice"
                    },
                    icon = Icons.Rounded.RecordVoiceOver,
                    onClick = { showVoicePicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Speech speed",
                    subtitle = String.format("%.1fx", config.speechSpeed),
                    icon = Icons.Rounded.Speed,
                    onClick = { showSpeedSlider = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Voice volume",
                    subtitle = "${config.voiceVolume}%",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    onClick = { showVolumeSlider = true }
                )
            }

            LiaSectionHeader(title = "LISTENING")
            LiaGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiaIconTile(
                        icon = Icons.Rounded.RecordVoiceOver,
                        contentDescription = "Listen when app opens"
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Listen when the app opens",
                            style = MaterialTheme.typography.titleMedium,
                            color = liaColors.textPrimary
                        )
                        Text(
                            text = "Starts listening as soon as you open ${config.assistantName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                    Switch(
                        checked = config.listenOnOpen,
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(listenOnOpen = enabled) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = liaColors.accentPurple
                        )
                    )
                }
            }
        }
    }

    if (showNameDialog) {
        var nameDraft by remember { mutableStateOf(config.assistantName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Assistant name", color = liaColors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = nameDraft.trim().ifBlank { "Lia" }
                    onUpdateConfig { it.copy(assistantName = clean) }
                    showNameDialog = false
                }) { Text("Save", color = liaColors.accentViolet) }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = liaColors.textSecondary)
                }
            }
        )
    }

    if (showVoicePicker) {
        VoiceAndFilterPickerDialog(
            initialVoiceName = config.voiceName,
            initialFilterId = config.voiceFilter,
            onDismiss = { showVoicePicker = false },
            onPreview = onPreviewVoice,
            onConfirm = { chosenVoice, chosenFilter ->
                onUpdateConfig {
                    it.copy(
                        voiceName = chosenVoice,
                        voiceFilter = chosenFilter
                    )
                }
                showVoicePicker = false
            }
        )
    }

    if (showLanguagePicker) {
        var search by remember { mutableStateOf("") }
        var customLang by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Language", color = liaColors.textPrimary) },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search languages", color = liaColors.textSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customLang,
                        onValueChange = { customLang = it },
                        placeholder = { Text("Add your own language...", color = liaColors.textSecondary) },
                        trailingIcon = {
                            if (customLang.isNotBlank()) {
                                TextButton(onClick = {
                                    onUpdateConfig { it.copy(language = customLang.trim()) }
                                    showLanguagePicker = false
                                }) { Text("Use") }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val filtered = LanguageCatalog.languages.filter {
                        search.isBlank() || it.name.contains(search, true) || it.nativeLabel.contains(search, true)
                    }
                    LazyColumn {
                        items(filtered, key = { it.name }) { lang ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUpdateConfig { it.copy(language = lang.name) }
                                        showLanguagePicker = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lang.name, color = liaColors.textPrimary)
                                    Text(
                                        lang.nativeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = liaColors.textSecondary
                                    )
                                }
                                if (config.language == lang.name) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = liaColors.accentViolet)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text("Cancel", color = liaColors.textSecondary)
                }
            }
        )
    }

    if (showResponseStylePicker) {
        AlertDialog(
            onDismissRequest = { showResponseStylePicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Response style", color = liaColors.textPrimary) },
            text = {
                Column {
                    listOf("Concise", "Balanced", "Detailed").forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateConfig { it.copy(responseStyle = style) }
                                    showResponseStylePicker = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = config.responseStyle == style,
                                onClick = {
                                    onUpdateConfig { it.copy(responseStyle = style) }
                                    showResponseStylePicker = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(style, color = liaColors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showResponseStylePicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }

    if (showModelPicker) {
        AlertDialog(
            onDismissRequest = { showModelPicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Updated Gemini AI Models", color = liaColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Gemini 4 Hydrogen" to "Flagship fast intelligence (Recommended)",
                        "Gemini 3.8 Flash" to "Balanced speed & voice chat",
                        "Gemini 3.5 Flash-Lite" to "Ultra-low latency quick replies",
                        "Gemini 4 Argon" to "Deep reasoning & complex tasks"
                    ).forEach { (model, desc) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateConfig { it.copy(voiceModel = model) }
                                    showModelPicker = false
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = config.voiceModel == model,
                                onClick = {
                                    onUpdateConfig { it.copy(voiceModel = model) }
                                    showModelPicker = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(model, color = liaColors.textPrimary, fontWeight = FontWeight.Medium)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = liaColors.textSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModelPicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }

    if (showSpeedSlider) {
        var speed by remember { mutableFloatStateOf(config.speechSpeed.toFloat()) }
        AlertDialog(
            onDismissRequest = { showSpeedSlider = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Speech speed: ${String.format("%.1fx", speed)}", color = liaColors.textPrimary) },
            text = {
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = liaColors.accentViolet,
                        activeTrackColor = liaColors.accentPurple
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateConfig { it.copy(speechSpeed = speed.toDouble()) }
                    showSpeedSlider = false
                }) { Text("Save", color = liaColors.accentViolet) }
            }
        )
    }

    if (showVolumeSlider) {
        var vol by remember { mutableFloatStateOf(config.voiceVolume.toFloat()) }
        AlertDialog(
            onDismissRequest = { showVolumeSlider = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Voice volume: ${vol.toInt()}%", color = liaColors.textPrimary) },
            text = {
                Slider(
                    value = vol,
                    onValueChange = { vol = it },
                    valueRange = 10f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = liaColors.accentViolet,
                        activeTrackColor = liaColors.accentPurple
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateConfig { it.copy(voiceVolume = vol.toLong()) }
                    showVolumeSlider = false
                }) { Text("Save", color = liaColors.accentViolet) }
            }
        )
    }
}

@Composable
fun ConnectionsScreen(
    localKeys: LocalApiKeys,
    onBack: () -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onSaveGroqKeys: (String) -> Unit,
    onSaveElevenLabsKey: (String) -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    var geminiInput by remember(localKeys.geminiKey) { mutableStateOf(localKeys.geminiKey) }
    var groqInput by remember(localKeys.groqKeys) { mutableStateOf(localKeys.groqKeys) }
    var elevenInput by remember(localKeys.elevenLabsKey) { mutableStateOf(localKeys.elevenLabsKey) }

    val openKeyPage: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 140.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiaTopBackBar(
                title = "Connections",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            Text(
                text = "LIA talks and chats with built-in AI or your own keys. Any keys you add are stored only on this phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = liaColors.textSecondary
            )

            // Gemini Key Card
            val hasGeminiKey = localKeys.geminiKey.isNotBlank()
            ConnectionKeyCard(
                title = "Voice - Gemini key",
                description = "Powers live voice conversations. (Optional — built-in Gemini AI also works automatically)",
                statusReady = hasGeminiKey,
                statusText = if (hasGeminiKey) "Ready" else "Add a key",
                placeholder = "AIza...",
                value = geminiInput,
                onValueChange = { geminiInput = it },
                buttonText = "Save Gemini key",
                linkText = "Get a free key at Google AI Studio",
                onLinkClick = { openKeyPage("https://aistudio.google.com/apikey") },
                maskByDefault = hasGeminiKey,
                testTag = "gemini_key_card",
                onSave = { onSaveGeminiKey(geminiInput) }
            )

            // Groq Keys Card
            val hasGroqKeys = localKeys.groqKeys.isNotBlank()
            ConnectionKeyCard(
                title = "Chat - Groq keys",
                description = "Fast typed replies. Add several keys, separated by commas - they take turns if one is rate limited.",
                statusReady = hasGroqKeys,
                statusText = if (hasGroqKeys) "Ready" else "Add a key",
                placeholder = "gsk_..., gsk_...",
                value = groqInput,
                onValueChange = { groqInput = it },
                buttonText = "Save Groq keys",
                linkText = "Get a free key at Groq",
                onLinkClick = { openKeyPage("https://console.groq.com/keys") },
                maskByDefault = hasGroqKeys,
                testTag = "groq_key_card",
                onSave = { onSaveGroqKeys(groqInput) }
            )

            // ElevenLabs Key Card
            val hasElevenKey = localKeys.elevenLabsKey.isNotBlank()
            ConnectionKeyCard(
                title = "Voice - ElevenLabs key (optional)",
                description = "Lets LIA speak with an ElevenLabs voice instead of device/Gemini voice.",
                statusReady = hasElevenKey,
                statusText = if (hasElevenKey) "Ready" else "Add a key",
                placeholder = "Paste your ElevenLabs API key",
                value = elevenInput,
                onValueChange = { elevenInput = it },
                buttonText = "Save ElevenLabs key",
                linkText = "Get a key at ElevenLabs",
                onLinkClick = { openKeyPage("https://elevenlabs.io/app/settings/api-keys") },
                maskByDefault = hasElevenKey,
                testTag = "elevenlabs_key_card",
                onSave = { onSaveElevenLabsKey(elevenInput) }
            )
        }
    }
}

@Composable
private fun ConnectionKeyCard(
    title: String,
    description: String,
    statusReady: Boolean,
    statusText: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    buttonText: String,
    linkText: String,
    onLinkClick: () -> Unit,
    maskByDefault: Boolean,
    testTag: String,
    onSave: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    var revealKey by remember(maskByDefault) { mutableStateOf(!maskByDefault) }

    LiaGlassCard {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .testTag(testTag),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = liaColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (statusReady) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = statusText,
                        tint = if (statusReady) liaColors.readyTeal else liaColors.badgeAmberText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (statusReady) liaColors.readyTeal else liaColors.badgeAmberText
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary
            )

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(placeholder, color = liaColors.textSecondary) },
                singleLine = true,
                visualTransformation = if (revealKey || value.isBlank()) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    if (value.isNotBlank()) {
                        IconButton(onClick = { revealKey = !revealKey }) {
                            Icon(
                                imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealKey) "Hide key" else "Show key",
                                tint = liaColors.textSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = liaColors.accentViolet,
                    unfocusedBorderColor = liaColors.cardBorder,
                    focusedTextColor = liaColors.textPrimary,
                    unfocusedTextColor = liaColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onSave,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = liaColors.accentPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(text = buttonText, style = MaterialTheme.typography.labelLarge)
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onLinkClick)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("${testTag}_link"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = linkText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = liaColors.accentViolet,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = linkText,
                    tint = liaColors.accentViolet,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun VoiceAndFilterPickerDialog(
    initialVoiceName: String,
    initialFilterId: String,
    onDismiss: () -> Unit,
    onPreview: (VoiceProfile, VoiceFilterProfile) -> Unit,
    onConfirm: (voiceName: String, filterId: String) -> Unit
) {
    val liaColors = LocalLiaColors.current
    var selectedVoice by remember { mutableStateOf(initialVoiceName) }
    var selectedFilterId by remember { mutableStateOf(initialFilterId) }
    val activeFilter = VoiceFilterCatalog.findById(selectedFilterId)
    val activeVoiceProfile = VoiceCatalog.findByName(selectedVoice)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = liaColors.surfaceCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = liaColors.accentMagenta,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voice & Cute Filters",
                    style = MaterialTheme.typography.titleLarge,
                    color = liaColors.textPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tap any voice or cute filter to hear a live preview right away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = liaColors.textSecondary
                )

                Text(
                    text = "VOICES (TAP TO HEAR)",
                    style = MaterialTheme.typography.labelSmall,
                    color = liaColors.accentViolet,
                    fontWeight = FontWeight.Bold
                )

                LazyColumn(
                    modifier = Modifier.heightIn(max = 205.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(VoiceCatalog.voices, key = { it.name }) { profile ->
                        val isSelected = selectedVoice == profile.name
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) liaColors.surfaceElevated else Color.Transparent,
                            border = if (isSelected) {
                                BorderStroke(1.dp, liaColors.accentViolet.copy(alpha = 0.7f))
                            } else {
                                BorderStroke(1.dp, liaColors.cardBorder.copy(alpha = 0.35f))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedVoice = profile.name
                                    onPreview(profile, activeFilter)
                                }
                                .testTag("voice_option_${profile.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) liaColors.accentPurple else liaColors.accentPurple.copy(alpha = 0.28f),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedVoice = profile.name
                                            onPreview(profile, activeFilter)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Preview ${profile.name}",
                                            tint = if (isSelected) Color.White else liaColors.accentViolet
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = liaColors.textPrimary
                                    )
                                    Text(
                                        text = profile.tone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = liaColors.textSecondary
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = liaColors.accentViolet
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUTE VOICE FILTERS",
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.accentMagenta,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = activeFilter.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = liaColors.accentGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceFilterCatalog.filters.forEach { filter ->
                        val isFilterSelected = selectedFilterId == filter.id
                        val borderBrush = if (isFilterSelected) {
                            Brush.linearGradient(listOf(liaColors.accentMagenta, liaColors.accentViolet, liaColors.orbCyan))
                        } else {
                            Brush.linearGradient(listOf(liaColors.cardBorder, liaColors.cardBorder))
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isFilterSelected) liaColors.accentPurple.copy(alpha = 0.24f) else liaColors.surfaceElevated,
                            border = BorderStroke(if (isFilterSelected) 1.5.dp else 1.dp, borderBrush),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedFilterId = filter.id
                                    onPreview(activeVoiceProfile, filter)
                                }
                                .testTag("voice_filter_chip_${filter.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (filter.id == "natural") Icons.Rounded.GraphicEq else Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = if (isFilterSelected) liaColors.accentGold else liaColors.accentMagenta,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = filter.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isFilterSelected) Color.White else liaColors.textPrimary
                                    )
                                }
                                Text(
                                    text = filter.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFilterSelected) liaColors.accentGold else liaColors.textSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = activeFilter.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = liaColors.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedVoice, selectedFilterId) },
                modifier = Modifier.testTag("confirm_voice_filter_button")
            ) {
                Text("Use $selectedVoice • ${activeFilter.title}", color = liaColors.accentViolet)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = liaColors.textSecondary)
            }
        }
    )
}

