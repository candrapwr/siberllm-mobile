package id.siberllm.mobile.data

import android.content.Context
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Entity
data class Download(
    val workId: String,
    @Embedded val file: HubFile,
    val state: String = ACTIVE,
    val received: Long = 0,
    val error: String? = null,
    @PrimaryKey val slot: Int = 1
) {
    companion object {
        const val ACTIVE = "active"
        const val PAUSED = "paused"
        const val VERIFYING = "verifying"
        const val READY = "ready"
        const val FAILED = "failed"
    }
}

@Dao
interface Transfers {
    @Query("SELECT * FROM Download LIMIT 1")
    fun observe(): Flow<Download?>

    @Query("SELECT * FROM Download LIMIT 1")
    suspend fun current(): Download?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(download: Download)

    @Query("UPDATE Download SET state = :state, received = :bytes, error = :error WHERE workId = :id AND state IN ('active','verifying')")
    suspend fun update(id: String, state: String, bytes: Long, error: String? = null): Int

    @Query("DELETE FROM Download WHERE workId = :id")
    suspend fun delete(id: String)
}

@Database(entities = [Download::class], version = 1, exportSchema = false)
abstract class TransferDatabase : RoomDatabase() {
    abstract fun transfers(): Transfers

    companion object {
        @Volatile private var instance: TransferDatabase? = null
        fun open(context: Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TransferDatabase::class.java, "transfers.db")
                .build().also { instance = it }
        }
    }
}

class Downloads(private val context: Context) {
    val dao = TransferDatabase.open(context).transfers()
    val part = File(context.filesDir, "hub.gguf.part")
    private val manager = WorkManager.getInstance(context)

    suspend fun start(file: HubFile) = withContext(Dispatchers.IO) {
        check(file.verified && file.size > 0) { "File ini tidak memiliki checksum SHA-256 yang bisa diperiksa." }
        val previous = dao.current()
        check(previous == null || previous.state in listOf(Download.PAUSED, Download.FAILED) && previous.file == file) {
            "Selesaikan atau batalkan unduhan sebelumnya."
        }
        if (previous == null) part.delete()
        check(part.length() <= file.size && file.size - part.length() < context.filesDir.usableSpace) {
            "Ruang penyimpanan kurang. Kosongkan ruang dan coba lagi."
        }
        val task = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        dao.save(Download(task.id.toString(), file, received = part.length()))
        try {
            manager.enqueueUniqueWork("model-download", ExistingWorkPolicy.REPLACE, task).result.get()
        } catch (e: Exception) {
            dao.update(task.id.toString(), Download.FAILED, part.length(), "Unduhan belum dimulai. Coba lagi.")
        }
    }

    suspend fun pause(item: Download) = withContext(Dispatchers.IO) {
        if (dao.update(item.workId, Download.PAUSED, part.length()) == 1) {
            manager.cancelWorkById(UUID.fromString(item.workId)).result.get()
        }
    }

    suspend fun cancel(item: Download) = withContext(Dispatchers.IO) {
        if (dao.current()?.workId == item.workId) {
            pause(item)
            part.delete()
            dao.delete(item.workId)
        }
    }
}
