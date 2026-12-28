package id.siberllm.mobile

import android.app.Application
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.Context
import android.os.IBinder
import id.siberllm.mobile.server.*
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import id.siberllm.mobile.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

enum class Page { CHAT, HISTORY, MODEL, SETTINGS, ADVANCED, SEARCH, FILES, SERVER }
enum class Theme { SYSTEM, LIGHT, DARK }

data class Reply(val text: String = "", val speed: Double = 0.0)

class ChatViewModel(private val app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Application.MODE_PRIVATE)
    private val database = Room.databaseBuilder(app, ChatDatabase::class.java, "chat.db")
        .addMigrations(imageMigration, finishReasonMigration).build()
    private val history = database.history()
    var service by mutableStateOf<ModelService?>(null)
        private set
    private val server get() = checkNotNull(service?.engine) { "Layanan sedang disiapkan. Coba lagi." }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = (binder as ModelService.Connection).service
        }
        override fun onServiceDisconnected(name: ComponentName) { service = null }
    }

    fun startServer(mode: Access) {
        if (busy || model == null || service == null) return
        val intent = Intent(app, ModelService::class.java)
            .putExtra("mode", mode.name)
            .putExtra("threads", threads)
            .putExtra("context", contextSize)
        try {
            app.startForegroundService(intent)
        } catch (e: RuntimeException) {
            error = "Server tidak bisa dimulai. Buka aplikasi dan coba lagi."
        }
    }

    private fun canChangeModel(): Boolean {
        val status = service?.state?.value ?: return false
        if (!status.running && !status.starting && !status.stopping) return true
        error = "Hentikan server di tab Server sebelum mengubah model atau pengaturan."
        return false
    }
    private val store = ModelStore(app)
    val conversations = history.conversations()
    val reply = MutableStateFlow(Reply())
    val cores = Runtime.getRuntime().availableProcessors()
    var threads by mutableIntStateOf(prefs.getInt("threads", minOf(4, cores)).coerceIn(1, cores))
        private set
    var contextSize by mutableIntStateOf(prefs.getInt("context", 2048).coerceAtLeast(1))
        private set
    var theme by mutableStateOf(Theme.entries[prefs.getInt("theme", 0)])
        private set
    var page by mutableStateOf(Page.CHAT)
        private set
    var model by mutableStateOf<ModelInfo?>(null)
        private set
    var localModels by mutableStateOf(emptyList<LocalModel>())
        private set
    var activeModelId by mutableStateOf(store.activeId)
        private set
    var messages by mutableStateOf(emptyList<Message>())
        private set
    var draft by mutableStateOf("")
    var photo by mutableStateOf<java.io.File?>(null)
        private set

    fun attach(uri: Uri) {
        if (busy || (model?.projectorSize ?: 0L) == 0L) return
        runTask {
            val newPhoto = withContext(Dispatchers.IO) { savePhoto(app, uri) }
            removePhoto()
            photo = newPhoto
        }
    }

    fun removePhoto() {
        val pending = photo ?: return
        photo = null
        viewModelScope.launch(Dispatchers.IO) { pending.delete() }
    }
    var error by mutableStateOf<String?>(null)
        private set
    var progress by mutableStateOf<Progress?>(null)
        private set
    var busy by mutableStateOf(true)
        private set
    var answering by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var interrupted by mutableStateOf(prefs.getBoolean("loading", false))
        private set
    var temperature by mutableStateOf<Int?>(null)
        private set
    private var chatId = prefs.getLong("chat", 0)
    private var generation: Job? = null
    private var stopping = false

    fun dismissError() {
        error = null
    }

    init {
        app.bindService(Intent(app, ModelService::class.java), connection, Context.BIND_AUTO_CREATE)
        runTask {
            messages = history.messages(chatId)
            refreshModel()
        }
        viewModelScope.launch {
            while (isActive) {
                val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                temperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                    ?.takeIf { it in 1..1000 }?.div(10)
                delay(10_000)
            }
        }
    }

    private fun runTask(block: suspend () -> Unit): Job {
        busy = true
        error = null
        return viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = when (e) {
                    is java.io.IOException -> e.message?.takeIf { it.startsWith("File GGUF") }
                        ?: "Operasi terputus. Periksa ruang penyimpanan atau coba lagi."
                    is IllegalStateException -> e.message
                    else -> "Terjadi kesalahan. Coba lagi atau pilih model lain."
                }
            } finally {
                busy = false
                progress = null
                answering = false
                loading = false
            }
        }
    }

    private suspend fun refreshModel() {
        refreshLibrary()
        val info = withContext(Dispatchers.IO) {
            if (store.file.exists()) store.inspect(contextSize) else null
        }
        applyModel(info)
    }

    private suspend fun refreshLibrary() {
        localModels = withContext(Dispatchers.IO) { store.list() }
        activeModelId = store.activeId
    }

    private fun applyModel(info: ModelInfo?) {
        model = info
        if (info != null && contextSize > info.maxContext) {
            contextSize = info.maxContext
            prefs.edit().putInt("context", contextSize).apply()
        }
    }

    fun navigate(target: Page) {
        if (busy && target != Page.CHAT) return
        page = target
        if (target == Page.MODEL) runTask { refreshModel() }
    }

    fun select(id: Long) {
        if (busy) return
        runTask {
            messages = history.messages(id)
            chatId = id
            prefs.edit().putLong("chat", id).apply()
            draft = ""
            removePhoto()
            page = Page.CHAT
        }
    }

    fun import(uri: Uri, isProjector: Boolean = false) {
        if (busy || !canChangeModel()) return
        page = Page.MODEL
        progress = Progress(0, -1)
        runTask {
            withContext(Dispatchers.IO) { server.stop() }
            reply.value = Reply()
            applyModel(store.import(uri, contextSize, isProjector) { progress = it })
            refreshLibrary()
            removePhoto()
            interrupted = false
            prefs.edit().remove("loading").apply()
            page = Page.CHAT
        }
    }

    fun activate(download: Download) {
        if (busy || download.state != Download.READY || !canChangeModel()) return
        runTask {
            val info = withContext(Dispatchers.IO) {
                val downloads = Downloads(app)
                check(downloads.dao.current() == download && downloads.part.length() == download.file.size) {
                    "File unduhan tidak ditemukan. Unduh ulang model."
                }
                server.stop()
                val candidate = store.add(downloads.part, contextSize, download.file.name.removeSuffix(".gguf"))
                downloads.dao.delete(download.workId)
                candidate
            }
            applyModel(info)
            completeSelection()
        }
    }

    fun selectModel(item: LocalModel) {
        if (busy || item.id == activeModelId || !canChangeModel()) return
        runTask {
            val info = withContext(Dispatchers.IO) {
                server.stop()
                store.select(item.id, contextSize)
            }
            applyModel(info)
            completeSelection()
        }
    }

    private suspend fun completeSelection() {
        refreshLibrary()
        removePhoto()
        reply.value = Reply()
        interrupted = false
        chatId = 0
        messages = emptyList()
        draft = ""
        prefs.edit().putLong("chat", 0).remove("loading").apply()
        page = Page.CHAT
    }

    fun changeTheme(value: Theme) {
        theme = value
        prefs.edit().putInt("theme", value.ordinal).apply()
    }

    fun configure(size: Int, count: Int) {
        if (size !in 1..(model?.maxContext ?: DEFAULT_MAX_CONTEXT) || count !in 1..cores) return
        if (busy || size == contextSize && count == threads || !canChangeModel()) return
        runTask {
            withContext(Dispatchers.IO) { server.stop() }
            if (size > contextSize && model != null) {
                val info = withContext(Dispatchers.IO) { store.inspect(size) }
                check(info.fit != Fit.NO) { "RAM kurang untuk $size token. Kurangi panjang konteks." }
            }
            reply.value = Reply()
            contextSize = size
            threads = count
            prefs.edit().putInt("context", size).putInt("threads", count).apply()
            refreshModel()
        }
    }

    fun send(retry: Boolean = false) {
        val prompt = draft.trim().ifEmpty { if (photo != null) "Jelaskan gambar ini dalam bahasa Indonesia." else "" }
        if (busy || model == null || (!retry && prompt.isEmpty())) return
        if (service?.state?.value?.let { it.starting || it.stopping } == true) {
            error = "Tunggu sampai perubahan status server selesai."
            return
        }
        if (messages.any { it.image != null } && model?.projectorSize == 0L) {
            error = "Percakapan ini berisi gambar. Pilih model dengan proyektor atau mulai chat baru."
            return
        }
        answering = true
        stopping = false
        generation = runTask {
            if (!retry) {
                chatId = history.send(chatId, prompt, photo?.name)
                prefs.edit().putLong("chat", chatId).apply()
                messages = messages + Message(chatId, "user", prompt, photo?.name)
                photo = null
                draft = ""
            }
            reply.value = Reply()
            if (!server.running) {
                loading = true
                refreshModel()
                check(model != null && model?.fit != Fit.NO) { "RAM kurang. Pilih model yang lebih kecil atau kurangi panjang konteks." }
                withContext(Dispatchers.IO) { prefs.edit().putBoolean("loading", true).commit() }
                try {
                    server.start(store.file, threads, contextSize, store.projector.takeIf { it.exists() }, model!!.name)
                    interrupted = false
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { prefs.edit().remove("loading").commit() }
                    loading = false
                }
            }
            var finishReason: String? = null
            try {
                finishReason = server.stream(messages, contextSize) { piece, speed ->
                    reply.update { Reply(it.text + piece, if (speed > 0) speed else it.speed) }
                }
                check(reply.value.text.isNotBlank()) {
                    if (finishReason == "length") "Batas token tercapai sebelum jawaban tampil. Ringkas pesan atau tambah konteks."
                    else "Model belum memberi jawaban. Coba lagi."
                }
            } catch (e: Exception) {
                if (!stopping) throw e
            } finally {
                val text = reply.value.text
                if (text.isNotBlank()) withContext(NonCancellable) {
                    val message = Message(chatId, "assistant", text, finishReason = finishReason)
                    history.add(message)
                    messages = messages + message
                }
                reply.value = Reply(speed = reply.value.speed)
            }
        }
    }

    fun stop() {
        stopping = true
        generation?.cancel()
        service?.engine?.cancel()
    }

    override fun onCleared() {
        stop()
        app.unbindService(connection)
        CoroutineScope(Dispatchers.IO).launch {
            generation?.join()
            database.close()
        }
    }
}
