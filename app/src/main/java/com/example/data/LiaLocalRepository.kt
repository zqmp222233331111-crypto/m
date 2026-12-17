package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LiaLocalRepository(
    private val dao: LiaDao
) {
    constructor(context: Context) : this(LiaDatabase.getInstance(context).liaDao())

    fun observeChats(): Flow<List<ChatSession>> =
        dao.observeChats().map { list -> list.map { it.toModel() } }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(chatId).map { list -> list.map { it.toModel() } }

    fun observeAssistantConfig(): Flow<AssistantConfig> =
        dao.observeAssistantConfig().map { entity -> entity?.toModel() ?: AssistantConfig() }

    suspend fun saveAssistantConfig(config: AssistantConfig): Result<Unit> {
        return try {
            val safeName = config.assistantName.trim().ifBlank { "Lia" }.take(40)
            val safeSpeed = config.speechSpeed.coerceIn(0.5, 2.0)
            val safeVol = config.voiceVolume.coerceIn(0L, 100L)
            val safePart1 = config.secretPartOneSystemPrompt.take(8000)
            val safePart2 = config.secretPartTwoCustomPrompt.take(8000)
            val safeCustomUserName = config.customUserName.trim().take(80)
            val safeCustomRelation = config.customRelationship.trim().take(120)
            val safeCustomPersona = config.customPersonalityPrompt.take(25000)
            val safeFilter = config.voiceFilter.takeIf { it in VoiceFilterCatalog.validIds } ?: "natural"

            val entity = AssistantConfigEntity(
                id = 1,
                assistantName = safeName,
                personalityId = config.personalityId.ifBlank { "normal" }.take(40),
                customUserName = safeCustomUserName,
                customRelationship = safeCustomRelation,
                customPersonalityPrompt = safeCustomPersona,
                secretPartOneSystemPrompt = safePart1,
                secretPartTwoCustomPrompt = safePart2,
                language = config.language.ifBlank { "Auto" }.take(40),
                responseStyle = config.responseStyle.ifBlank { "Balanced" }.take(30),
                voiceName = config.voiceName.ifBlank { "Kore" }.take(40),
                voiceFilter = safeFilter,
                voiceModel = config.voiceModel.ifBlank { "Gemini 4 Hydrogen" }.take(50),
                speechSpeed = safeSpeed,
                voiceVolume = safeVol,
                listenOnOpen = config.listenOnOpen,
                themeMode = config.themeMode.takeIf { it in listOf("Dark", "Light", "System") }.orEmpty().ifBlank { "Dark" },
                orbStyle = config.orbStyle.takeIf { it in listOf("Classic", "Nebula", "Aurora") }.orEmpty().ifBlank { "Classic" },
                homeCharacter = config.homeCharacter.takeIf { it in listOf("original", "headphones", "saree") }.orEmpty().ifBlank { "original" },
                reduceMotion = config.reduceMotion,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertAssistantConfig(entity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createChatSession(
        title: String,
        personalityId: String,
        preview: String = ""
    ): Result<String> {
        return try {
            val chatId = "chat_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val now = System.currentTimeMillis()
            val safeTitle = title.trim().ifBlank { "New Conversation" }.take(120)
            dao.insertChatSession(
                ChatSessionEntity(
                    id = chatId,
                    title = safeTitle,
                    lastMessagePreview = preview.take(500),
                    personality = personalityId.ifBlank { "normal" }.take(60),
                    messageCount = 0L,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        chatId: String,
        sender: String,
        text: String,
        mode: String,
        hasImage: Boolean = false
    ): Result<Unit> {
        return try {
            require(chatId.isNotBlank()) { "Chat ID cannot be blank" }
            val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val now = System.currentTimeMillis()
            val safeSender = if (sender == "assistant") "assistant" else "user"
            val safeMode = mode.takeIf { it in listOf("chat", "write", "image", "voice") } ?: "chat"
            val safeText = text.take(20000)

            dao.insertMessage(
                ChatMessageEntity(
                    id = messageId,
                    chatId = chatId,
                    sender = safeSender,
                    text = safeText,
                    mode = safeMode,
                    hasImage = hasImage,
                    createdAtMillis = now
                )
            )
            val previewText = safeText.replace("\n", " ").trim().take(500)
            dao.updateChatOnNewMessage(
                chatId = chatId,
                preview = previewText,
                updatedAtMillis = now
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteChatSession(chatId: String): Result<Unit> {
        return try {
            dao.deleteChatById(chatId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllChats(): Result<Unit> {
        return try {
            dao.deleteAllChats()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

private fun ChatSessionEntity.toModel() = ChatSession(
    id = id,
    title = title,
    lastMessagePreview = lastMessagePreview,
    personality = personality,
    messageCount = messageCount,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

private fun ChatMessageEntity.toModel() = ChatMessage(
    id = id,
    chatId = chatId,
    sender = sender,
    text = text,
    mode = mode,
    hasImage = hasImage,
    createdAtMillis = createdAtMillis
)

private fun AssistantConfigEntity.toModel() = AssistantConfig(
    assistantName = assistantName,
    personalityId = personalityId,
    customUserName = customUserName,
    customRelationship = customRelationship,
    customPersonalityPrompt = customPersonalityPrompt,
    secretPartOneSystemPrompt = secretPartOneSystemPrompt,
    secretPartTwoCustomPrompt = secretPartTwoCustomPrompt,
    language = language,
    responseStyle = responseStyle,
    voiceName = voiceName,
    voiceFilter = voiceFilter,
    voiceModel = voiceModel,
    speechSpeed = speechSpeed,
    voiceVolume = voiceVolume,
    listenOnOpen = listenOnOpen,
    themeMode = themeMode,
    orbStyle = orbStyle,
    homeCharacter = homeCharacter,
    reduceMotion = reduceMotion,
    updatedAtMillis = updatedAtMillis
)
