package id.siberllm.mobile

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.siberllm.mobile.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HubViewModel(private val app: Application) : AndroidViewModel(app) {
    private val downloads = Downloads(app)
    private val hub = Hub(app)
    private val token = HubToken(app)
    private val actions = Mutex()
    val transfer = downloads.dao.observe()
    var query by mutableStateOf("")
    var results by mutableStateOf<List<Repository>?>(null)
        private set
    var repository by mutableStateOf<Repository?>(null)
        private set
    var files by mutableStateOf<List<HubFile>?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var tokenSaved by mutableStateOf(token.saved)
        private set
    var freeRam by mutableLongStateOf(0)
        private set
    var space by mutableLongStateOf(0)
        private set
    private var lookup: Job? = null
    private var lookupId = 0

    init {
        viewModelScope.launch {
            transfer.collect { item ->
                // Also finish verified downloads left by an older version or an interrupted worker.
                if (item?.state == Download.READY && item.error == null) downloads.finishReady(item.workId)
            }
        }
    }

    fun search() {
        repository = null
        results = null
        if (query.isBlank()) {
            back()
            return
        }
        load { results = withContext(Dispatchers.IO) { hub.search(query) } }
    }

    fun open(repo: Repository) {
        repository = repo
        files = null
        load {
            freeRam = ramForModel(app)
            space = app.filesDir.usableSpace
            files = withContext(Dispatchers.IO) { hub.files(repo) }
        }
    }

    fun back() {
        lookup?.cancel()
        loading = false
        error = null
        repository = null
        files = null
    }

    private fun load(task: suspend () -> Unit) {
        lookup?.cancel()
        error = null
        loading = true
        val requestId = ++lookupId
        lookup = viewModelScope.launch {
            try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = if (e is IllegalStateException) e.message else "Tidak bisa terhubung ke Hugging Face. Periksa internet dan coba lagi."
            } finally {
                if (requestId == lookupId) loading = false
            }
        }
    }

    private fun action(task: suspend () -> Unit) {
        viewModelScope.launch {
            actions.withLock {
                try {
                    task()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = if (e is IllegalStateException) e.message else "Operasi gagal. Coba lagi."
                }
            }
        }
    }

    fun clearError() {
        error = null
    }

    fun start(file: HubFile) = action { downloads.start(file) }
    fun pause(item: Download) = action { downloads.pause(item) }
    fun cancel(item: Download) = action { downloads.cancel(item) }
    fun finish(item: Download) = action { downloads.finishReady(item.workId) }

    fun changeToken(value: String?, done: () -> Unit) = action {
        withContext(Dispatchers.IO) { if (value == null) token.delete() else token.save(value) }
        tokenSaved = token.saved
        done()
    }
}
