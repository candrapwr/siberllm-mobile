package id.siberllm.mobile.server

import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Response.Status
import id.siberllm.mobile.LlamaServerProcess
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore

internal class ApiGateway(
    address: String,
    private val key: String,
    private val engine: LlamaServerProcess,
    private val stats: ServerStats
) : NanoHTTPD(address, 8080) {
    private val pending = ConcurrentHashMap.newKeySet<Call>()
    private val slots = Semaphore(4)
    @Volatile private var closed = false

    fun shutdown() {
        closed = true
        pending.forEach { it.cancel() }
        stop()
    }

    override fun serve(session: IHTTPSession): Response {
        val started = stats.begin()
        val route = when {
            session.method == Method.GET && session.uri == "/v1/models" -> "GET /v1/models"
            session.method == Method.POST && session.uri == "/v1/chat/completions" -> "POST /v1/chat/completions"
            else -> "Rute lain"
        }
        fun reject(code: Status, message: String): Response {
            stats.finish(route, code.requestStatus, started)
            val body = JSONObject().put("error", JSONObject().put("message", message).put("type", "invalid_request_error"))
            return newFixedLengthResponse(code, "application/json", body.toString()).apply { closeConnection(true) }
        }

        val auth = session.headers["authorization"].orEmpty()
        if (!MessageDigest.isEqual(auth.toByteArray(), "Bearer $key".toByteArray())) {
            return reject(Status.UNAUTHORIZED, "API key tidak valid.")
        }
        if (route == "Rute lain") return reject(Status.NOT_FOUND, "Endpoint tidak tersedia.")
        if (closed || !engine.running) return reject(Status.SERVICE_UNAVAILABLE, "Server belum siap.")
        if (!slots.tryAcquire()) return reject(Status.TOO_MANY_REQUESTS, "Antrean penuh. Coba lagi.")
        var call: Call? = null
        try {
            val builder = Request.Builder().url(engine.base + session.uri)
                .header("Authorization", "Bearer ${engine.key}")
            if (session.method == Method.POST) {
                val size = session.headers["content-length"]?.toIntOrNull() ?: 0
                require(size in 1..4_194_304 && session.headers["transfer-encoding"] == null)
                val input = ByteArray(size)
                DataInputStream(session.inputStream).readFully(input)
                val payload = JSONObject(String(input, Charsets.UTF_8))
                require(payload.optJSONArray("messages")?.length() ?: 0 > 0)
                // Hanya teruskan parameter chat. URL eksternal tidak boleh dibaca oleh server lokal.
                val turns = payload.getJSONArray("messages")
                for (i in 0 until turns.length()) {
                    val content = turns.getJSONObject(i).optJSONArray("content") ?: continue
                    for (j in 0 until content.length()) {
                        val part = content.getJSONObject(j)
                        require(part.optString("type") == "text" ||
                            part.optString("type") == "image_url" && part.getJSONObject("image_url")
                                .getString("url").startsWith("data:image/"))
                    }
                }
                val body = JSONObject().put("messages", turns).put("timings_per_token", true)
                for (name in listOf("model", "stream", "max_tokens", "temperature", "top_p", "stop", "stream_options")) {
                    if (payload.has(name)) body.put(name, payload.get(name))
                }
                builder.post(body.toString().toRequestBody("application/json".toMediaType()))
            }
            call = engine.client.newCall(builder.build())
            pending.add(call)
            check(!closed)
            val upstream = call.execute()
            val status = Status.lookup(upstream.code) ?: Status.INTERNAL_ERROR
            val body = upstream.body!!
            val type = body.contentType()?.toString() ?: "application/json"
            val observed = MeteredStream(body.byteStream(), type.startsWith("text/event-stream")) { speed ->
                pending.remove(call)
                upstream.close()
                slots.release()
                stats.finish(route, status.requestStatus, started, speed)
            }
            return newChunkedResponse(status, type, observed).apply {
                closeConnection(true)
                addHeader("Cache-Control", "no-store")
            }
        } catch (e: Exception) {
            call?.let { pending.remove(it); it.cancel() }
            slots.release()
            if (e is IllegalArgumentException || e is org.json.JSONException || e is java.io.EOFException) {
                return reject(Status.BAD_REQUEST, "Periksa format JSON dan ukuran permintaan.")
            }
            return reject(Status.SERVICE_UNAVAILABLE, "Model tidak dapat menjawab.")
        }
    }
}

private class MeteredStream(input: InputStream, private val streaming: Boolean, val done: (Double) -> Unit) :
    FilterInputStream(input) {
    private val line = ByteArrayOutputStream()
    private var speed = 0.0
    private var finished = false

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val count = super.read(buffer, offset, length)
        for (i in offset until offset + count) {
            if (streaming && buffer[i] == 10.toByte()) parse()
            else if (line.size() < 65536) line.write(buffer[i].toInt())
        }
        return count
    }

    private fun parse() {
        val data = line.toString("UTF-8").removePrefix("data:").trim()
        line.reset()
        if (!data.contains("predicted_per_second")) return
        val value = runCatching { JSONObject(data).getJSONObject("timings").getDouble("predicted_per_second") }.getOrNull()
        if (value != null && value > 0) speed = value
    }

    override fun close() {
        if (finished) return
        finished = true
        try {
            parse()
            super.close()
        } finally {
            done(speed)
        }
    }
}
