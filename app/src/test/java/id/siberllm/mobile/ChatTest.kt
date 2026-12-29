package id.siberllm.mobile

import id.siberllm.mobile.data.Message
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class ChatTest {
    private fun user(text: String) = Message(1, "user", text)
    private fun assistant(text: String) = Message(1, "assistant", text)

    @Test fun sendsAllCompletedTurnsWithoutTrimming() {
        val history = listOf(user("1".repeat(250)), assistant("2".repeat(250)), user("3".repeat(100)),
            assistant("4".repeat(100)), user("5".repeat(20)))
        val payload = chatPayload(history) { error("Tidak ada gambar") }
        assertEquals(history.size, payload.length())
        history.forEachIndexed { index, message ->
            assertEquals(message.content, payload.getJSONObject(index).getString("content"))
        }
    }

    @Test fun forwardsUserParametersWithoutApplyingLocalCaps() {
        val params = ChatOptions(160_000, ThinkingEffort.HIGH).generationParams()
        assertEquals(160_000, params.getInt("max_tokens"))
        assertEquals("high", params.getString("reasoning_effort"))
        assertFalse(params.has("reasoning_budget_tokens"))
    }

    @Test fun automaticOptionsUseBackendDefaults() {
        val generation = ChatOptions(null, ThinkingEffort.AUTO).generationParams()
        assertFalse(generation.has("max_tokens"))
        assertFalse(generation.has("reasoning_budget_tokens"))
        assertFalse(generation.has("reasoning_effort"))
    }

    @Test fun sendsOnlyFinalAnswersAndSkipsTurnsWithThinkingAlone() {
        val unanswered = assistant("").copy(reasoning = "Proses tanpa jawaban")
        val answered = assistant("Jawaban akhir").copy(reasoning = "Proses sebelum menjawab")
        val history = listOf(user("Pertanyaan pertama"), unanswered, user("Pertanyaan kedua"), answered, user("Berikutnya"))
        val payload = chatPayload(history) { error("Tidak ada gambar") }
        assertEquals(3, payload.length())
        assertEquals("Jawaban akhir", payload.getJSONObject(1).getString("content"))
        assertFalse(payload.toString().contains("Proses"))
        assertFalse(payload.getJSONObject(1).has("reasoning_content"))
    }

    @Test fun surfacesTheBackendErrorMessageVerbatim() {
        val source = Buffer().writeUtf8("""data: {"error":{"message":"Prompt exceeds context size","type":"exceed_context_size_error"}}""")
        val failure = assertThrows(IllegalStateException::class.java) {
            readChatStream(source, {}) {}
        }
        assertEquals("Prompt exceeds context size", failure.message)
    }

    @Test fun retainsLengthFinishReasonAcrossUsageEvent() {
        val source = Buffer().writeUtf8("""
            data: {"choices":[{"delta":{"reasoning_content":"Proses "}}]}
            data: {"choices":[{"delta":{"reasoning_content":"model","content":null}}]}
            data: {"choices":[{"delta":{"content":"Jawaban"},"finish_reason":null}]}
            data: {"choices":[{"delta":{},"finish_reason":"length"}]}
            data: {"choices":[],"usage":{"completion_tokens":32}}
            data: [DONE]
        """.trimIndent())
        val answer = StringBuilder()
        val reasoning = StringBuilder()
        assertEquals("length", readChatStream(source, {}) { piece ->
            answer.append(piece.text)
            reasoning.append(piece.reasoning)
        })
        assertEquals("Jawaban", answer.toString())
        assertEquals("Proses model", reasoning.toString())
    }

    @Test fun treatsMissingEndOfStreamAsAnError() {
        val source = Buffer().writeUtf8("data: {\"choices\":[{\"finish_reason\":\"stop\"}]}\n")
        assertThrows(IllegalStateException::class.java) { readChatStream(source, {}) {} }
    }
}
