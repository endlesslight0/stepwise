package com.uptimeprep.app.ai

import com.uptimeprep.app.content.Criterion
import com.uptimeprep.app.content.Level
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.content.Rubric
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Drives [Coach] against a fake Messages API on localhost that streams server-sent events. */
class CoachTest {
    private val question = OpenAnswer("Explain cgroups", listOf("limits", "accounting"), "model answer")

    private fun event(type: String, data: String) = "event: $type\ndata: $data\n\n"

    private fun reply(text: String) = listOf(
        event("message_start", """{"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","content":[],"model":"${Coach.MODEL}","stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":1,"cache_creation_input_tokens":0,"cache_read_input_tokens":0}}}"""),
        event("content_block_start", """{"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}"""),
        event("content_block_delta", """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":${JsonPrimitive(text)}}}"""),
        event("content_block_stop", """{"type":"content_block_stop","index":0}"""),
        event("message_delta", """{"type":"message_delta","delta":{"stop_reason":"end_turn","stop_sequence":null},"usage":{"input_tokens":10,"output_tokens":30,"cache_creation_input_tokens":0,"cache_read_input_tokens":0}}"""),
        event("message_stop", """{"type":"message_stop"}"""),
    ).joinToString("")

    /** Body of the last request [serve] received. */
    private val requestBody = CompletableFuture<String>()

    /** Serves one request: sends the response head and [body], then keeps the socket open unless [close]. */
    private fun serve(server: ServerSocket, body: String, close: Boolean): CompletableFuture<Socket> {
        val accepted = CompletableFuture<Socket>()
        thread(isDaemon = true) {
            val socket = server.accept()
            accepted.complete(socket)
            requestBody.complete(readRequest(socket.getInputStream()))
            val out = socket.getOutputStream()
            out.write("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n$body".toByteArray())
            out.flush()
            if (close) socket.close()
        }
        return accepted
    }

    private fun readRequest(input: InputStream): String {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
        val length = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        return String(input.readNBytes(length), Charsets.UTF_8)
    }

    @Test fun `a streamed reply is parsed into answer feedback`() = runBlocking {
        ServerSocket(0).use { server ->
            serve(server, reply("""{"covered":[0],"score":72,"strengths":"Clear","improvements":"Mention accounting"}"""), close = true)

            val feedback = Coach("test-key", baseUrl = "http://127.0.0.1:${server.localPort}").gradeAnswer(question, "cgroups limit resources")

            assertEquals(AnswerFeedback(listOf(0), 72, "Clear", "Mention accounting"), feedback)
        }
    }

    @Test fun `cancelling a request closes the connection instead of waiting for the reply`() = runBlocking {
        ServerSocket(0).use { server ->
            val accepted = serve(server, reply("").substringBefore("event: content_block_start"), close = false)
            val request = async(Dispatchers.IO) { Coach("test-key", baseUrl = "http://127.0.0.1:${server.localPort}").gradeAnswer(question, "x") }
            val socket = accepted.get(10, TimeUnit.SECONDS)
            Thread.sleep(500)

            request.cancel()

            socket.soTimeout = 5_000
            val closedByClient = try { socket.getInputStream().read() == -1 } catch (e: SocketTimeoutException) { false }
            assertTrue("client kept the connection open after cancel", closedByClient)
            assertTrue(request.isCancelled)
        }
    }

    private val letter = OpenAnswer(
        prompt = "Antworten Sie Ihrer Freundin Anna.",
        keyPoints = listOf("Dank", "Termin", "Vorschlag", "Frage"),
        modelAnswer = "Liebe Anna, …",
        grading = Rubric(
            "Schreiben",
            listOf(
                Criterion("Berücksichtigung der Leitpunkte", listOf(Level("A", 5, ""), Level("B", 3, ""), Level("C", 1, ""), Level("D", 0, "")), fromKeyPoints = true),
                Criterion("Formale Richtigkeit", listOf(Level("A", 5, ""), Level("B", 3, ""), Level("C", 1, ""), Level("D", 0, ""))),
                Criterion("Aussprache", listOf(Level("A", 3, ""), Level("B", 2, "")), selfRated = true),
            ),
            bonuses = listOf("Sprachliche Vielfalt"),
        ),
    )

    @Test fun `a rubric reply is parsed into a rating per criterion, in the course's voice`() = runBlocking {
        ServerSocket(0).use { server ->
            serve(server, reply("""{"covered":[0,1,2,7],"levels":[1,9,0],"bonuses":[0,3],"strengths":"Gut","improvements":"Mehr Konnektoren",""" +
                """"corrections":[{"original":"Ich habe gegeht","corrected":"Ich bin gegangen","note":"Perfekt mit sein"}]}"""), close = true)

            val feedback = Coach("test-key", baseUrl = "http://127.0.0.1:${server.localPort}", role = "Sie sind telc-Prüferin.")
                .gradeWithRubric(letter, "Liebe Anna, …", language = "de")

            // Out-of-range indices are dropped or clamped rather than trusted; pronunciation is left to the learner.
            assertEquals(listOf(0, 1, 2), feedback.covered)
            assertEquals(listOf(1, 3, -1), feedback.levels)
            assertEquals(listOf(0), feedback.bonuses)
            assertEquals(listOf(Correction("Ich habe gegeht", "Ich bin gegangen", "Perfekt mit sein")), feedback.corrections)
            val sent = requestBody.get(5, TimeUnit.SECONDS)
            assertTrue("course role not sent", "telc-Prüferin" in sent)
            assertTrue("criteria not sent", "Formale Richtigkeit" in sent)
        }
    }
}
