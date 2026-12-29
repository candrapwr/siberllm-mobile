package id.siberllm.mobile.data

import android.content.Context
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
        const val SAVED = "saved"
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

    @Query("UPDATE Download SET state = :state, error = :error WHERE workId = :id AND state = 'ready'")
    suspend fun updateReady(id: String, state: String, error: String? = null)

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

    suspend fun start(file: HubFile) = change {
        check(file.verified && file.size > 0) { "File ini tidak memiliki checksum SHA-256 yang bisa diperiksa." }
        check(ModelStore(context).list().none { it.matches(file) }) { "File sudah tersimpan di Model lokal." }
        val previous = dao.current()
        val fresh = previous == null || previous.state == Download.SAVED
        check(fresh || previous.state in listOf(Download.PAUSED, Download.FAILED) && previous.file == file) {
            "Selesaikan atau batalkan unduhan sebelumnya."
        }
        if (fresh && part.exists()) check(part.delete()) { "File unduhan sebelumnya tidak bisa dibersihkan." }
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

    suspend fun pause(item: Download) = change { pauseTransfer(item) }

    private suspend fun pauseTransfer(item: Download) {
        if (dao.update(item.workId, Download.PAUSED, part.length()) == 1) {
            manager.cancelWorkById(UUID.fromString(item.workId)).result.get()
        }
    }

    suspend fun cancel(item: Download) = change {
        val current = dao.current()
        if (current?.workId == item.workId && current.state != Download.SAVED) {
            pauseTransfer(item)
            check(!part.exists() || part.delete()) { "File unduhan tidak bisa dihapus. Coba lagi." }
            dao.delete(item.workId)
        }
    }

    suspend fun finishReady(id: String) = change {
        val item = dao.current()
        if (item?.workId != id || item.state != Download.READY) return@change
        try {
            ModelStore(context).saveDownload(part, item)
            dao.updateReady(id, Download.SAVED)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            dao.updateReady(id, Download.READY, (e as? IllegalStateException)?.message
                ?: "Model belum bisa disimpan. Periksa penyimpanan dan coba lagi.")
        }
    }

    private suspend fun <T> change(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutations.withLock { block() } }

    private companion object {
        val mutations = Mutex()
    }
}
