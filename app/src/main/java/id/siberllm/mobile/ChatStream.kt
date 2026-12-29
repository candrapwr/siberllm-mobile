package id.siberllm.mobile

import okio.BufferedSource
import org.json.JSONObject

internal data class ChatDelta(val text: String, val reasoning: String, val speed: Double)

internal fun readChatStream(
    input: BufferedSource,
    checkActive: () -> Unit,
    onPiece: (ChatDelta) -> Unit
): String {
    var finishReason: String? = null
    while (true) {
        checkActive()
        val line = input.readUtf8Line() ?: error("Jawaban terputus. Coba lagi.")
        if (!line.startsWith("data:")) continue
        val data = line.substringAfter(':').trim()
        if (data == "[DONE]") return checkNotNull(finishReason) { "Status akhir jawaban tidak diterima." }
        val event = JSONObject(data)
        event.optJSONObject("error")?.let { error(chatError(it, 400)) }
        val choice = event.optJSONArray("choices")?.optJSONObject(0)
        finishReason = (choice?.opt("finish_reason") as? String) ?: finishReason
        val delta = choice?.optJSONObject("delta")
        val text = (delta?.opt("content") as? String).orEmpty()
        val reasoning = (delta?.opt("reasoning_content") as? String).orEmpty()
        val speed = event.optJSONObject("timings")?.optDouble("predicted_per_second", 0.0) ?: 0.0
        onPiece(ChatDelta(text, reasoning, speed))
    }
}

internal fun chatError(error: JSONObject?, status: Int): String {
    return (error?.opt("message") as? String)?.takeIf(String::isNotBlank)
        ?: "Server gagal menjawab (HTTP $status). Coba lagi."
}
