package id.siberllm.mobile.server

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import id.siberllm.mobile.LlamaServerProcess
import id.siberllm.mobile.MainActivity
import id.siberllm.mobile.data.ModelStore
import id.siberllm.mobile.data.NgrokToken
import id.siberllm.mobile.Fit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

enum class Access(val label: String) { LOCAL("Hanya HP"), WIFI("Jaringan lokal"), NGROK("ngrok") }

data class ServerState(
    val access: Access = Access.LOCAL,
    val apiUrl: String? = null,
    val key: String? = null,
    val starting: Boolean = false,
    val stopping: Boolean = false,
    val message: String? = null
) {
    val running get() = key != null
}

class ModelService : Service() {
    inner class Connection : Binder() {
        val service get() = this@ModelService
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store by lazy { ModelStore(this) }
    internal val engine by lazy { LlamaServerProcess(this) }
    private val monitor by lazy { WifiMonitor(this) { onWifiChanged(it) } }
    val wifi get() = monitor.address
    val state = MutableStateFlow(ServerState())
    val stats = ServerStats()
    private var gateway: ApiGateway? = null
    private var tunnel: NgrokTunnel? = null
    private var tunnelMonitor: Job? = null
    private var task: Job? = null
    private var selectedNetwork: WifiAddress? = null
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        monitor.register()
    }

    override fun onBind(intent: Intent): IBinder = Connection()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopServer()
            return START_NOT_STICKY
        }
        if (foreground || state.value.stopping || intent == null) return START_NOT_STICKY
        val mode = Access.entries.firstOrNull { it.name == intent.getStringExtra("mode") } ?: Access.LOCAL
        val network = if (mode == Access.WIFI) wifi.value else null
        val ip = if (mode == Access.WIFI) network?.ip else "127.0.0.1"
        selectedNetwork = network
        foreground = true
        state.value = ServerState(mode, starting = true)
        ServiceCompat.startForeground(this, 72, notification(if (mode == Access.NGROK) "Menghubungkan ngrok…" else ip?.let { "$it:8080" }),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        task = scope.launch {
            try {
                check(ip != null) { "Hubungkan perangkat ke Wi-Fi dan coba lagi." }
                val threads = intent.getIntExtra("threads", 4)
                val contextSize = intent.getIntExtra("context", 2048)
                if (!engine.running) {
                    val info = withContext(Dispatchers.IO) { store.inspect(contextSize) }
                    check(info.fit != Fit.NO) { "RAM kurang. Pilih model yang lebih kecil." }
                    engine.start(store.file, threads, contextSize, store.projector.takeIf { it.exists() }, info.name)
                }
                val key = UUID.randomUUID().toString()
                stats.values.value = Statistics()
                val endpoint = ApiGateway(ip, key, engine, stats)
                gateway = endpoint
                withContext(Dispatchers.IO) { endpoint.start(15_000, false) }
                val url = if (mode == Access.NGROK) {
                    val remote = NgrokTunnel()
                    tunnel = remote
                    withContext(Dispatchers.IO) {
                        val token = NgrokToken(this@ModelService).read() ?: error("Simpan authtoken ngrok terlebih dahulu.")
                        try {
                            remote.open(token)
                        } catch (e: LinkageError) {
                            error("Pustaka ngrok tidak dapat dimuat di perangkat ini.")
                        } catch (e: Exception) {
                            error("ngrok gagal terhubung. Periksa internet, authtoken, dan batas akun.")
                        }
                    }
                } else "http://$ip:8080/v1"
                state.value = ServerState(mode, url, key)
                if (mode == Access.NGROK) {
                    getSystemService(NotificationManager::class.java).notify(72, notification("ngrok · API publik aktif"))
                    val remote = checkNotNull(tunnel)
                    tunnelMonitor = scope.launch {
                        withContext(Dispatchers.IO) { runCatching { remote.waitForDisconnect() } }
                        if (tunnel === remote) stopServer("Tunnel ngrok terputus. Periksa internet lalu mulai lagi.")
                    }
                }
                while (isActive) {
                    delay(2_000)
                    check(engine.running && endpoint.isAlive) { "Server terhenti. Tekan Mulai untuk menjalankan kembali." }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                stopServer(if (e is IllegalStateException) e.message else "Alamat atau port 8080 tidak tersedia. Coba lagi.")
            }
        }
        return START_NOT_STICKY
    }

    private fun onWifiChanged(current: WifiAddress?) {
        if (foreground && state.value.access == Access.WIFI && current != selectedNetwork) {
            stopServer("Wi-Fi berubah. Periksa alamat IP lalu mulai kembali.")
        }
    }

    fun stopServer(message: String? = null) {
        if (!foreground) return
        foreground = false
        val previous = task
        previous?.cancel()
        val endpoint = gateway
        val remote = tunnel
        tunnel = null
        tunnelMonitor?.cancel()
        tunnelMonitor = null
        gateway = null
        val mode = state.value.access
        state.value = ServerState(mode, stopping = true)
        scope.launch {
            previous?.join()
            withContext(Dispatchers.IO) {
                endpoint?.shutdown()
                remote?.close()
                engine.stop()
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            state.value = ServerState(mode, message = message)
            stopSelf()
        }
    }

    private fun notification(label: String?): Notification {
        val channel = "local_server"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Server AI", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, ModelService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, channel)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("SiberLLM Mobile · Server")
            .setContentText(label ?: "Menyiapkan server")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hentikan", stop).build()
    }

    override fun onDestroy() {
        monitor.unregister()
        scope.cancel()
        val endpoint = gateway
        val remote = tunnel
        CoroutineScope(Dispatchers.IO).launch {
            endpoint?.shutdown()
            remote?.close()
            engine.stop()
        }
        super.onDestroy()
    }

    companion object {
        private const val STOP = "id.siberllm.mobile.STOP_SERVER"
    }
}
