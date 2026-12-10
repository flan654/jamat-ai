package com.example.data.remote

import android.util.Log
import com.example.data.model.OpenSourceModel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.IOException

data class ChatMessageDto(
    val role: String,
    val content: String
)

/**
 * Routes Jamat AI's Moroccan Darija conversations through Firebase AI Logic (`Firebase.ai`)
 * with explicit ThinkingLevel configuration, streaming responses, and split-timeout transient
 * failover from `gemini-4-hydrogen` / `gemini-3.8-flash` to `gemini-3.5-flash-lite`.
 */
class OpenSourceAiService {

    private val defaultBasePrimary by lazy {
        createModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemPrompt = null,
            temperature = 0.45f
        )
    }

    private val defaultBaseFallback by lazy {
        createModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemPrompt = null,
            temperature = 0.45f
        )
    }

    suspend fun fetchAvailableModels(): List<OpenSourceModel> = OpenSourceModel.defaultCatalog

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String?,
        temperature: Float
    ): GenerativeModel {
        val instructionContent: Content? = systemPrompt
            ?.takeIf { it.isNotBlank() }
            ?.let { text -> content { text(text) } }

        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                this.temperature = temperature
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = instructionContent
        )
    }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel {
        return when (modelName) {
            FALLBACK_MODEL -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun completeChat(
        modelId: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.45
    ): Result<String> {
        val chosenPrimary = if (modelId in SUPPORTED_MODELS) modelId else PRIMARY_MODEL
        val systemPrompt = messages.firstOrNull { it.role == "system" }?.content
        val conversationTurns = messages.filter { it.role != "system" }
        val latestUserMessage = conversationTurns.lastOrNull { it.role == "user" }?.content
            ?: return Result.failure(IllegalArgumentException("Message cannot be empty."))

        val historyPairs = if (conversationTurns.size > 1) {
            conversationTurns.dropLast(1).map { msg ->
                val firebaseRole = if (msg.role == "user") "user" else "model"
                content(firebaseRole) { text(msg.content) }
            }
        } else {
            emptyList()
        }

        val floatTemp = temperature.toFloat().coerceIn(0.0f, 1.5f)
        val primaryModel = if (systemPrompt.isNullOrBlank() && chosenPrimary == PRIMARY_MODEL && floatTemp == 0.45f) {
            defaultBasePrimary
        } else {
            createModel(
                modelName = chosenPrimary,
                level = thinkingLevelFor(chosenPrimary),
                systemPrompt = systemPrompt,
                temperature = floatTemp
            )
        }

        val fallbackModel = if (chosenPrimary == FALLBACK_MODEL) {
            primaryModel
        } else if (systemPrompt.isNullOrBlank() && floatTemp == 0.45f) {
            defaultBaseFallback
        } else {
            createModel(
                modelName = FALLBACK_MODEL,
                level = ThinkingLevel.MINIMAL,
                systemPrompt = systemPrompt,
                temperature = floatTemp
            )
        }

        return try {
            val replyText = runWithFallback(
                primary = primaryModel,
                fallback = fallbackModel,
                allowFallback = chosenPrimary != FALLBACK_MODEL
            ) { model ->
                val chat = model.startChat(history = historyPairs)
                val accumulated = StringBuilder()
                chat.sendMessageStream(latestUserMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                    }
                }
                accumulated.toString().trim()
            }

            if (replyText.isNotBlank()) {
                Result.success(replyText)
            } else {
                Result.failure(IOException("Model returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI generation timed out after fallback attempt", e)
            Result.failure(IOException("AI response timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        allowFallback: Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!allowFallback) throw e
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!allowFallback || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    companion object {
        private const val TAG = "FirebaseAiService"
        const val PRIMARY_MODEL = "gemini-4-hydrogen"
        const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private val SUPPORTED_MODELS = setOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash")

        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }
}
