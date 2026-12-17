package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AssistantConfig
import com.example.data.PhoneControlEngine
import com.example.data.TwoPartSystemPrompt
import com.example.ui.components.LiaGlassCard
import com.example.ui.components.LiaSectionHeader
import com.example.ui.components.LiaTopBackBar
import com.example.ui.components.characterDrawableForId
import com.example.ui.theme.LocalLiaColors

@Composable
fun SecretPromptStudioScreen(
    config: AssistantConfig,
    previewBuilder: () -> TwoPartSystemPrompt,
    onBack: () -> Unit,
    onSavePrompts: (partOneCore: String, partTwoCustom: String) -> Unit,
    onHideSecretStudio: () -> Unit
) {
    BackHandler { onBack() }

    val liaColors = LocalLiaColors.current
    var partOneDraft by remember(config.secretPartOneSystemPrompt) {
        mutableStateOf(config.secretPartOneSystemPrompt)
    }
    var partTwoDraft by remember(config.secretPartTwoCustomPrompt) {
        mutableStateOf(config.secretPartTwoCustomPrompt)
    }
    var showPreview by remember { mutableStateOf(false) }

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
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiaTopBackBar(
                title = "Secret Prompt Studio",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp),
                trailingContent = {
                    TextButton(
                        onClick = {
                            onHideSecretStudio()
                            onBack()
                        },
                        modifier = Modifier.testTag("secret_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Hide secret studio",
                            tint = liaColors.accentGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hide", color = liaColors.accentGold)
                    }
                }
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = liaColors.badgeAmberBg,
                border = BorderStroke(1.dp, liaColors.accentGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = liaColors.accentGold
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Your system prompt is split into 2 parts. Write and modify both parts anytime—especially Part 2 for Custom Mode rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textPrimary
                    )
                }
            }

            // PART 1: Core System Prompt
            LiaSectionHeader(title = "PART 1 — CORE SYSTEM PROMPT", subtitle = "Base rules")
            LiaGlassCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Controls global assistant identity, behavior, and general boundaries across all modes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                    OutlinedTextField(
                        value = partOneDraft,
                        onValueChange = { partOneDraft = it },
                        placeholder = {
                            Text(
                                text = "Enter Part 1 core system prompt...",
                                color = liaColors.textSecondary
                            )
                        },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = liaColors.accentViolet,
                            unfocusedBorderColor = liaColors.cardBorder,
                            focusedTextColor = liaColors.textPrimary,
                            unfocusedTextColor = liaColors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_part_one_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { partOneDraft = AssistantConfig.DEFAULT_PART_ONE_CORE_PROMPT }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = liaColors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset Base", color = liaColors.textSecondary)
                        }
                    }
                }
            }

            // PART 2: Custom Mode System Prompt (Blank by default!)
            LiaSectionHeader(title = "PART 2 — CUSTOM SYSTEM PROMPT", subtitle = "Owner-authored")
            LiaGlassCard(borderColor = liaColors.accentViolet.copy(alpha = 0.7f)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Define exact rules for Custom Mode: what the AI can do, what is restricted, tone, and special instructions. Left empty by default so only you control it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                    OutlinedTextField(
                        value = partTwoDraft,
                        onValueChange = { partTwoDraft = it },
                        placeholder = {
                            Text(
                                text = "Write your Custom Mode system prompt (allowed / restricted rules) here...",
                                color = liaColors.textSecondary
                            )
                        },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = liaColors.accentGold,
                            unfocusedBorderColor = liaColors.cardBorder,
                            focusedTextColor = liaColors.textPrimary,
                            unfocusedTextColor = liaColors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_part_two_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { partTwoDraft = "" }) {
                            Text("Clear Part 2", color = liaColors.dangerRed)
                        }
                    }
                }
            }

            Button(
                onClick = { onSavePrompts(partOneDraft, partTwoDraft) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = liaColors.accentPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("secret_save_prompts_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Two-Part System Prompt", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { showPreview = !showPreview },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, liaColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = liaColors.accentViolet)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (showPreview) "Hide Combined Prompt Preview" else "Inspect Combined Prompt",
                    color = liaColors.textPrimary
                )
            }

            if (showPreview) {
                val preview = previewBuilder()
                LiaGlassCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Active Combined Prompt (${config.personalityId})",
                            style = MaterialTheme.typography.titleSmall,
                            color = liaColors.accentViolet
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preview.combinedInstruction,
                            style = MaterialTheme.typography.bodySmall,
                            color = liaColors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatsMemoryScreen(
    savedChatsCount: Int,
    onBack: () -> Unit,
    onClearAllChats: () -> Unit
) {
    BackHandler { onBack() }
    val liaColors = LocalLiaColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiaTopBackBar(
                title = "Chats & memory",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            LiaGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "$savedChatsCount saved conversations",
                        style = MaterialTheme.typography.titleMedium,
                        color = liaColors.textPrimary
                    )
                    Text(
                        text = "Your chat threads and two-part system prompt settings are saved privately on this device—no Google account required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                    Button(
                        onClick = onClearAllChats,
                        enabled = savedChatsCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = liaColors.dangerRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear All Saved Chats")
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneControlScreen(
    phoneControlEngine: PhoneControlEngine,
    onOpenPermissionsWizard: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(phoneControlEngine.getPermissionSnapshot()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = phoneControlEngine.getPermissionSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        snapshot = phoneControlEngine.getPermissionSnapshot()
    }

    val openAppSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiaTopBackBar(
                title = "Phone control",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            LiaGlassCard(borderColor = liaColors.accentViolet.copy(alpha = 0.6f)) {
                SettingsRowItem(
                    title = "Step-by-Step Permissions Wizard",
                    subtitle = "${snapshot.grantedCount} of 6 permissions allowed",
                    icon = Icons.Rounded.Shield,
                    badgeText = if (snapshot.allGranted) "Ready" else "Setup",
                    onClick = onOpenPermissionsWizard
                )
            }

            LiaSectionHeader(title = "VOICE & FULL CONTROL PERMISSIONS")
            LiaGlassCard {
                SettingsRowItem(
                    title = "Accessibility (Full Phone Control)",
                    subtitle = if (snapshot.accessibility) {
                        "Active — can tap, scroll, type, read screen & navigate"
                    } else {
                        "Off — tap to enable LIA Phone Control in Accessibility"
                    },
                    icon = Icons.Rounded.AccessibilityNew,
                    badgeText = if (snapshot.accessibility) "Allowed" else "Allow",
                    onClick = { phoneControlEngine.openSystemSettings("accessibility") }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Microphone",
                    subtitle = if (snapshot.microphone) "Allowed — ready for live voice calls" else "Tap to allow microphone",
                    icon = Icons.Rounded.Mic,
                    badgeText = if (snapshot.microphone) "Allowed" else "Allow",
                    onClick = {
                        if (!snapshot.microphone) permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        else openAppSettings()
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Phone Calls",
                    subtitle = if (snapshot.callPhone) "Allowed — direct voice calling enabled" else "Tap to allow direct calling",
                    icon = Icons.Rounded.Call,
                    badgeText = if (snapshot.callPhone) "Allowed" else "Allow",
                    onClick = {
                        if (!snapshot.callPhone) permLauncher.launch(Manifest.permission.CALL_PHONE)
                        else openAppSettings()
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Contacts",
                    subtitle = if (snapshot.contacts) "Allowed — call & message contacts by name" else "Tap to allow contacts access",
                    icon = Icons.Rounded.Contacts,
                    badgeText = if (snapshot.contacts) "Allowed" else "Allow",
                    onClick = {
                        if (!snapshot.contacts) permLauncher.launch(Manifest.permission.READ_CONTACTS)
                        else openAppSettings()
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Camera & Flashlight",
                    subtitle = if (snapshot.camera) "Allowed — voice torch & camera ready" else "Tap to allow camera & torch",
                    icon = Icons.Rounded.CameraAlt,
                    badgeText = if (snapshot.camera) "Allowed" else "Allow",
                    onClick = {
                        if (!snapshot.camera) permLauncher.launch(Manifest.permission.CAMERA)
                        else openAppSettings()
                    }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                    SettingsRowItem(
                        title = "Notifications",
                        subtitle = if (snapshot.notifications) "Allowed" else "Tap to allow notifications",
                        icon = Icons.Rounded.Notifications,
                        badgeText = if (snapshot.notifications) "Allowed" else "Allow",
                        onClick = {
                            if (!snapshot.notifications) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openAppSettings()
                        }
                    )
                }
            }

            LiaSectionHeader(title = "QUICK DEVICE ACTIONS")
            LiaGlassCard {
                SettingsRowItem(
                    title = "Open Phone Dialer",
                    subtitle = "Launch dial pad to place a call",
                    icon = Icons.Rounded.Call,
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL)
                        runCatching { context.startActivity(intent) }
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Set an Alarm",
                    subtitle = "Open Android Clock alarms",
                    icon = Icons.Rounded.Alarm,
                    onClick = {
                        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
                        runCatching { context.startActivity(intent) }
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Input & Voice Keyboard Settings",
                    subtitle = "Manage system keyboard & speech input",
                    icon = Icons.Rounded.Keyboard,
                    onClick = {
                        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                        runCatching { context.startActivity(intent) }
                    }
                )
                HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                SettingsRowItem(
                    title = "Quick Web Search",
                    subtitle = "Open browser search",
                    icon = Icons.Rounded.Search,
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }
    }
}

@Composable
fun AboutScreen(
    config: AssistantConfig,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val liaColors = LocalLiaColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(liaColors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiaTopBackBar(
                title = "Privacy & about",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = 0.dp)
            )

            LiaGlassCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .clip(CircleShape)
                            .border(
                                2.dp,
                                Brush.linearGradient(listOf(liaColors.accentViolet, liaColors.accentMagenta)),
                                CircleShape
                            )
                    ) {
                        Image(
                            painter = painterResource(id = characterDrawableForId(config.homeCharacter)),
                            contentDescription = "Assistant portrait",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${config.assistantName.uppercase()} AI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = liaColors.textPrimary
                    )
                    Text(
                        text = "Personal Voice & Chat Assistant • v1.14",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${config.assistantName} is a voice-first AI companion designed to help you talk naturally, write content, create images & sketches, and customize AI behavior through a two-part system prompt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = liaColors.textSecondary
                    )
                }
            }

            LiaGlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Private On-Device Storage",
                        style = MaterialTheme.typography.titleSmall,
                        color = liaColors.textPrimary
                    )
                    Text(
                        text = "All conversations, voice preferences, API keys, and your two-part system prompt stay locally on this phone with no account sign-in required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = liaColors.textSecondary
                    )
                }
            }
        }
    }
}
