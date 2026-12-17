package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.data.AssistantConfig
import com.example.data.PersonalityCatalog
import com.example.ui.components.GlowingOrbCanvas
import com.example.ui.components.LiaGlassCard
import com.example.ui.components.LiaIconTile
import com.example.ui.components.LiaTopBackBar
import com.example.ui.components.characterDrawableForId
import com.example.ui.theme.LocalLiaColors

@Composable
fun PersonalityScreen(
    config: AssistantConfig,
    secretStudioUnlocked: Boolean,
    onBack: () -> Unit,
    onSelectPersonality: (String) -> Unit,
    onSaveCustomPersonality: (String) -> Unit,
    onOpenSecretStudio: () -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    var showCustomEditor by remember { mutableStateOf(false) }
    var customDraft by remember(config.customPersonalityPrompt) {
        mutableStateOf(config.customPersonalityPrompt)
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
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiaTopBackBar(
                title = "Personality",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            Text(
                text = "Choose how ${config.assistantName} talks with you.",
                style = MaterialTheme.typography.titleMedium,
                color = liaColors.textPrimary
            )
            Text(
                text = "Changes take effect immediately across voice and chat.",
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            PersonalityCatalog.presets.forEach { preset ->
                val isSelected = config.personalityId == preset.id
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = liaColors.surfaceCard,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) liaColors.accentViolet else liaColors.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onSelectPersonality(preset.id)
                            if (preset.id == "custom") {
                                showCustomEditor = true
                            }
                        }
                        .testTag("personality_card_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiaIconTile(
                            icon = personalityIconFor(preset.id),
                            contentDescription = preset.title
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = liaColors.textPrimary
                            )
                            val desc = if (preset.id == "custom" && config.customPersonalityPrompt.isNotBlank()) {
                                config.customPersonalityPrompt
                            } else {
                                preset.description
                            }
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = liaColors.textSecondary,
                                maxLines = 2
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(liaColors.accentViolet),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Create your custom personality",
                style = MaterialTheme.typography.titleSmall,
                color = liaColors.accentViolet,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onSelectPersonality("custom")
                        showCustomEditor = true
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("create_custom_personality_link")
            )

            if (secretStudioUnlocked) {
                Text(
                    text = "Open Secret Two-Part System Prompt Studio",
                    style = MaterialTheme.typography.labelLarge,
                    color = liaColors.accentGold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenSecretStudio)
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                )
            }
        }
    }

    if (showCustomEditor) {
        AlertDialog(
            onDismissRequest = { showCustomEditor = false },
            containerColor = liaColors.surfaceCard,
            title = {
                Text("Custom Personality", color = liaColors.textPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Write your own custom instructions for how ${config.assistantName} should talk. " +
                            "Part 2 rules from your Secret Prompt Studio also apply automatically in Custom mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                    OutlinedTextField(
                        value = customDraft,
                        onValueChange = { customDraft = it },
                        placeholder = {
                            Text(
                                text = "Write your custom personality instructions here...",
                                color = liaColors.textSecondary
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = liaColors.accentViolet,
                            unfocusedBorderColor = liaColors.cardBorder,
                            focusedTextColor = liaColors.textPrimary,
                            unfocusedTextColor = liaColors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_personality_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveCustomPersonality(customDraft)
                        showCustomEditor = false
                    },
                    modifier = Modifier.testTag("save_custom_personality_button")
                ) {
                    Text("Save", color = liaColors.accentViolet)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEditor = false }) {
                    Text("Cancel", color = liaColors.textSecondary)
                }
            }
        )
    }
}

private fun personalityIconFor(id: String): ImageVector = when (id) {
    "normal" -> Icons.Rounded.Person
    "friendly" -> Icons.Rounded.WbSunny
    "professional" -> Icons.Rounded.Work
    "funny" -> Icons.Rounded.Mood
    "companion", "gf_mode" -> Icons.Rounded.Favorite
    "teacher" -> Icons.Rounded.School
    "developer" -> Icons.Rounded.Code
    "hungry" -> Icons.Rounded.Fastfood
    "nautanki" -> Icons.Rounded.TheaterComedy
    else -> Icons.Rounded.AutoAwesome
}

@Composable
fun LookAndFeelScreen(
    config: AssistantConfig,
    onBack: () -> Unit,
    onUpdateTheme: (String) -> Unit,
    onUpdateOrbStyle: (String) -> Unit,
    onUpdateCharacter: (String) -> Unit,
    onUpdateReduceMotion: (Boolean) -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    var showThemePicker by remember { mutableStateOf(false) }
    var showOrbPicker by remember { mutableStateOf(false) }
    var showCharacterPicker by remember { mutableStateOf(false) }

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
                title = "Look & feel",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            LiaGlassCard {
                SettingsRowItem(
                    title = "Theme",
                    subtitle = config.themeMode,
                    icon = Icons.Rounded.Palette,
                    testTag = "look_theme_row",
                    onClick = { showThemePicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Orb style",
                    subtitle = config.orbStyle,
                    icon = Icons.Rounded.AutoAwesome,
                    testTag = "look_orb_row",
                    onClick = { showOrbPicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Home character",
                    subtitle = when (config.homeCharacter) {
                        "headphones" -> "Headphones avatar"
                        "saree" -> "Traditional saree"
                        else -> "Original artwork"
                    },
                    icon = Icons.Rounded.Face,
                    testTag = "look_character_row",
                    onClick = { showCharacterPicker = true }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiaIconTile(
                        icon = Icons.Rounded.AccessibilityNew,
                        contentDescription = "Reduce motion"
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reduce motion",
                            style = MaterialTheme.typography.titleMedium,
                            color = liaColors.textPrimary
                        )
                        Text(
                            text = "Calmer screens with fewer animations",
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                    Switch(
                        checked = config.reduceMotion,
                        onCheckedChange = onUpdateReduceMotion,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = liaColors.accentPurple
                        ),
                        modifier = Modifier.testTag("look_reduce_motion_switch")
                    )
                }
            }
        }
    }

    if (showThemePicker) {
        AlertDialog(
            onDismissRequest = { showThemePicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Theme", color = liaColors.textPrimary) },
            text = {
                Column {
                    listOf("Dark", "Light", "System").forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateTheme(mode)
                                    showThemePicker = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = config.themeMode == mode,
                                onClick = {
                                    onUpdateTheme(mode)
                                    showThemePicker = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode, color = liaColors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemePicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }

    if (showOrbPicker) {
        AlertDialog(
            onDismissRequest = { showOrbPicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Orb style", color = liaColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Classic", "Nebula", "Aurora").forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateOrbStyle(style)
                                    showOrbPicker = false
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlowingOrbCanvas(
                                modifier = Modifier.size(38.dp),
                                orbStyle = style,
                                reduceMotion = config.reduceMotion
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = style,
                                color = liaColors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (config.orbStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = liaColors.accentViolet)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOrbPicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }

    if (showCharacterPicker) {
        AlertDialog(
            onDismissRequest = { showCharacterPicker = false },
            containerColor = liaColors.surfaceCard,
            title = { Text("Home character", color = liaColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        "original" to "Original artwork",
                        "headphones" to "Headphones avatar",
                        "saree" to "Traditional saree"
                    ).forEach { (id, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateCharacter(id)
                                    showCharacterPicker = false
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = characterDrawableForId(id)),
                                contentDescription = label,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                color = liaColors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (config.homeCharacter == id) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = liaColors.accentViolet)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCharacterPicker = false }) {
                    Text("Close", color = liaColors.accentViolet)
                }
            }
        )
    }
}
