package id.siberllm.mobile.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity
data class Conversation(
    val title: String,
    val updated: Long = System.currentTimeMillis(),
    @PrimaryKey(autoGenerate = true) val id: Long = 0
)

@Entity(indices = [Index("chatId")])
data class Message(
    val chatId: Long,
    val role: String,
    val content: String,
    val image: String? = null,
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val finishReason: String? = null,
    val reasoning: String? = null,
    @Embedded(prefix = "output_") val outputBudget: OutputBudget? = null
)

data class OutputBudget(val limit: Int, val contextLimited: Boolean)

@Dao
abstract class History {
    @Query("SELECT * FROM Conversation ORDER BY updated DESC, id DESC")
    abstract fun conversations(): Flow<List<Conversation>>

    @Query("SELECT * FROM Message WHERE chatId = :chatId ORDER BY id")
    abstract suspend fun messages(chatId: Long): List<Message>

    @Insert
    protected abstract suspend fun create(chat: Conversation): Long

    @Insert
    abstract suspend fun add(message: Message)

    @Query("UPDATE Conversation SET updated = :time WHERE id = :id")
    protected abstract suspend fun touch(id: Long, time: Long)

    @Query("DELETE FROM Message WHERE chatId = :id")
    protected abstract suspend fun deleteMessages(id: Long)

    @Query("DELETE FROM Conversation WHERE id = :id")
    protected abstract suspend fun deleteConversation(id: Long)

    @Query("SELECT DISTINCT image FROM Message WHERE image IS NOT NULL AND chatId = :id")
    protected abstract suspend fun attachments(id: Long): List<String>

    @Query("SELECT EXISTS (SELECT 1 FROM Message WHERE image = :name)")
    protected abstract suspend fun isAttachmentUsed(name: String): Boolean

    @Transaction
    open suspend fun delete(id: Long): List<String> {
        val images = attachments(id)
        deleteMessages(id)
        deleteConversation(id)
        return images.filterNot { isAttachmentUsed(it) }
    }

    @Transaction
    open suspend fun send(chatId: Long, prompt: String, image: String?): Long {
        val id = if (chatId == 0L) create(Conversation(prompt.take(100))) else chatId
        add(Message(id, "user", prompt, image))
        touch(id, System.currentTimeMillis())
        return id
    }
}

val imageMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Message ADD COLUMN image TEXT")
    }
}

val finishReasonMigration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Message ADD COLUMN finishReason TEXT")
    }
}

val reasoningMigration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Message ADD COLUMN reasoning TEXT")
    }
}

val outputBudgetMigration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Message ADD COLUMN output_limit INTEGER")
        db.execSQL("ALTER TABLE Message ADD COLUMN output_contextLimited INTEGER")
    }
}

@Database(entities = [Conversation::class, Message::class], version = 5, exportSchema = false)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun history(): History
}
