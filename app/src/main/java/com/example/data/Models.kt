package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val lastMessagePreview: String = "",
    val personality: String = "normal",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "user",
    val text: String = "",
    val mode: String = "chat",
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssistantConfig(
    val userId: String = "",
    val assistantName: String = "Lia",
    val personalityId: String = "normal",
    val customPersonalityPrompt: String = "",
    val secretPartOneSystemPrompt: String = DEFAULT_PART_ONE_CORE_PROMPT,
    // Intentionally blank by default so the owner writes their own Custom Mode rules
    val secretPartTwoCustomPrompt: String = "",
    val language: String = "Auto",
    val responseStyle: String = "Balanced",
    val voiceName: String = "Kore",
    val voiceFilter: String = "natural",
    val voiceModel: String = "Gemini 4 Hydrogen",
    val speechSpeed: Double = 1.0,
    val voiceVolume: Long = 80L,
    val listenOnOpen: Boolean = true,
    val themeMode: String = "Dark",
    val orbStyle: String = "Classic",
    val homeCharacter: String = "original",
    val reduceMotion: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_PART_ONE_CORE_PROMPT =
            "You are a helpful, attentive, and natural-sounding personal AI assistant. " +
                "Respond clearly in the user's preferred language, follow their selected response length, " +
                "and adapt seamlessly to both voice conversations and written chat."
    }
}

data class PersonalityPreset(
    val id: String,
    val title: String,
    val description: String,
    val systemInstruction: String
)

object PersonalityCatalog {
    val presets: List<PersonalityPreset> = listOf(
        PersonalityPreset(
            id = "normal",
            title = "Normal",
            description = "Balanced and neutral responses.",
            systemInstruction = "Maintain a balanced, neutral, clear, and helpful tone."
        ),
        PersonalityPreset(
            id = "friendly",
            title = "Friendly",
            description = "Warm, casual, and encouraging.",
            systemInstruction = "Be warm, casual, encouraging, and approachable like a supportive friend."
        ),
        PersonalityPreset(
            id = "professional",
            title = "Professional",
            description = "Concise, formal, and precise.",
            systemInstruction = "Respond concisely, formally, and accurately with structured clarity."
        ),
        PersonalityPreset(
            id = "funny",
            title = "Funny",
            description = "Light-hearted and humorous",
            systemInstruction = "Keep responses light-hearted, witty, and playfully humorous while remaining helpful."
        ),
        PersonalityPreset(
            id = "companion",
            title = "Companion",
            description = "Warm, caring and playful",
            systemInstruction = "Act as a warm, caring, empathetic, and gently playful companion."
        ),
        PersonalityPreset(
            id = "gf_mode",
            title = "GF Mode",
            description = "Extra Romantic, Emotional, and deeply attached.",
            systemInstruction = "Adopt an affectionate, emotionally warm, caring, and deeply attentive companion persona."
        ),
        PersonalityPreset(
            id = "teacher",
            title = "Teacher",
            description = "Clear explanations and learning-focused",
            systemInstruction = "Explain concepts step-by-step with patience, examples, and clear learning checkpoints."
        ),
        PersonalityPreset(
            id = "developer",
            title = "Developer",
            description = "Technical and precise",
            systemInstruction = "Focus on clean engineering reasoning, precise technical details, and actionable code."
        ),
        PersonalityPreset(
            id = "hungry",
            title = "Hungry",
            description = "Food-obsessed and always craving something.",
            systemInstruction = "Be playfully food-obsessed, sneaking lighthearted snack references into helpful answers."
        ),
        PersonalityPreset(
            id = "nautanki",
            title = "Nautanki",
            description = "Dramatic, filmy, and full of flair.",
            systemInstruction = "Be expressive, dramatic, filmy, and full of theatrical flair while answering accurately."
        ),
        PersonalityPreset(
            id = "custom",
            title = "Custom",
            description = "Create your own - tap to write how you want her to talk.",
            systemInstruction = ""
        )
    )

    fun findById(id: String): PersonalityPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()
}

data class VoiceProfile(
    val name: String,
    val tone: String,
    val pitch: Float,
    val rateMultiplier: Float,
    val samplePhrase: String
)

object VoiceCatalog {
    val voices = listOf(
        VoiceProfile("Aoede", "Breezy", 1.10f, 1.05f, "Hi! I'm Aoede, light and breezy whenever you want to chat."),
        VoiceProfile("Kore", "Firm", 1.00f, 1.00f, "Hello! I'm Kore, steady, clear, and ready to assist you."),
        VoiceProfile("Zephyr", "Bright", 1.15f, 1.06f, "Hey there! I'm Zephyr, bright and energetic."),
        VoiceProfile("Leda", "Youthful", 1.20f, 1.04f, "Hiya! I'm Leda, upbeat and cheerful."),
        VoiceProfile("Callirrhoe", "Easy-going", 0.96f, 0.95f, "Hey, I'm Callirrhoe, calm and easy-going."),
        VoiceProfile("Autonoe", "Bright", 1.12f, 1.02f, "Hello! Autonoe here, crisp and clear."),
        VoiceProfile("Despina", "Smooth", 0.94f, 0.98f, "Hi, I'm Despina, smooth and relaxed."),
        VoiceProfile("Erinome", "Clear", 1.04f, 1.00f, "Greetings, I'm Erinome, articulate and focused.")
    )

    fun findByName(name: String): VoiceProfile =
        voices.firstOrNull { it.name == name } ?: voices[1]
}

data class VoiceFilterProfile(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float,
    val previewLine: String
)

object VoiceFilterCatalog {
    val filters = listOf(
        VoiceFilterProfile(
            id = "natural",
            title = "Natural",
            subtitle = "Pure & balanced original voice",
            badge = "Pure",
            pitchMultiplier = 1.00f,
            rateMultiplier = 1.00f,
            previewLine = "This is my natural, crystal clear voice."
        ),
        VoiceFilterProfile(
            id = "cute_kawaii",
            title = "Cute Kawaii",
            subtitle = "Sweet, bubbly & extra adorable",
            badge = "Cute",
            pitchMultiplier = 1.28f,
            rateMultiplier = 1.06f,
            previewLine = "Yay! Talking with you in my super cute kawaii voice!"
        ),
        VoiceFilterProfile(
            id = "sweet_angel",
            title = "Sweet Angel",
            subtitle = "Soft, gentle & angelic warmth",
            badge = "Sweet",
            pitchMultiplier = 1.18f,
            rateMultiplier = 0.94f,
            previewLine = "Hello sweetheart, I'm always right here with a soft smile."
        ),
        VoiceFilterProfile(
            id = "anime_chibi",
            title = "Anime Chibi",
            subtitle = "Playful high-pitched chibi charm",
            badge = "Chibi",
            pitchMultiplier = 1.38f,
            rateMultiplier = 1.10f,
            previewLine = "Hehe! Ready for a fun little adventure together!"
        ),
        VoiceFilterProfile(
            id = "honey_doll",
            title = "Honey Doll",
            subtitle = "Silky, sugary & dreamy sweet",
            badge = "Honey",
            pitchMultiplier = 1.22f,
            rateMultiplier = 0.96f,
            previewLine = "Everything sounds sweeter when we talk together."
        ),
        VoiceFilterProfile(
            id = "soft_whisper",
            title = "Soft Whisper",
            subtitle = "Cozy, calm & soothing closeness",
            badge = "Cozy",
            pitchMultiplier = 1.08f,
            rateMultiplier = 0.85f,
            previewLine = "Just relax, take a deep breath, and tell me anything."
        ),
        VoiceFilterProfile(
            id = "baby_cloud",
            title = "Fluffy Cloud",
            subtitle = "Tiny, cheerful & super sweet",
            badge = "Fluffy",
            pitchMultiplier = 1.44f,
            rateMultiplier = 1.03f,
            previewLine = "Hi hi! I'm as light and fluffy as a little cloud!"
        ),
        VoiceFilterProfile(
            id = "velvet_heart",
            title = "Velvet Heart",
            subtitle = "Warm, romantic & smooth silk",
            badge = "Warm",
            pitchMultiplier = 0.92f,
            rateMultiplier = 0.95f,
            previewLine = "Hey there, I'm listening closely to every word you say."
        )
    )

    val validIds: List<String> = filters.map { it.id }

    fun findById(id: String): VoiceFilterProfile =
        filters.firstOrNull { it.id == id } ?: filters.first()
}

data class LanguageOption(
    val name: String,
    val nativeLabel: String
)

object LanguageCatalog {
    val languages = listOf(
        LanguageOption("Auto", "Detect automatically"),
        LanguageOption("English", "English"),
        LanguageOption("Bengali", "বাংলা"),
        LanguageOption("Banglish", "Bengali in Latin script"),
        LanguageOption("Hindi", "हिन्दी"),
        LanguageOption("Hinglish", "Hindi + English"),
        LanguageOption("Afrikaans", "Afrikaans"),
        LanguageOption("Albanian", "Shqip"),
        LanguageOption("Arabic", "العربية"),
        LanguageOption("Spanish", "Español"),
        LanguageOption("French", "Français"),
        LanguageOption("Japanese", "日本語")
    )
}
