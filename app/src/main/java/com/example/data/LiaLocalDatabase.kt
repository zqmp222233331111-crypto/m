package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val lastMessagePreview: String,
    val personality: String,
    val messageCount: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["chatId"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val sender: String,
    val text: String,
    val mode: String,
    val hasImage: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "assistant_config")
data class AssistantConfigEntity(
    @PrimaryKey val id: Int = 1,
    val assistantName: String,
    val personalityId: String,
    val customUserName: String,
    val customRelationship: String,
    val customPersonalityPrompt: String,
    val secretPartOneSystemPrompt: String,
    val secretPartTwoCustomPrompt: String,
    val language: String,
    val responseStyle: String,
    val voiceName: String,
    val voiceFilter: String,
    val voiceModel: String,
    val speechSpeed: Double,
    val voiceVolume: Long,
    val listenOnOpen: Boolean,
    val themeMode: String,
    val orbStyle: String,
    val homeCharacter: String,
    val reduceMotion: Boolean,
    val updatedAtMillis: Long
)

@Dao
interface LiaDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAtMillis DESC")
    fun observeChats(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_messages WHERE chatId = :chatId ORDER BY createdAtMillis ASC")
    fun observeMessages(chatId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM assistant_config WHERE id = 1")
    fun observeAssistantConfig(): Flow<AssistantConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssistantConfig(config: AssistantConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatSession(session: ChatSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query(
        "UPDATE chat_sessions SET lastMessagePreview = :preview, " +
            "messageCount = messageCount + 1, updatedAtMillis = :updatedAtMillis WHERE id = :chatId"
    )
    suspend fun updateChatOnNewMessage(chatId: String, preview: String, updatedAtMillis: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :chatId")
    suspend fun deleteChatById(chatId: String)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllChats()
}

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        AssistantConfigEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LiaDatabase : RoomDatabase() {
    abstract fun liaDao(): LiaDao

    companion object {
        @Volatile
        private var instance: LiaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE assistant_config ADD COLUMN customUserName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE assistant_config ADD COLUMN customRelationship TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): LiaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiaDatabase::class.java,
                    "lia_local_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
