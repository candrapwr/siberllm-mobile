package id.siberllm.mobile.server

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ChatRequestTest {
    @Test fun forwardsOutputLimitsAndSamplingParameters() {
        val payload = JSONObject("""
            {
              "messages":[{"role":"user","content":"Hello"}],
              "max_tokens":20, "max_completion_tokens":30,
              "seed":42, "response_format":{"type":"json_object"}
            }
        """.trimIndent())
        val upstream = upstreamChatRequest(payload) { true }
        assertEquals(30, upstream.getInt("max_completion_tokens"))
        assertFalse(upstream.has("max_tokens"))
        assertEquals(42, upstream.getInt("seed"))
        assertEquals("json_object", upstream.getJSONObject("response_format").getString("type"))
    }

    @Test fun preservesFunctionDefinitionsAndToolChoice() {
        val payload = JSONObject("""
            {
              "messages":[{"role":"user","content":"What time is it?"}],
              "tools":[{"type":"function","function":{"name":"get_time"}}],
              "tool_choice":{"type":"function","function":{"name":"get_time"}},
              "parallel_tool_calls":false
            }
        """.trimIndent())
        val upstream = upstreamChatRequest(payload) { true }
        assertEquals("get_time", upstream.getJSONArray("tools").getJSONObject(0).getJSONObject("function").getString("name"))
        assertEquals("function", upstream.getJSONObject("tool_choice").getString("type"))
        assertFalse(upstream.getBoolean("parallel_tool_calls"))
        assertEquals("tools", assertThrows(InvalidChatParameter::class.java) {
            upstreamChatRequest(payload) { false }
        }.parameter)
    }

    @Test fun rejectsUnsupportedTopLevelFieldsAndRemoteImages() {
        val unknown = JSONObject("""{"service_tier":"priority"}""")
        assertEquals("service_tier", assertThrows(InvalidChatParameter::class.java) {
            upstreamChatRequest(unknown) { true }
        }.parameter)
        val remote = JSONObject("""
            {"messages":[{"role":"user","content":[{"type":"image_url","image_url":{"url":"https://example.com/image.jpg"}}]}]}
        """.trimIndent())
        assertEquals("messages", assertThrows(InvalidChatParameter::class.java) {
            upstreamChatRequest(remote) { true }
        }.parameter)
    }
}
