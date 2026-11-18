package com.uptimeprep.app.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.core.http.StreamResponse
import com.anthropic.errors.AnthropicInvalidDataException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.helpers.MessageAccumulator
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.Message
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.RawMessageStreamEvent
import com.anthropic.models.messages.StopReason
import com.uptimeprep.app.content.OpenAnswer
import com.uptimeprep.app.data.Story
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Duration
import java.util.concurrent.atomic.AtomicReference

@Serializable
data class AnswerFeedback(
    /** Indices of the rubric key points the answer covered. */
    val covered: List<Int>,
    val score: Int,
    val strengths: String,
    val improvements: String,
)

@Serializable
data class StarScores(val situation: Int, val task: Int, val action: Int, val result: Int, val reflection: Int)

@Serializable
data class StoryFeedback(
    val scores: StarScores,
    val overall: Int,
    val feedback: String,
    val followUps: List<String>,
)

class CoachException(message: String) : Exception(message)

/**
 * Optional AI interview coach backed by Claude. Every call is a single streamed request with a
 * JSON-schema constrained response; cancelling the calling coroutine closes the stream.
 */
class Coach(
    private val apiKey: String,
    /** Overrides the API endpoint; tests point it at a local fake. */
    private val baseUrl: String? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun gradeAnswer(exercise: OpenAnswer, answer: String): AnswerFeedback {
        val rubric = exercise.keyPoints.mapIndexed { i, p -> "$i. $p" }.joinToString("\n")
        val prompt = """
            Interview question:
            ${exercise.prompt}

            Rubric key points (index. point):
            $rubric

            Reference answer (for calibration, the candidate need not match its wording):
            ${exercise.modelAnswer}

            Candidate's answer:
            <answer>
            $answer
            </answer>

            Grade the candidate's answer. "covered" lists the indices of rubric points the answer
            genuinely addresses (substance, not keywords). "score" is 0-100 for how this answer would
            land in a senior-level interview. "strengths" and "improvements" are 1-3 short, specific
            sentences each, addressed to the candidate as "you".
        """.trimIndent()
        val schema = objectSchema(
            "covered" to mapOf("type" to "array", "items" to mapOf("type" to "integer")),
            "score" to mapOf("type" to "integer"),
            "strengths" to mapOf("type" to "string"),
            "improvements" to mapOf("type" to "string"),
        )
        val result = json.decodeFromString(AnswerFeedback.serializer(), ask(prompt, schema))
        return result.copy(covered = result.covered.filter { it in exercise.keyPoints.indices }.distinct())
    }

    suspend fun reviewStory(story: Story, question: String?): StoryFeedback {
        val prompt = """
            ${if (question != null) "The candidate plans to use this story to answer: \"$question\"\n" else ""}
            Candidate's STAR story, titled "${story.title}" (competencies: ${story.competencies.joinToString().ifEmpty { "unspecified" }}):
            <story>
            Situation: ${story.situation}
            Task: ${story.task}
            Action: ${story.action}
            Result: ${story.result}
            Reflection: ${story.reflection}
            </story>

            Score each STAR part 1-5 for a senior DevOps/SRE/Platform Engineer interview (5 = excellent:
            concise context, clear personal ownership, specific "I" actions with technical depth and
            trade-offs, quantified results, genuine reflection). "overall" is 1-5. "feedback" is a short
            paragraph of the most important improvements, addressed to the candidate as "you".
            ${if (question != null) "Also judge how well the story fits the question." else ""}
            "followUps" lists 3 probing follow-up questions an interviewer would likely ask.
        """.trimIndent()
        val int = mapOf("type" to "integer")
        val schema = objectSchema(
            "scores" to objectSchema(
                "situation" to int, "task" to int, "action" to int, "result" to int, "reflection" to int,
            ),
            "overall" to int,
            "feedback" to mapOf("type" to "string"),
            "followUps" to mapOf("type" to "array", "items" to mapOf("type" to "string")),
        )
        return json.decodeFromString(StoryFeedback.serializer(), ask(prompt, schema))
    }

    private suspend fun ask(prompt: String, schema: Map<String, Any>): String = withContext(Dispatchers.IO) {
        val client = AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofMinutes(3))
            .let { b -> baseUrl?.let(b::baseUrl) ?: b }
            .build()
        try {
            val params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(16000L)
                .system(SYSTEM_PROMPT)
                .outputConfig(
                    OutputConfig.builder()
                        .effort(OutputConfig.Effort.MEDIUM)
                        .format(
                            JsonOutputFormat.builder()
                                .schema(JsonOutputFormat.Schema.builder()
                                    .putAllAdditionalProperties(schema.mapValues { JsonValue.from(it.value) })
                                    .build())
                                .build(),
                        )
                        .build(),
                )
                // Re-run on Anthropic's recommended fallback model if a safety classifier declines.
                .putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
                .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
                .addUserMessage(prompt)
                .build()
            val message = streamMessage(client, params)
            when (message.stopReason().orElse(null)) {
                StopReason.REFUSAL -> throw CoachException("The coach declined to grade this. Try rephrasing.")
                StopReason.MAX_TOKENS -> throw CoachException("The coach's reply was cut off. Please try again.")
                else -> Unit
            }
            message.content().firstNotNullOfOrNull { block -> block.text().orElse(null)?.text() }
                ?: throw CoachException("The coach returned no feedback.")
        } catch (e: UnauthorizedException) {
            throw CoachException("Invalid API key. Check it in Settings.")
        } catch (e: PermissionDeniedException) {
            throw CoachException("This API key isn't allowed to use $MODEL.")
        } catch (e: RateLimitException) {
            throw CoachException("Rate limited by the API. Wait a moment and retry.")
        } catch (e: AnthropicServiceException) {
            throw CoachException("API error ${e.statusCode()}. Please try again later.")
        } catch (e: AnthropicIoException) {
            throw CoachException("Network error. Check your connection.")
        } catch (e: AnthropicInvalidDataException) {
            throw CoachException("The coach sent an unexpected reply. Please try again.")
        } finally {
            client.close()
        }
    }

    /**
     * Streams the reply on an IO thread. A blocking SDK call can't be cancelled (neither thread
     * interrupts nor future cancellation reach the socket), but closing the stream response does.
     */
    private suspend fun streamMessage(client: AnthropicClient, params: MessageCreateParams): Message =
        suspendCancellableCoroutine { cont ->
            val stream = AtomicReference<StreamResponse<RawMessageStreamEvent>?>()
            cont.invokeOnCancellation { stream.get()?.close() }
            Dispatchers.IO.asExecutor().execute {
                val result = runCatching {
                    client.messages().createStreaming(params).use { response ->
                        stream.set(response)
                        if (cont.isCancelled) response.close()
                        val accumulator = MessageAccumulator.create()
                        response.stream().forEach { accumulator.accumulate(it) }
                        accumulator.message()
                    }
                }
                // Ignored once the caller has been cancelled.
                cont.resumeWith(result)
            }
        }

    private fun objectSchema(vararg props: Pair<String, Any>): Map<String, Any> = mapOf(
        "type" to "object",
        "properties" to props.toMap(),
        "required" to props.map { it.first },
        "additionalProperties" to false,
    )

    companion object {
        const val MODEL = "claude-opus-5-5"
        private const val SYSTEM_PROMPT =
            "You are an experienced interviewer for senior DevOps, SRE and Platform Engineering roles " +
                "at top tech companies. You give candid, specific, encouraging feedback that helps " +
                "candidates improve their interview answers. Judge substance and seniority signals " +
                "(trade-offs, ownership, scope, measurable impact), not keywords."
    }
}
