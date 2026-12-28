package id.siberllm.mobile.server

import org.json.JSONArray
import org.json.JSONObject

private val supportedFields = setOf(
    "messages", "model", "stream", "stream_options", "max_tokens", "max_completion_tokens",
    "temperature", "top_p", "stop", "seed", "tools", "tool_choice", "parallel_tool_calls",
    "response_format", "presence_penalty", "frequency_penalty", "logit_bias", "logprobs", "top_logprobs", "n"
)

internal class InvalidChatParameter(val parameter: String, message: String) : IllegalArgumentException(message)

internal fun upstreamChatRequest(payload: JSONObject, supportsToolCalls: () -> Boolean): JSONObject {
    val body = JSONObject().put("timings_per_token", true)
    val names = payload.keys()
    while (names.hasNext()) {
        val name = names.next()
        if (name !in supportedFields) throw InvalidChatParameter(name, "Parameter $name belum didukung.")
        if (!payload.isNull(name)) body.put(name, payload.get(name))
    }
    for (parameter in listOf("max_tokens", "max_completion_tokens")) {
        if (!body.has(parameter)) continue
        val value = body.get(parameter)
        if ((value !is Int && value !is Long) || (value as Number).toLong() !in 1..Int.MAX_VALUE.toLong()) {
            throw InvalidChatParameter(parameter, "Gunakan bilangan bulat positif untuk $parameter.")
        }
    }
    if (body.has("max_completion_tokens")) body.remove("max_tokens")
    if (body.has("n") && body.opt("n") != 1) {
        throw InvalidChatParameter("n", "Server menghasilkan satu jawaban per permintaan. Gunakan n=1.")
    }

    val turns = body.optJSONArray("messages")
    if (turns == null || turns.length() == 0) {
        throw InvalidChatParameter("messages", "Masukkan setidaknya satu pesan.")
    }
    for (i in 0 until turns.length()) {
        val content = turns.getJSONObject(i).opt("content")
        if (content is JSONArray) {
            for (j in 0 until content.length()) {
                val part = content.getJSONObject(j)
                if (part.optString("type") == "text") continue
                val url = part.optJSONObject("image_url")?.optString("url").orEmpty()
                if (part.optString("type") != "image_url" || !url.startsWith("data:image/")) {
                    throw InvalidChatParameter("messages", "Lampiran harus berupa gambar yang disertakan sebagai data URI.")
                }
            }
        }
    }
    if (body.has("tools")) {
        val tools = body.optJSONArray("tools")
            ?: throw InvalidChatParameter("tools", "tools harus berupa daftar definisi fungsi.")
        for (i in 0 until tools.length()) {
            if (tools.optJSONObject(i)?.optString("type") != "function") {
                throw InvalidChatParameter("tools", "Hanya tool bertipe function yang didukung.")
            }
        }
        if (tools.length() > 0 && body.opt("tool_choice") != "none" && !supportsToolCalls()) {
            throw InvalidChatParameter("tools", "Template model aktif tidak mendukung tool calling.")
        }
    }
    return body
}
