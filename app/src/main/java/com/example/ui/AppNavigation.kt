package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.LiaAiRepository
import com.example.data.LiaLocalRepository
import com.example.data.LocalKeysStore
import com.example.data.PersonalityCatalog
import com.example.data.VoiceController
import com.example.ui.components.FloatingBottomNavBar
import com.example.ui.components.LiaIconTile
import com.example.ui.components.MainNavTab
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsMemoryScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LookAndFeelScreen
import com.example.ui.screens.PersonalityScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.SecretPromptStudioScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceCallScreen
import com.example.ui.screens.VoiceLanguageScreen
import com.example.ui.theme.LiaTheme
import com.example.ui.theme.LocalLiaColors

object LiaRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val VOICE_CALL = "voice_call"
    const val PERSONALITY = "personality"
    const val CONNECTIONS = "connections"
    const val VOICE_LANGUAGE = "voice_language"
    const val CHATS_MEMORY = "chats_memory"
    const val LOOK_FEEL = "look_feel"
    const val PHONE_CONTROL = "phone_control"
    const val ABOUT = "about"
    const val SECRET_STUDIO = "secret_studio"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppContent() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val viewModelFactory = remember {
        LiaViewModel.provideFactory(
            localRepository = LiaLocalRepository(appContext),
            aiRepository = LiaAiRepository(),
            localKeysStore = LocalKeysStore(appContext)
        )
    }
    val viewModel: LiaViewModel = viewModel(factory = viewModelFactory)

    val voiceController = remember { VoiceController(appContext) }
    DisposableEffect(Unit) {
        onDispose { voiceController.release() }
    }

    val config by viewModel.assistantConfig.collectAsStateWithLifecycle()
    val localKeys by viewModel.localApiKeys.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val chatMode by viewModel.chatMode.collectAsStateWithLifecycle()
    val lastVoiceReply by viewModel.lastVoiceReply.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val isListening by voiceController.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceController.isSpeaking.collectAsStateWithLifecycle()
    val isLiveCallActive by voiceController.isLiveCallActive.collectAsStateWithLifecycle()
    val isCallMuted by voiceController.isCallMuted.collectAsStateWithLifecycle()
    val isEarpieceMode by voiceController.isEarpieceMode.collectAsStateWithLifecycle()
    val audioLevel by voiceController.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by voiceController.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by voiceController.voiceError.collectAsStateWithLifecycle()

    val latestConfig by rememberUpdatedState(config)
    val latestElevenLabsKey by rememberUpdatedState(localKeys.elevenLabsKey)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LiaRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }
    var showQuickMenu by remember { mutableStateOf(false) }
    var showStartupMicDialog by remember { mutableStateOf(false) }

    val handleVoiceTurn: (String) -> Unit = { spokenText ->
        voiceController.notifyAiTurnStarted()
        viewModel.sendMessage(
            prompt = spokenText,
            mode = "voice",
            onVoiceReplyReady = { reply ->
                voiceController.speak(
                    text = reply,
                    config = latestConfig,
                    elevenLabsKey = latestElevenLabsKey,
                    scope = scope
                )
            },
            onVoiceTurnFailed = {
                voiceController.resumeLiveCallIfNeeded(800L)
            }
        )
    }

    val startVoiceTurn: () -> Unit = {
        if (isListening) {
            voiceController.stopListening()
        } else {
            voiceController.startListening(latestConfig.language, handleVoiceTurn)
        }
    }

    val startContinuousLiveCall: () -> Unit = {
        voiceController.startLiveCall(latestConfig.language, handleVoiceTurn)
    }

    val startupMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showStartupMicDialog = false
            if (latestConfig.listenOnOpen && !isListening && !isLiveCallActive) {
                startVoiceTurn()
            }
        } else {
            showStartupMicDialog = true
        }
    }

    LaunchedEffect(Unit) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            startupMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else if (config.listenOnOpen && !isListening) {
            startVoiceTurn()
        }
    }

    LaunchedEffect(config.language) {
        voiceController.updateLiveCallLanguage(config.language)
    }

    LaunchedEffect(statusBanner) {
        val message = statusBanner
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusBanner()
        }
    }

    val navigateToTopTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(LiaRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LiaTheme(themeMode = config.themeMode) {
        val liaColors = LocalLiaColors.current
        Scaffold(
            containerColor = liaColors.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (currentRoute == LiaRoutes.VOICE_CALL) 16.dp else 92.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding().coerceAtMost(0.dp))
            ) {
                NavHost(
                    navController = navController,
                    startDestination = LiaRoutes.HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(LiaRoutes.HOME) {
                        HomeScreen(
                            config = config,
                            isListening = isListening,
                            audioLevel = audioLevel,
                            partialTranscript = partialTranscript,
                            onOpenMenu = { showQuickMenu = true },
                            onOpenSettings = { navigateToTopTab(LiaRoutes.SETTINGS) },
                            onTapToTalk = startVoiceTurn,
                            onAskAnythingSubmit = { text ->
                                viewModel.setChatMode("chat")
                                viewModel.sendMessage(text, mode = "chat")
                                navigateToTopTab(LiaRoutes.CHAT)
                            },
                            onOpenChatMode = {
                                viewModel.setChatMode("chat")
                                navigateToTopTab(LiaRoutes.CHAT)
                            },
                            onOpenCreateImageMode = {
                                viewModel.setChatMode("image")
                                navigateToTopTab(LiaRoutes.CHAT)
                            },
                            onOpenWriteMode = {
                                viewModel.setChatMode("write")
                                navigateToTopTab(LiaRoutes.CHAT)
                            },
                            onOpenPersonality = {
                                navController.navigate(LiaRoutes.PERSONALITY)
                            }
                        )
                    }

                    composable(LiaRoutes.CHAT) {
                        ChatScreen(
                            config = config,
                            chatMode = chatMode,
                            messages = activeMessages,
                            aiStreamState = aiStreamState,
                            imageGenState = imageGenState,
                            onModeChanged = { viewModel.setChatMode(it) },
                            onNewChat = { viewModel.startNewChat(chatMode) },
                            onSendPrompt = { prompt -> viewModel.sendMessage(prompt) },
                            onGenerateImage = { prompt, bitmap ->
                                viewModel.generateImageOrSketch(prompt, bitmap)
                            },
                            onSpeakText = { text ->
                                voiceController.speak(
                                    text = text,
                                    config = config,
                                    elevenLabsKey = localKeys.elevenLabsKey,
                                    scope = scope
                                )
                            },
                            onOpenPersonality = { navController.navigate(LiaRoutes.PERSONALITY) }
                        )
                    }

                    composable(LiaRoutes.HISTORY) {
                        HistoryScreen(
                            chatsState = chatsState,
                            onOpenChat = { chatId ->
                                viewModel.selectChat(chatId)
                                viewModel.setChatMode("chat")
                                navigateToTopTab(LiaRoutes.CHAT)
                            },
                            onDeleteChat = { chatId -> viewModel.deleteChat(chatId) }
                        )
                    }

                    composable(LiaRoutes.SETTINGS) {
                        val count = (chatsState as? UiState.Success)?.data?.size ?: 0
                        SettingsScreen(
                            config = config,
                            localKeys = localKeys,
                            savedChatsCount = count,
                            onBack = { navigateToTopTab(LiaRoutes.HOME) },
                            onOpenConnections = { navController.navigate(LiaRoutes.CONNECTIONS) },
                            onOpenVoiceLanguage = { navController.navigate(LiaRoutes.VOICE_LANGUAGE) },
                            onOpenChatsMemory = { navController.navigate(LiaRoutes.CHATS_MEMORY) },
                            onOpenLookAndFeel = { navController.navigate(LiaRoutes.LOOK_FEEL) },
                            onOpenPhoneControl = { navController.navigate(LiaRoutes.PHONE_CONTROL) },
                            onOpenAbout = { navController.navigate(LiaRoutes.ABOUT) },
                            onUnlockSecretStudio = { viewModel.unlockSecretStudio() },
                            onOpenSecretStudio = { navController.navigate(LiaRoutes.SECRET_STUDIO) }
                        )
                    }

                    composable(LiaRoutes.VOICE_CALL) {
                        VoiceCallScreen(
                            config = config,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isLiveCallActive = isLiveCallActive,
                            isMuted = isCallMuted,
                            isEarpieceMode = isEarpieceMode,
                            audioLevel = audioLevel,
                            partialTranscript = partialTranscript,
                            lastVoiceReply = lastVoiceReply,
                            aiStreamState = aiStreamState,
                            voiceError = voiceError,
                            onStartLiveCall = startContinuousLiveCall,
                            onSetMuted = { muted -> voiceController.setCallMuted(muted) },
                            onInterruptAndListen = { voiceController.interruptAndListen() },
                            onToggleEarpiece = { voiceController.toggleEarpieceMode() },
                            onSelectPersonality = { id ->
                                viewModel.updateAssistantConfig { it.copy(personalityId = id) }
                            },
                            onPreviewVoice = { profile, filter ->
                                voiceController.previewVoice(profile, filter, config.speechSpeed.toFloat())
                            },
                            onSelectVoiceAndFilter = { chosenVoice, chosenFilter ->
                                viewModel.updateAssistantConfig {
                                    it.copy(voiceName = chosenVoice, voiceFilter = chosenFilter)
                                }
                            },
                            onEndCall = {
                                voiceController.endLiveCall()
                                navController.popBackStack()
                            },
                            onMinimize = { navController.popBackStack() }
                        )
                    }

                    composable(LiaRoutes.PERSONALITY) {
                        PersonalityScreen(
                            config = config,
                            secretStudioUnlocked = localKeys.secretStudioUnlocked,
                            onBack = { navController.popBackStack() },
                            onSelectPersonality = { id ->
                                viewModel.updateAssistantConfig { it.copy(personalityId = id) }
                            },
                            onSaveCustomPersonality = { customText ->
                                viewModel.updateAssistantConfig {
                                    it.copy(
                                        personalityId = "custom",
                                        customPersonalityPrompt = customText
                                    )
                                }
                            },
                            onOpenSecretStudio = { navController.navigate(LiaRoutes.SECRET_STUDIO) }
                        )
                    }

                    composable(LiaRoutes.CONNECTIONS) {
                        ConnectionsScreen(
                            localKeys = localKeys,
                            onBack = { navController.popBackStack() },
                            onSaveGeminiKey = { viewModel.saveGeminiKey(it) },
                            onSaveGroqKeys = { viewModel.saveGroqKeys(it) },
                            onSaveElevenLabsKey = { viewModel.saveElevenLabsKey(it) }
                        )
                    }

                    composable(LiaRoutes.VOICE_LANGUAGE) {
                        VoiceLanguageScreen(
                            config = config,
                            localKeys = localKeys,
                            onBack = { navController.popBackStack() },
                            onOpenPersonality = { navController.navigate(LiaRoutes.PERSONALITY) },
                            onPreviewVoice = { profile, filter ->
                                voiceController.previewVoice(profile, filter, config.speechSpeed.toFloat())
                            },
                            onUpdateConfig = { transform -> viewModel.updateAssistantConfig(transform) }
                        )
                    }

                    composable(LiaRoutes.CHATS_MEMORY) {
                        val count = (chatsState as? UiState.Success)?.data?.size ?: 0
                        ChatsMemoryScreen(
                            savedChatsCount = count,
                            onBack = { navController.popBackStack() },
                            onClearAllChats = { viewModel.deleteAllChats() }
                        )
                    }

                    composable(LiaRoutes.LOOK_FEEL) {
                        LookAndFeelScreen(
                            config = config,
                            onBack = { navController.popBackStack() },
                            onUpdateTheme = { mode ->
                                viewModel.updateAssistantConfig { it.copy(themeMode = mode) }
                            },
                            onUpdateOrbStyle = { style ->
                                viewModel.updateAssistantConfig { it.copy(orbStyle = style) }
                            },
                            onUpdateCharacter = { charId ->
                                viewModel.updateAssistantConfig { it.copy(homeCharacter = charId) }
                            },
                            onUpdateReduceMotion = { reduced ->
                                viewModel.updateAssistantConfig { it.copy(reduceMotion = reduced) }
                            }
                        )
                    }

                    composable(LiaRoutes.PHONE_CONTROL) {
                        PhoneControlScreen(onBack = { navController.popBackStack() })
                    }

                    composable(LiaRoutes.ABOUT) {
                        AboutScreen(
                            config = config,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(LiaRoutes.SECRET_STUDIO) {
                        SecretPromptStudioScreen(
                            config = config,
                            previewBuilder = { viewModel.previewTwoPartPrompt(chatMode) },
                            onBack = { navController.popBackStack() },
                            onSavePrompts = { partOne, partTwo ->
                                viewModel.saveTwoPartSecretPrompts(partOne, partTwo)
                            },
                            onHideSecretStudio = { viewModel.lockSecretStudio() }
                        )
                    }
                }

                if (currentRoute != LiaRoutes.VOICE_CALL) {
                    val selectedTab = when (currentRoute) {
                        LiaRoutes.HOME -> MainNavTab.HOME
                        LiaRoutes.CHAT -> MainNavTab.CHAT
                        LiaRoutes.HISTORY -> MainNavTab.HISTORY
                        else -> MainNavTab.SETTINGS
                    }
                    FloatingBottomNavBar(
                        selectedTab = selectedTab,
                        orbStyle = config.orbStyle,
                        reduceMotion = config.reduceMotion,
                        onTabSelected = { tab ->
                            when (tab) {
                                MainNavTab.HOME -> navigateToTopTab(LiaRoutes.HOME)
                                MainNavTab.CHAT -> navigateToTopTab(LiaRoutes.CHAT)
                                MainNavTab.HISTORY -> navigateToTopTab(LiaRoutes.HISTORY)
                                MainNavTab.SETTINGS -> navigateToTopTab(LiaRoutes.SETTINGS)
                            }
                        },
                        onOrbClicked = { navController.navigate(LiaRoutes.VOICE_CALL) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        if (showQuickMenu) {
            ModalBottomSheet(
                onDismissRequest = { showQuickMenu = false },
                containerColor = liaColors.surfaceCard
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${config.assistantName.uppercase()} AI • Quick Menu",
                        style = MaterialTheme.typography.titleLarge,
                        color = liaColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    QuickMenuRow(
                        title = "New Chat",
                        subtitle = "Start a fresh AI conversation",
                        icon = Icons.Rounded.AddComment,
                        onClick = {
                            showQuickMenu = false
                            viewModel.startNewChat("chat")
                            navigateToTopTab(LiaRoutes.CHAT)
                        }
                    )
                    QuickMenuRow(
                        title = "Real-Time Voice Call",
                        subtitle = "Open the interactive glowing orb",
                        icon = Icons.Rounded.GraphicEq,
                        onClick = {
                            showQuickMenu = false
                            navController.navigate(LiaRoutes.VOICE_CALL)
                        }
                    )
                    QuickMenuRow(
                        title = "Create Image & Sketches",
                        subtitle = "Text-to-image or photo-to-sketch",
                        icon = Icons.Rounded.Image,
                        onClick = {
                            showQuickMenu = false
                            viewModel.setChatMode("image")
                            navigateToTopTab(LiaRoutes.CHAT)
                        }
                    )
                    QuickMenuRow(
                        title = "Personality",
                        subtitle = "Current: ${PersonalityCatalog.findById(config.personalityId).title}",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            showQuickMenu = false
                            navController.navigate(LiaRoutes.PERSONALITY)
                        }
                    )
                    QuickMenuRow(
                        title = "Voice & Language",
                        subtitle = "${config.voiceName} • ${config.language}",
                        icon = Icons.Rounded.RecordVoiceOver,
                        onClick = {
                            showQuickMenu = false
                            navController.navigate(LiaRoutes.VOICE_LANGUAGE)
                        }
                    )
                    if (localKeys.secretStudioUnlocked) {
                        HorizontalDivider(color = liaColors.cardBorder.copy(alpha = 0.5f))
                        QuickMenuRow(
                            title = "Secret Two-Part Prompt Studio",
                            subtitle = "Edit Part 1 (Core) & Part 2 (Custom Mode)",
                            icon = Icons.Rounded.LockOpen,
                            onClick = {
                                showQuickMenu = false
                                navController.navigate(LiaRoutes.SECRET_STUDIO)
                            }
                        )
                    }
                    QuickMenuRow(
                        title = "Settings",
                        subtitle = "All AI, voice & appearance options",
                        icon = Icons.Rounded.Settings,
                        onClick = {
                            showQuickMenu = false
                            navigateToTopTab(LiaRoutes.SETTINGS)
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }

        if (showStartupMicDialog) {
            AlertDialog(
                onDismissRequest = { showStartupMicDialog = false },
                containerColor = liaColors.surfaceCard,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = liaColors.accentViolet
                    )
                },
                title = {
                    Text(
                        text = "Microphone Access Required",
                        color = liaColors.textPrimary
                    )
                },
                text = {
                    Text(
                        text = "Allow microphone permission so you can talk hands-free with ${config.assistantName} in real-time voice calls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = liaColors.textSecondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showStartupMicDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        runCatching { context.startActivity(intent) }
                    }) {
                        Text("Open Settings", color = liaColors.accentViolet)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showStartupMicDialog = false
                        startupMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }) {
                        Text("Allow Mic", color = liaColors.accentGold)
                    }
                }
            )
        }
    }
}

@Composable
private fun QuickMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiaIconTile(icon = icon, contentDescription = title)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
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
    }
}
