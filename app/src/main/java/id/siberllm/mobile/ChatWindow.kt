package id.siberllm.mobile

import id.siberllm.mobile.data.Message

internal data class ChatWindow(val messages: List<Message>, val maxTokens: Int)

internal suspend fun fitChatWindow(
    history: List<Message>,
    contextSize: Int,
    countTokens: suspend (List<Message>) -> Int
): ChatWindow {
    val latest = history.lastOrNull()
    check(latest?.role == "user") { "Kirim pesan pengguna sebelum meminta jawaban." }
    val turns = history.indices.filter { i ->
        history[i].role == "user" && (i == history.lastIndex || history.getOrNull(i + 1)?.role == "assistant")
    }.map { i ->
        if (i == history.lastIndex) listOf(history[i]) else listOf(history[i], history[i + 1])
    }
    val newest = turns.last()
    val newestTokens = countTokens(newest)
    val available = contextSize - newestTokens - 1
    check(available > 0) { "Pesan terakhir terlalu panjang. Ringkas pesan atau tambah panjang konteks." }

    val reserve = (contextSize / 2).coerceIn(1, 2048)
    if (available < reserve) return ChatWindow(newest, available)

    // Grow from the newest turn so a very long transcript never has to be serialized in full.
    var best = ChatWindow(newest, available)
    var included = 1
    var candidate = minOf(2, turns.size)
    var upper = turns.size
    fun messagesFor(count: Int) = turns.takeLast(count).flatten()
    while (candidate > included) {
        val window = messagesFor(candidate)
        val remaining = contextSize - countTokens(window) - 1
        if (remaining < reserve) {
            upper = candidate - 1
            break
        }
        best = ChatWindow(window, remaining)
        included = candidate
        candidate = minOf(included.toLong() * 2, upper.toLong()).toInt()
    }
    while (included < upper) {
        val middle = included + (upper - included + 1) / 2
        val window = messagesFor(middle)
        val remaining = contextSize - countTokens(window) - 1
        if (remaining >= reserve) {
            best = ChatWindow(window, remaining)
            included = middle
        } else upper = middle - 1
    }
    return best
}
