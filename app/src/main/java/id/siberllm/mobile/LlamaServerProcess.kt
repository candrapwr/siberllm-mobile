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
            "--host", "127.0.0.1", "--port", "8081", "--alias", modelName, "-np", "1", "--jinja",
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

    internal fun supportsToolCalls(): Boolean {
        val request = Request.Builder().url("$base/props")
            .header("Authorization", "Bearer $key").build()
        val call = client.newCall(request)
        call.timeout().timeout(3, TimeUnit.SECONDS)
        return call.execute().use { response ->
            check(response.isSuccessful) { "Model belum siap memeriksa dukungan tool." }
            JSONObject(response.body!!.string()).optJSONObject("chat_template_caps")
                ?.optBoolean("supports_tool_calls") == true
        }
    }

    suspend fun stream(messages: List<Message>, contextSize: Int, onPiece: (String, Double) -> Unit): String =
        withContext(Dispatchers.IO) {
            val window = fitChatWindow(messages, contextSize) { candidate ->
                ensureActive()
                postChat("input_tokens", JSONObject().put("messages", turns(candidate))) {
                    JSONObject(it.string()).getInt("input_tokens")
                }
            }
            streamTurns(turns(window.messages), window.maxTokens, onPiece)
        }

    private fun turns(messages: List<Message>): JSONArray = JSONArray().apply {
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
            put(JSONObject().put("role", message.role).put("content", content))
        }
    }

    private suspend fun streamTurns(turns: JSONArray, limit: Int, onPiece: (String, Double) -> Unit): String {
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        val body = JSONObject().put("messages", turns).put("max_tokens", limit)
            .put("stream", true).put("timings_per_token", true)
        return postChat(null, body) { readChatStream(it.source(), { coroutine.ensureActive() }, onPiece) }
    }

    private fun <T> postChat(action: String?, payload: JSONObject, read: (ResponseBody) -> T): T {
        val endpoint = "$base/v1/chat/completions" + if (action == null) "" else "/$action"
        val request = Request.Builder().url(endpoint)
            .header("Authorization", "Bearer $key")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        val call = client.newCall(request)
        active = call
        try {
            return call.execute().use { response ->
                val body = checkNotNull(response.body) { "Server tidak mengirim respons." }
                if (!response.isSuccessful) {
                    val details = runCatching { JSONObject(body.string()).optJSONObject("error") }.getOrNull()
                    error(chatError(details, response.code))
                }
                read(body)
            }
        } finally {
            active = null
        }
    }

    suspend fun ask(prompt: String): Pair<String, Double> = withContext(Dispatchers.IO) {
        val text = StringBuilder()
        var speed = 0.0
        streamTurns(turns(listOf(Message(0, "user", prompt))), 128) { piece, rate ->
            text.append(piece)
            if (rate > 0) speed = rate
        }
        text.toString() to speed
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
