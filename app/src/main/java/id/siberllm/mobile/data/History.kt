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
    val finishReason: String? = null
)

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

@Database(entities = [Conversation::class, Message::class], version = 3, exportSchema = false)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun history(): History
}
