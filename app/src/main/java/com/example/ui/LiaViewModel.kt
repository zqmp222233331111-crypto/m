package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AssistantConfig
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.data.LiaAiRepository
import com.example.data.LiaLocalRepository
import com.example.data.LocalApiKeys
import com.example.data.LocalKeysStore
import com.example.data.PhoneControlEngine
import com.example.data.TwoPartSystemPrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "LiaViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

class LiaViewModel(
    private val localRepository: LiaLocalRepository,
    private val aiRepository: LiaAiRepository,
    private val localKeysStore: LocalKeysStore,
    private val phoneControlEngine: PhoneControlEngine
) : ViewModel() {

    val assistantConfig: StateFlow<AssistantConfig> = localRepository
        .observeAssistantConfig()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Failed observing assistant config", error)
            emit(AssistantConfig())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AssistantConfig()
        )

    val localApiKeys: StateFlow<LocalApiKeys> = localKeysStore.localKeysFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = LocalApiKeys()
        )

    val chatsState: StateFlow<UiState<List<ChatSession>>> = localRepository
        .observeChats()
        .map<List<ChatSession>, UiState<List<ChatSession>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing chat history", error)
            emit(UiState.Error(error.localizedMessage ?: "Failed to load chat history."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessage>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                localRepository.observeMessages(chatId)
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Error observing messages", error)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    private val _chatMode = MutableStateFlow("chat")
    val chatMode: StateFlow<String> = _chatMode.asStateFlow()

    private val _lastVoiceReply = MutableStateFlow("")
    val lastVoiceReply: StateFlow<String> = _lastVoiceReply.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun setChatMode(mode: String) {
        _chatMode.value = mode
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
        _aiStreamState.value = AiStreamState.Idle
    }

    fun startNewChat(mode: String = "chat") {
        _activeChatId.value = null
        _chatMode.value = mode
        _aiStreamState.value = AiStreamState.Idle
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun sendMessage(
        prompt: String,
        mode: String = _chatMode.value,
        onVoiceReplyReady: ((String) -> Unit)? = null,
        onVoiceTurnFailed: (() -> Unit)? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            onVoiceTurnFailed?.invoke()
            return
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading
            try {
                val config = assistantConfig.value
                var chatId = _activeChatId.value
                if (chatId.isNullOrBlank()) {
                    val created = localRepository.createChatSession(
                        title = cleanPrompt.take(48),
                        personalityId = config.personalityId,
                        preview = cleanPrompt
                    )
                    chatId = created.getOrElse { err ->
                        _aiStreamState.value = AiStreamState.Error(
                            err.localizedMessage ?: "Could not start chat session."
                        )
                        onVoiceTurnFailed?.invoke()
                        return@launch
                    }
                    _activeChatId.value = chatId
                }

                val historySnapshot = activeMessages.value
                localRepository.appendMessage(
                    chatId = chatId,
                    sender = "user",
                    text = cleanPrompt,
                    mode = mode
                )

                val deviceControlStatus = phoneControlEngine.buildCapabilityContextForAi()
                val fullReply = aiRepository.streamChatReply(
                    historyMessages = historySnapshot,
                    userPrompt = cleanPrompt,
                    config = config,
                    mode = mode,
                    localKeys = localApiKeys.value,
                    deviceControlStatus = deviceControlStatus,
                    onChunk = { partial ->
                        val cleanPartial = PhoneControlEngine.stripPartialActionTags(partial)
                        _aiStreamState.value = AiStreamState.Streaming(cleanPartial)
                    }
                )

                val parsed = PhoneControlEngine.parseReply(fullReply)
                val report = if (parsed.actions.isNotEmpty()) {
                    phoneControlEngine.executeActions(parsed.actions)
                } else {
                    null
                }

                val finalReply = buildString {
                    val base = parsed.visibleText.ifBlank {
                        report?.executedNotes?.joinToString(", ").orEmpty()
                    }
                    append(base)
                    val screenInfo = report?.screenSummary
                    if (!screenInfo.isNullOrBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(screenInfo)
                    }
                }.trim()

                if (!report?.missingPermissionHint.isNullOrBlank()) {
                    _statusBanner.value = report?.missingPermissionHint
                } else if (report != null && report.executedNotes.isNotEmpty()) {
                    _statusBanner.value = report.executedNotes.joinToString(" • ")
                }

                if (finalReply.isNotBlank()) {
                    localRepository.appendMessage(
                        chatId = chatId,
                        sender = "assistant",
                        text = finalReply,
                        mode = mode
                    )
                    _aiStreamState.value = AiStreamState.Idle
                    if (mode == "voice") {
                        _lastVoiceReply.value = finalReply
                    }
                    onVoiceReplyReady?.invoke(finalReply)
                } else {
                    _aiStreamState.value = AiStreamState.Error("The model returned an empty response.")
                    onVoiceTurnFailed?.invoke()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _aiStreamState.value = AiStreamState.Error("Request timed out. Please try again.")
                onVoiceTurnFailed?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "Failed to generate reply."
                )
                onVoiceTurnFailed?.invoke()
            }
        }
    }

    fun sendVoiceAudioTurn(
        wavBytes: ByteArray,
        onVoiceReplyReady: (String) -> Unit,
        onNoSpeechDetected: () -> Unit,
        onVoiceTurnFailed: (String) -> Unit
    ) {
        if (wavBytes.size <= 44) {
            onNoSpeechDetected()
            return
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading
            try {
                val config = assistantConfig.value
                val historySnapshot = activeMessages.value
                val deviceControlStatus = phoneControlEngine.buildCapabilityContextForAi()

                val audioResult = aiRepository.processVoiceAudioTurn(
                    wavBytes = wavBytes,
                    historyMessages = historySnapshot,
                    config = config,
                    localKeys = localApiKeys.value,
                    deviceControlStatus = deviceControlStatus,
                    onChunk = { partial ->
                        val cleanPartial = PhoneControlEngine.stripPartialActionTags(partial)
                            .replace("[[NO_SPEECH]]", "")
                            .trim()
                        if (cleanPartial.isNotBlank()) {
                            _aiStreamState.value = AiStreamState.Streaming(cleanPartial)
                        }
                    }
                )

                if (audioResult.assistantReply.contains("[[NO_SPEECH]]")) {
                    _aiStreamState.value = AiStreamState.Idle
                    onNoSpeechDetected()
                    return@launch
                }

                val parsed = PhoneControlEngine.parseReply(audioResult.assistantReply)
                val report = if (parsed.actions.isNotEmpty()) {
                    phoneControlEngine.executeActions(parsed.actions)
                } else {
                    null
                }

                val finalReply = buildString {
                    val base = parsed.visibleText.ifBlank {
                        report?.executedNotes?.joinToString(", ").orEmpty()
                    }
                    append(base)
                    val screenInfo = report?.screenSummary
                    if (!screenInfo.isNullOrBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(screenInfo)
                    }
                }.trim()

                if (!report?.missingPermissionHint.isNullOrBlank()) {
                    _statusBanner.value = report?.missingPermissionHint
                } else if (report != null && report.executedNotes.isNotEmpty()) {
                    _statusBanner.value = report.executedNotes.joinToString(" • ")
                }

                if (finalReply.isNotBlank()) {
                    var chatId = _activeChatId.value
                    if (chatId.isNullOrBlank()) {
                        val created = localRepository.createChatSession(
                            title = audioResult.userTranscript.ifBlank { "Live Voice Call" }.take(48),
                            personalityId = config.personalityId,
                            preview = finalReply
                        )
                        chatId = created.getOrNull()
                        if (!chatId.isNullOrBlank()) {
                            _activeChatId.value = chatId
                        }
                    }
                    if (!chatId.isNullOrBlank()) {
                        localRepository.appendMessage(
                            chatId = chatId,
                            sender = "user",
                            text = audioResult.userTranscript.ifBlank { "[Voice]" },
                            mode = "voice"
                        )
                        localRepository.appendMessage(
                            chatId = chatId,
                            sender = "assistant",
                            text = finalReply,
                            mode = "voice"
                        )
                    }
                    _aiStreamState.value = AiStreamState.Idle
                    _lastVoiceReply.value = finalReply
                    onVoiceReplyReady(finalReply)
                } else {
                    _aiStreamState.value = AiStreamState.Idle
                    onNoSpeechDetected()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice audio turn timed out", e)
                val msg = "Connection timed out. Please speak again."
                _aiStreamState.value = AiStreamState.Error(msg)
                onVoiceTurnFailed(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice audio turn failed", e)
                val msg = e.localizedMessage ?: "Could not reach AI. Check internet or add a key in Connections."
                _aiStreamState.value = AiStreamState.Error(msg)
                onVoiceTurnFailed(msg)
            }
        }
    }

    fun generateImageOrSketch(prompt: String, sourceBitmap: Bitmap?) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() && sourceBitmap == null) return

        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            try {
                val bitmap = aiRepository.generateImageOrSketch(
                    prompt = cleanPrompt,
                    sourceBitmap = sourceBitmap
                )
                if (bitmap != null) {
                    val label = cleanPrompt.ifBlank { "Sketch transformation" }
                    _imageGenState.value = ImageGenState.Success(bitmap, label)
                } else {
                    _imageGenState.value = ImageGenState.Error("No image was returned by the model.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageGenState.value = ImageGenState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = ImageGenState.Error(
                    e.localizedMessage ?: "Image generation failed."
                )
            }
        }
    }

    fun resetImageState() {
        _imageGenState.value = ImageGenState.Idle
    }

    fun updateAssistantConfig(transform: (AssistantConfig) -> AssistantConfig) {
        viewModelScope.launch {
            val updated = transform(assistantConfig.value)
            val res = localRepository.saveAssistantConfig(updated)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save setting."
            }
        }
    }

    fun saveCustomModeProfile(
        userName: String,
        relationship: String,
        description: String
    ) {
        viewModelScope.launch {
            val updated = assistantConfig.value.copy(
                personalityId = "custom",
                customUserName = userName.trim(),
                customRelationship = relationship.trim(),
                customPersonalityPrompt = description.trim()
            )
            val res = localRepository.saveAssistantConfig(updated)
            _statusBanner.value = if (res.isSuccess) {
                "Custom Mode saved! Active now."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save Custom Mode."
            }
        }
    }

    fun saveTwoPartSecretPrompts(
        partOneCore: String,
        partTwoCustom: String
    ) {
        viewModelScope.launch {
            val updated = assistantConfig.value.copy(
                secretPartOneSystemPrompt = partOneCore,
                secretPartTwoCustomPrompt = partTwoCustom
            )
            val res = localRepository.saveAssistantConfig(updated)
            _statusBanner.value = if (res.isSuccess) {
                "Two-part system prompt saved."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save system prompt."
            }
        }
    }

    fun previewTwoPartPrompt(mode: String = "chat"): TwoPartSystemPrompt =
        aiRepository.buildTwoPartSystemPrompt(assistantConfig.value, mode)

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            localKeysStore.saveGeminiKey(key)
            _statusBanner.value = "Gemini key saved locally on this device."
        }
    }

    fun saveGroqKeys(keys: String) {
        viewModelScope.launch {
            localKeysStore.saveGroqKeys(keys)
            _statusBanner.value = "Groq keys saved locally on this device."
        }
    }

    fun saveElevenLabsKey(key: String) {
        viewModelScope.launch {
            localKeysStore.saveElevenLabsKey(key)
            _statusBanner.value = "ElevenLabs key saved locally on this device."
        }
    }

    fun unlockSecretStudio() {
        viewModelScope.launch {
            localKeysStore.setSecretStudioUnlocked(true)
            _statusBanner.value = "Secret System Prompt Studio unlocked."
        }
    }

    fun lockSecretStudio() {
        viewModelScope.launch {
            localKeysStore.setSecretStudioUnlocked(false)
            _statusBanner.value = "Secret Studio hidden."
        }
    }

    fun markPermissionsSetupCompleted() {
        viewModelScope.launch {
            localKeysStore.setPermissionsSetupCompleted(true)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            if (_activeChatId.value == chatId) {
                _activeChatId.value = null
            }
            val res = localRepository.deleteChatSession(chatId)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete chat."
            }
        }
    }

    fun deleteAllChats() {
        viewModelScope.launch {
            _activeChatId.value = null
            val res = localRepository.deleteAllChats()
            _statusBanner.value = if (res.isSuccess) {
                "All saved chats cleared."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to clear chats."
            }
        }
    }

    companion object {
        fun provideFactory(
            localRepository: LiaLocalRepository,
            aiRepository: LiaAiRepository,
            localKeysStore: LocalKeysStore,
            phoneControlEngine: PhoneControlEngine
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LiaViewModel(
                    localRepository = localRepository,
                    aiRepository = aiRepository,
                    localKeysStore = localKeysStore,
                    phoneControlEngine = phoneControlEngine
                )
            }
        }
    }
}
