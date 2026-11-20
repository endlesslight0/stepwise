package com.uptimeprep.app.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.uptimeprep.app.content.OpenAnswer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.InputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Runs the coach inside the R8-minified app (the `minified` build type) against a local fake of
 * the streaming Messages API. It guards the shrinker rules: if R8 strips something Jackson or
 * Kotlin reflection needs, parsing a real-shaped reply fails here instead of on a phone.
 */
@RunWith(AndroidJUnit4::class)
class MinifiedCoachTest {
    private fun event(type: String, data: String) = "event: $type\ndata: $data\n\n"

    private fun reply(text: String): String {
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
        return listOf(
            event("message_start", """{"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","content":[],"model":"${Coach.MODEL}","stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":1,"cache_creation_input_tokens":0,"cache_read_input_tokens":0}}}"""),
            event("content_block_start", """{"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}"""),
            event("content_block_delta", """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"$escaped"}}"""),
            event("content_block_stop", """{"type":"content_block_stop","index":0}"""),
            event("message_delta", """{"type":"message_delta","delta":{"stop_reason":"end_turn","stop_sequence":null},"usage":{"input_tokens":10,"output_tokens":30,"cache_creation_input_tokens":0,"cache_read_input_tokens":0}}"""),
            event("message_stop", """{"type":"message_stop"}"""),
        ).joinToString("")
    }

    private fun readRequest(input: InputStream) {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
        val length = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        repeat(length) { input.read() }
    }

    private fun serveOnce(server: ServerSocket, body: String) = thread(isDaemon = true) {
        server.accept().use { socket ->
            readRequest(socket.getInputStream())
            socket.getOutputStream().apply {
                write("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n$body".toByteArray())
                flush()
            }
        }
    }

    @Test fun answerFeedbackParsesInTheMinifiedApp() = runBlocking {
        ServerSocket(0).use { server ->
            serveOnce(server, reply("""{"covered":[0],"score":72,"strengths":"Clear","improvements":"Mention accounting"}"""))
            val question = OpenAnswer("Explain cgroups", listOf("limits", "accounting", "isolation"), "model answer")

            val feedback = Coach("test-key", baseUrl = "http://127.0.0.1:${server.localPort}").gradeAnswer(question, "cgroups limit resources")

            assertEquals(AnswerFeedback(listOf(0), 72, "Clear", "Mention accounting"), feedback)
        }
    }
}
