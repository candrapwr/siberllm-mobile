package id.siberllm.mobile.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import id.siberllm.mobile.*
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

data class ModelInfo(val name: String, val size: Long, val need: Long, val free: Long, val fit: Fit, val maxContext: Int, val supportsVision: Boolean, val projectorSize: Long)
data class Progress(val done: Long, val total: Long)
data class LocalModel(val id: String, val name: String, val size: Long, val checksum: String? = null) {
    fun matches(file: HubFile): Boolean = size == file.size && file.verified &&
        checksum.equals(file.checksum, ignoreCase = true)

    fun hasSameNameAndSize(file: HubFile): Boolean = checksum == null && size == file.size &&
        name.equals(file.name.substringBeforeLast('.'), ignoreCase = true)
}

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
    private fun checksumFile(id: String) = File(folder(id), if (id == LEGACY) "legacy-sha256.txt" else "sha256.txt")
    private fun modelName(id: String): String {
        return if (id == LEGACY) prefs.getString("name", null) ?: "Model GGUF"
        else File(folder(id), "name.txt").readText()
    }

    fun list(): List<LocalModel> = synchronized(libraryLock) {
        val ids = library.listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }.map { it.name }
        (listOf(LEGACY) + ids).mapNotNull { id ->
            val file = modelFile(id)
            if (file.isFile) {
                val checksum = checksumFile(id).takeIf { it.isFile }?.readText()
                    ?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }
                LocalModel(id, modelName(id), file.length(), checksum)
            } else null
        }.sortedWith(compareBy<LocalModel> { it.id != activeId }.thenBy { it.name })
    }

    suspend fun indexChecksums(sizes: Set<Long>) = withContext(Dispatchers.IO) {
        val buffer = ByteArray(256 * 1024)
        for (model in list().filter { it.checksum == null && it.size in sizes }) {
            val source = modelFile(model.id)
            val modified = source.lastModified()
            try {
                val hash = MessageDigest.getInstance("SHA-256")
                source.inputStream().use { input ->
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        hash.update(buffer, 0, count)
                    }
                }
                val checksum = hash.digest().joinToString("") { "%02x".format(it) }
                synchronized(libraryLock) {
                    if (source.isFile && source.length() == model.size && source.lastModified() == modified) {
                        checksumFile(model.id).writeText(checksum)
                    }
                }
            } catch (_: IOException) {
                // The local file may have been removed while it was being indexed.
            }
        }
    }

    fun select(id: String, nCtx: Int): ModelInfo {
        val candidate = modelFile(id)
        check(candidate.isFile) { "Model lokal tidak ditemukan." }
        val info = inspect(nCtx, candidate, modelName(id), projectorFile(id).takeIf { it.isFile })
        requireFit(info)
        prefs.edit().putString("activeModel", id).apply()
        return info
    }

    fun inspect(nCtx: Int, source: File = file, name: String? = null,
                vision: File? = projector.takeIf { it.exists() }): ModelInfo {
        check(source.isFile) { "Pilih model lokal terlebih dahulu." }
        val free = ramForModel(context)
        val estimate = try {
            modelFit(source, nCtx, free, vision)
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IOException("File GGUF rusak atau tidak didukung. Pilih file GGUF lain.", e)
        }
        return ModelInfo(name ?: modelName(activeId), source.length(), estimate.need, free, estimate.fit, estimate.maxContext,
            estimate.imageDimension != null, vision?.length() ?: 0L)
    }

    private fun add(source: File, nCtx: Int, name: String, checksum: String): ModelInfo {
        val info = inspect(nCtx, source, name, null)
        requireFit(info)
        val id = UUID.randomUUID().toString()
        save(source, id, name, checksum)
        prefs.edit().putString("activeModel", id).apply()
        return info
    }

    fun saveDownload(source: File, item: Download) {
        val file = item.file
        val stored = modelFile(item.workId)
        if (stored.isFile && stored.length() == file.size) return
        check(source.isFile && source.length() == file.size) { "File unduhan tidak lengkap. Batalkan dan unduh ulang." }
        save(source, item.workId, file.name.substringBeforeLast('.'), file.checksum)
    }

    private fun save(source: File, id: String, name: String, checksum: String) = synchronized(libraryLock) {
        val destination = folder(id)
        check(destination.isDirectory || destination.mkdirs()) { "Gagal membuat folder model." }
        try {
            File(destination, "name.txt").writeText(name)
            checksumFile(id).writeText(checksum)
            check(source.renameTo(modelFile(id))) { "Gagal menyimpan model. Periksa ruang penyimpanan." }
        } catch (e: Exception) {
            if (!modelFile(id).isFile) destination.deleteRecursively()
            throw e
        }
    }

    fun delete(id: String) = synchronized(libraryLock) {
        val model = modelFile(id)
        if (model.isFile) {
            val original = if (id == LEGACY) model else folder(id)
            val trash = File(context.filesDir, ".deleted-${UUID.randomUUID()}")
            check(original.renameTo(trash)) { "Model tidak bisa dihapus. Coba lagi." }
            trash.deleteRecursively()
            if (id == LEGACY) {
                projectorFile(id).delete()
                checksumFile(id).delete()
                prefs.edit().remove("name").apply()
            }
        }
        if (id == activeId) prefs.edit().putString("activeModel", NONE).apply()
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
        val hash = MessageDigest.getInstance("SHA-256")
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
                        if (!isProjector) hash.update(buffer, 0, count)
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
            } else add(part, nCtx, name, hash.digest().joinToString("") { "%02x".format(it) })
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val LEGACY = "legacy"
        const val NONE = ".none"
        val libraryLock = Any()
    }
}
