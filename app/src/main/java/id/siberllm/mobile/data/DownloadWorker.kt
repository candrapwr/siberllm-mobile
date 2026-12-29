package id.siberllm.mobile.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.*
import id.siberllm.mobile.readGguf
import kotlinx.coroutines.*
import okhttp3.Call
import java.io.*
import java.security.MessageDigest

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val downloads = Downloads(context)
    private val dao = downloads.dao
    private val part = downloads.part
    private val key = id.toString()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val item = dao.current()?.takeIf { it.workId == key }
            ?: return@withContext Result.success()
        if (item.state == Download.READY) {
            downloads.finishReady(key)
            return@withContext Result.success()
        }
        if (item.state !in listOf(Download.ACTIVE, Download.VERIFYING)) return@withContext Result.success()
        try {
            setForeground(notification(item.file.name))
            if (part.length() < item.file.size) transfer(item.file)
            if (dao.update(key, Download.VERIFYING, part.length()) == 0) return@withContext Result.success()
            verify(item.file)
            if (dao.update(key, Download.READY, part.length()) == 1) downloads.finishReady(key)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ensureActive()
            if (e is IOException && runAttemptCount < 2) return@withContext Result.retry()
            val message = if (e is IllegalStateException) e.message else "Unduhan terputus. Periksa jaringan dan coba lagi."
            dao.update(key, Download.FAILED, part.length(), message)
            Result.failure()
        }
    }

    private suspend fun transfer(file: HubFile) = coroutineScope {
        val offset = part.length()
        val request = Hub(applicationContext).download(file, offset)
        val cancelRequest = launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() } finally { request.cancel() }
        }
        try {
            copyResponse(request, file, offset)
        } finally {
            cancelRequest.cancel()
        }
    }

    private suspend fun copyResponse(request: Call, file: HubFile, offset: Long) {
        request.execute().use { response ->
            requireSuccess(response)
            val append = offset > 0 && response.code == 206
            if (append) {
                check(response.header("Content-Range") == "bytes $offset-${file.size - 1}/${file.size}") {
                    "Rentang file berubah. Batalkan unduhan dan pilih ulang file."
                }
            } else check(response.code == 200) { "Respons unduhan tidak lengkap. Coba lagi." }
            var bytes = if (append) offset else 0L
            var last = bytes
            val buffer = ByteArray(128 * 1024)
            FileOutputStream(part, append).use { output ->
                val input = response.body!!.byteStream()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val length = input.read(buffer)
                    if (length < 0) break
                    currentCoroutineContext().ensureActive()
                    check(bytes + length <= file.size) { "Ukuran file melebihi metadata. Batalkan unduhan." }
                    output.write(buffer, 0, length)
                    bytes += length
                    if (bytes - last >= 1024 * 1024) {
                        if (dao.update(key, Download.ACTIVE, bytes) == 0) throw CancellationException()
                        last = bytes
                    }
                }
            }
            if (bytes != file.size) throw EOFException()
        }
    }

    private suspend fun verify(file: HubFile) {
        val hash = MessageDigest.getInstance("SHA-256")
        part.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val length = input.read(buffer)
                if (length < 0) break
                hash.update(buffer, 0, length)
            }
        }
        val digest = hash.digest().joinToString("") { "%02x".format(it) }
        if (part.length() != file.size || !digest.equals(file.checksum, true)) {
            part.delete()
            error("Ukuran atau checksum tidak cocok. Unduh ulang file.")
        }
        check(runCatching { readGguf(part)["general.architecture"] != null }.getOrDefault(false)) {
            "File GGUF tidak didukung. Pilih model lain."
        }
    }

    private fun notification(name: String): ForegroundInfo {
        val channel = "model_downloads"
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Unduhan model", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = NotificationCompat.Builder(applicationContext, channel)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Mengunduh model").setContentText(name)
            .setOngoing(true).setOnlyAlertOnce(true).setProgress(0, 0, true).build()
        return ForegroundInfo(41, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }
}
