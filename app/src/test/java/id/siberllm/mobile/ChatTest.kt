package id.siberllm.mobile

import id.siberllm.mobile.data.Message
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class ChatTest {
    private fun user(text: String) = Message(1, "user", text)
    private fun assistant(text: String) = Message(1, "assistant", text)

    @Test fun keepsRecentCompleteTurnsAndPreservesTheStoredHistory() = runBlocking {
        val history = listOf(user("1".repeat(250)), assistant("2".repeat(250)), user("3".repeat(100)),
            assistant("4".repeat(100)), user("5".repeat(20)))
        val window = fitChatWindow(history, 600) { messages -> messages.sumOf { it.content.length } }
        assertEquals(history.takeLast(3), window.messages)
        assertEquals(379, window.maxTokens)
        assertEquals(5, history.size)
    }

    @Test fun outputCanExceed512TokensAndNewestMessageCanUseTheReserve() = runBlocking {
        val small = fitChatWindow(listOf(user("hello")), 2048) { 10 }
        assertTrue(small.maxTokens > 512)
        val large = fitChatWindow(listOf(user("hello")), 2048) { 2000 }
        assertEquals(47, large.maxTokens)
    }

    @Test fun skipsOlderRequestsWithoutAReply() = runBlocking {
        val window = fitChatWindow(listOf(user("failed"), user("new")), 2048) { it.size }
        assertEquals(listOf(user("new")), window.messages)
    }

    @Test fun rejectsNewestMessageThatAloneFillsContext() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { fitChatWindow(listOf(user("large")), 512) { 512 } }
        }
    }

    @Test fun retainsLengthFinishReasonAcrossUsageEvent() {
        val source = Buffer().writeUtf8("""
            data: {"choices":[{"delta":{"content":"Jawaban"},"finish_reason":null}]}
            data: {"choices":[{"delta":{},"finish_reason":"length"}]}
            data: {"choices":[],"usage":{"completion_tokens":32}}
            data: [DONE]
        """.trimIndent())
        val answer = StringBuilder()
        assertEquals("length", readChatStream(source, {}) { text, _ -> answer.append(text) })
        assertEquals("Jawaban", answer.toString())
    }

    @Test fun treatsMissingEndOfStreamAsAnError() {
        val source = Buffer().writeUtf8("data: {\"choices\":[{\"finish_reason\":\"stop\"}]}\n")
        assertThrows(IllegalStateException::class.java) { readChatStream(source, {}) { _, _ -> } }
    }
}
