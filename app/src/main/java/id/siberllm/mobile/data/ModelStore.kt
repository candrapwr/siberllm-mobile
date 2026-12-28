package id.siberllm.mobile.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import id.siberllm.mobile.*
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.util.UUID

data class ModelInfo(val name: String, val size: Long, val need: Long, val free: Long, val fit: Fit, val maxContext: Int, val supportsVision: Boolean, val projectorSize: Long)
data class Progress(val done: Long, val total: Long)
data class LocalModel(val id: String, val name: String, val size: Long)

class ModelStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val part = File(context.filesDir, "model.gguf.part")
    private val library = File(context.filesDir, "models")
    val activeId: String get() = prefs.getString("activeModel", null) ?: LEGACY
    val file: File get() = modelFile(activeId)
    val projector: File get() = projectorFile(activeId)

    private fun folder(id: String) = if (id == LEGACY) context.filesDir else File(library, id)
    private fun modelFile(id: String) = File(folder(id), "model.gguf")
    private fun projectorFile(id: String) = File(folder(id), "mmproj.gguf")
    private fun modelName(id: String): String {
        return if (id == LEGACY) prefs.getString("name", null) ?: "Model GGUF"
        else File(folder(id), "name.txt").readText()
    }

    fun list(): List<LocalModel> {
        val ids = library.listFiles().orEmpty().filter { it.isDirectory }.map { it.name }
        return (listOf(LEGACY) + ids).mapNotNull { id ->
            val file = modelFile(id)
            if (file.isFile) LocalModel(id, modelName(id), file.length()) else null
        }.sortedWith(compareBy<LocalModel> { it.id != activeId }.thenBy { it.name })
    }

    fun select(id: String, nCtx: Int): ModelInfo {
        val candidate = modelFile(id)
        check(candidate.isFile) { "Model lokal tidak ditemukan." }
        val info = inspect(nCtx, candidate, modelName(id), projectorFile(id).takeIf { it.isFile })
        requireFit(info)
        prefs.edit().putString("activeModel", id).apply()
        return info
    }

    fun inspect(nCtx: Int, source: File = file, name: String = modelName(activeId),
                vision: File? = projector.takeIf { it.exists() }): ModelInfo {
        val free = ramForModel(context)
        val estimate = try {
            modelFit(source, nCtx, free, vision)
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IOException("File GGUF rusak atau tidak didukung. Pilih file GGUF lain.", e)
        }
        return ModelInfo(name, source.length(), estimate.need, free, estimate.fit, estimate.maxContext, estimate.imageDimension != null, vision?.length() ?: 0L)
    }

    fun add(source: File, nCtx: Int, name: String): ModelInfo {
        val info = inspect(nCtx, source, name, null)
        requireFit(info)
        val id = UUID.randomUUID().toString()
        val destination = folder(id)
        check(destination.mkdirs()) { "Gagal membuat folder model." }
        try {
            File(destination, "name.txt").writeText(name)
            check(source.renameTo(modelFile(id))) { "Gagal menyimpan model. Periksa ruang penyimpanan." }
        } catch (e: Exception) {
            destination.deleteRecursively()
            throw e
        }
        prefs.edit().putString("activeModel", id).apply()
        return info
    }

    private fun requireFit(info: ModelInfo) {
        check(info.fit != Fit.NO) { "RAM kurang. Pilih model yang lebih kecil atau kurangi panjang konteks." }
    }

    suspend fun import(uri: Uri, nCtx: Int, isProjector: Boolean, progress: (Progress) -> Unit): ModelInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var name = "Model GGUF"
        var total = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst()) {
                if (!it.isNull(0)) name = it.getString(0).removeSuffix(".gguf")
                if (!it.isNull(1)) total = it.getLong(1)
            }
        }
        part.delete()
        check(total < context.filesDir.usableSpace) { "Ruang penyimpanan kurang. Kosongkan ruang dan coba lagi." }
        if (total > 0) {
            check(total + 300L * 1024 * 1024 <= ramForModel(context)) {
                "RAM kurang untuk model ini. Pilih file GGUF yang lebih kecil."
            }
        }
        try {
            val input = resolver.openInputStream(uri) ?: error("File tidak bisa dibuka. Pilih ulang file.")
            input.use { stream ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(1024 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val count = stream.read(buffer)
                        if (count < 0) break
                        out.write(buffer, 0, count)
                        done += count
                        progress(Progress(done, total))
                    }
                    check(total < 0 || done == total) { "File tidak lengkap. Pilih ulang file." }
                }
            }
            if (isProjector) {
                val info = inspect(nCtx, vision = part)
                requireFit(info)
                check(part.renameTo(projector)) { "Gagal menyimpan proyektor. Periksa ruang penyimpanan." }
                info
            } else add(part, nCtx, name)
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val LEGACY = "legacy"
    }
}
