package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class LiaFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeChats(userId: String): Flow<List<ChatSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user changed." }
        val path = "users/$uid/chats"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user changed." }
        require(chatId.isNotBlank()) { "Chat ID must not be blank" }
        val path = "users/$uid/chats/$chatId/messages"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAssistantConfig(userId: String): Flow<AssistantConfig> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user changed." }
        val path = "users/$uid/settings/assistant_config"
        emitAll(
            db.collection("users").document(uid)
                .collection("settings").document("assistant_config")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AssistantConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AssistantConfig(userId = uid)
                    } else {
                        AssistantConfig(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAssistantConfig(config: AssistantConfig): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/settings/assistant_config"
        return try {
            val verifiedUid = requireUserId()
            val docRef = db.collection("users").document(verifiedUid)
                .collection("settings").document("assistant_config")
            val exists = docRef.get().await().exists()

            val safeName = config.assistantName.trim().ifBlank { "Lia" }.take(40)
            val safeSpeed = config.speechSpeed.coerceIn(0.5, 2.0)
            val safeVol = config.voiceVolume.coerceIn(0L, 100L)
            val safePart1 = config.secretPartOneSystemPrompt.take(8000)
            val safePart2 = config.secretPartTwoCustomPrompt.take(8000)
            val safeCustomPersona = config.customPersonalityPrompt.take(4000)
            val safeFilter = config.voiceFilter.takeIf { it in VoiceFilterCatalog.validIds } ?: "natural"

            if (!exists) {
                val createPayload = mapOf(
                    "userId" to verifiedUid,
                    "assistantName" to safeName,
                    "personalityId" to config.personalityId.ifBlank { "normal" }.take(40),
                    "customPersonalityPrompt" to safeCustomPersona,
                    "secretPartOneSystemPrompt" to safePart1,
                    "secretPartTwoCustomPrompt" to safePart2,
                    "language" to config.language.ifBlank { "Auto" }.take(40),
                    "responseStyle" to config.responseStyle.ifBlank { "Balanced" }.take(30),
                    "voiceName" to config.voiceName.ifBlank { "Kore" }.take(40),
                    "voiceFilter" to safeFilter,
                    "voiceModel" to config.voiceModel.ifBlank { "Gemini 4 Hydrogen" }.take(50),
                    "speechSpeed" to safeSpeed,
                    "voiceVolume" to safeVol,
                    "listenOnOpen" to config.listenOnOpen,
                    "themeMode" to config.themeMode.takeIf { it in listOf("Dark", "Light", "System") }.orEmpty().ifBlank { "Dark" },
                    "orbStyle" to config.orbStyle.takeIf { it in listOf("Classic", "Nebula", "Aurora") }.orEmpty().ifBlank { "Classic" },
                    "homeCharacter" to config.homeCharacter.takeIf { it in listOf("original", "headphones", "saree") }.orEmpty().ifBlank { "original" },
                    "reduceMotion" to config.reduceMotion,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "assistantName" to safeName,
                    "personalityId" to config.personalityId.ifBlank { "normal" }.take(40),
                    "customPersonalityPrompt" to safeCustomPersona,
                    "secretPartOneSystemPrompt" to safePart1,
                    "secretPartTwoCustomPrompt" to safePart2,
                    "language" to config.language.ifBlank { "Auto" }.take(40),
                    "responseStyle" to config.responseStyle.ifBlank { "Balanced" }.take(30),
                    "voiceName" to config.voiceName.ifBlank { "Kore" }.take(40),
                    "voiceFilter" to safeFilter,
                    "voiceModel" to config.voiceModel.ifBlank { "Gemini 4 Hydrogen" }.take(50),
                    "speechSpeed" to safeSpeed,
                    "voiceVolume" to safeVol,
                    "listenOnOpen" to config.listenOnOpen,
                    "themeMode" to config.themeMode.takeIf { it in listOf("Dark", "Light", "System") }.orEmpty().ifBlank { "Dark" },
                    "orbStyle" to config.orbStyle.takeIf { it in listOf("Classic", "Nebula", "Aurora") }.orEmpty().ifBlank { "Classic" },
                    "homeCharacter" to config.homeCharacter.takeIf { it in listOf("original", "headphones", "saree") }.orEmpty().ifBlank { "original" },
                    "reduceMotion" to config.reduceMotion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createChatSession(
        title: String,
        personalityId: String,
        preview: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid
        val chatId = "chat_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "users/${uid ?: "unauthenticated"}/chats/$chatId"
        return try {
            val verifiedUid = requireUserId()
            val safeTitle = title.trim().ifBlank { "New Conversation" }.take(120)
            val payload = mapOf(
                "userId" to verifiedUid,
                "title" to safeTitle,
                "lastMessagePreview" to preview.take(500),
                "personality" to personalityId.ifBlank { "normal" }.take(60),
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(verifiedUid)
                .collection("chats").document(chatId)
                .set(payload)
                .await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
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
        val uid = auth.currentUser?.uid
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "users/${uid ?: "unauthenticated"}/chats/$chatId/messages/$messageId"
        return try {
            val verifiedUid = requireUserId()
            require(chatId.isNotBlank()) { "Chat ID cannot be blank" }
            val safeSender = if (sender == "assistant") "assistant" else "user"
            val safeMode = mode.takeIf { it in listOf("chat", "write", "image", "voice") } ?: "chat"
            val safeText = text.take(20000)

            val chatRef = db.collection("users").document(verifiedUid)
                .collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document(messageId)

            val msgPayload = mapOf(
                "userId" to verifiedUid,
                "sender" to safeSender,
                "text" to safeText,
                "mode" to safeMode,
                "hasImage" to hasImage,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(msgPayload).await()

            val previewText = safeText.replace("\n", " ").trim().take(500)
            chatRef.update(
                mapOf(
                    "lastMessagePreview" to previewText,
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatSession(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/chats/$chatId"
        return try {
            val verifiedUid = requireUserId()
            val chatRef = db.collection("users").document(verifiedUid)
                .collection("chats").document(chatId)
            val messages = chatRef.collection("messages").get().await()
            for (doc in messages.documents) {
                doc.reference.delete().await()
            }
            chatRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllChats(): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/chats"
        return try {
            val verifiedUid = requireUserId()
            val chats = db.collection("users").document(verifiedUid).collection("chats").get().await()
            for (chatDoc in chats.documents) {
                val messages = chatDoc.reference.collection("messages").get().await()
                for (msgDoc in messages.documents) {
                    msgDoc.reference.delete().await()
                }
                chatDoc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
