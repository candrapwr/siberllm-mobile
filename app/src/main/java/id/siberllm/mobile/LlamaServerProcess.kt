package id.siberllm.mobile

import android.content.Context
import id.siberllm.mobile.data.Message
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class LlamaServerProcess(private val context: Context) {
    @Volatile private var process: Process? = null
    internal val key = UUID.randomUUID().toString()
    private val log = File(context.filesDir, "server.log")
    internal val base = "http://127.0.0.1:8081"
    internal val client = OkHttpClient.Builder().readTimeout(5, TimeUnit.MINUTES)
        .proxy(java.net.Proxy.NO_PROXY).build()
    @Volatile private var active: Call? = null

    val running get() = process?.isAlive == true

    suspend fun start(model: File, threads: Int, nCtx: Int, projector: File? = null, modelName: String = "siberllm") = withContext(Dispatchers.IO) {
        stop()
        val keyFile = File(context.filesDir, "api.key").apply { writeText(key) }
        val libs = context.applicationInfo.nativeLibraryDir
        val args = mutableListOf(
            "$libs/libllama-server.so", "-m", model.path,
            "--host", "127.0.0.1", "--port", "8081", "--alias", modelName, "-np", "1",
            "-t", "$threads", "-c", "$nCtx", "--api-key-file", keyFile.path
        )
        if (projector != null) args.addAll(listOf("--mmproj", projector.path))
        val builder = ProcessBuilder(args).directory(context.filesDir).redirectErrorStream(true).redirectOutput(log)
        builder.environment()["LD_LIBRARY_PATH"] = libs
        process = builder.start()
        try {
            val ready = withTimeoutOrNull(180_000) {
                while (!healthy()) {
                    check(running) { "Model gagal dimuat. Periksa file GGUF atau pilih model yang lebih kecil." }
                    delay(300)
                }
                true
            }
            check(ready == true) { "Model belum siap setelah 3 menit. Coba model yang lebih kecil." }
        } catch (e: Exception) {
            stop()
            throw e
        }
    }

    private fun healthy(): Boolean = runCatching {
        val request = Request.Builder().url("$base/health").build()
        val call = client.newCall(request)
        call.timeout().timeout(2, TimeUnit.SECONDS)
        call.execute().use { it.isSuccessful }
    }.getOrDefault(false)

    suspend fun stream(messages: List<Message>, limit: Int = 512, onPiece: (String, Double) -> Unit) =
        withContext(Dispatchers.IO) {
            val turns = JSONArray()
            messages.forEach { message ->
                val content = if (message.image == null) message.content else {
                    val file = File(context.filesDir, message.image)
                    check(file.isFile) { "Gambar tidak ditemukan. Mulai chat baru dan lampirkan gambar lagi." }
                    val base64 = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
                    JSONArray()
                        .put(JSONObject().put("type", "image_url").put("image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$base64")))
                        .put(JSONObject().put("type", "text").put("text", message.content))
                }
                turns.put(JSONObject().put("role", message.role).put("content", content))
            }
            val body = JSONObject().put("messages", turns).put("max_tokens", limit)
                .put("stream", true).put("timings_per_token", true)
            val request = Request.Builder().url("$base/v1/chat/completions")
                .header("Authorization", "Bearer $key")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            val call = client.newCall(request)
            active = call
            try {
                ensureActive()
                call.execute().use { response ->
                    check(response.isSuccessful) {
                        if (response.code == 400) "Pesan terlalu panjang. Mulai chat baru atau tambah panjang konteks."
                        else "Server gagal menjawab (HTTP ${response.code}). Coba lagi."
                    }
                    val input = response.body!!.source()
                    while (true) {
                        ensureActive()
                        val line = input.readUtf8Line() ?: error("Jawaban terputus. Coba lagi.")
                        if (!line.startsWith("data:")) continue
                        val data = line.substringAfter(':').trim()
                        if (data == "[DONE]") break
                        val event = JSONObject(data)
                        check(!event.has("error")) { "Model gagal menjawab. Coba lagi." }
                        val delta = event.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")
                        val text = (delta?.opt("content") as? String).orEmpty()
                        val speed = event.optJSONObject("timings")?.optDouble("predicted_per_second", 0.0) ?: 0.0
                        onPiece(text, speed)
                    }
                }
            } finally {
                active = null
            }
        }

    suspend fun ask(prompt: String): Pair<String, Double> {
        val text = StringBuilder()
        var speed = 0.0
        stream(listOf(Message(0, "user", prompt)), 128) { piece, rate ->
            text.append(piece)
            if (rate > 0) speed = rate
        }
        return text.toString() to speed
    }

    fun cancel() = active?.cancel()

    fun stop() {
        cancel()
        process?.let {
            it.destroy()
            if (!it.waitFor(4, TimeUnit.SECONDS)) it.destroyForcibly()
        }
        process = null
    }
}
