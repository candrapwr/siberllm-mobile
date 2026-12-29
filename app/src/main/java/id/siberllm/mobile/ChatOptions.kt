package id.siberllm.mobile

import org.json.JSONObject

enum class ThinkingEffort(val label: String, internal val level: String? = null) {
    AUTO("Otomatis"),
    OFF("Nonaktif", "none"),
    LOW("Rendah", "low"),
    MEDIUM("Sedang", "medium"),
    HIGH("Tinggi", "high")
}

internal data class ChatOptions(val maxOutputTokens: Int?, val thinking: ThinkingEffort) {
    fun generationParams(): JSONObject = JSONObject()
        .put("reasoning_format", "auto").apply {
            maxOutputTokens?.let { put("max_tokens", it) }
            thinking.level?.let { put("reasoning_effort", it) }
        }
}
