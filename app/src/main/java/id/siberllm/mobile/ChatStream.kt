package id.siberllm.mobile

import okio.BufferedSource
import org.json.JSONObject

internal fun readChatStream(
    input: BufferedSource,
    checkActive: () -> Unit,
    onPiece: (String, Double) -> Unit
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
        val text = (choice?.optJSONObject("delta")?.opt("content") as? String).orEmpty()
        val speed = event.optJSONObject("timings")?.optDouble("predicted_per_second", 0.0) ?: 0.0
        onPiece(text, speed)
    }
}

internal fun chatError(error: JSONObject?, status: Int): String {
    return if (error?.optString("type") == "exceed_context_size_error") {
        "Pesan terlalu panjang untuk konteks model. Ringkas pesan terakhir atau tambah panjang konteks."
    } else if (status == 400) {
        "Model menolak format pesan. Periksa lampiran atau coba model lain."
    } else "Server gagal menjawab (HTTP $status). Coba lagi."
}
