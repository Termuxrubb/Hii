package com.example.game.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "GeminiWorldService"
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

data class GeneratedMissionSpec(
    val title: String,
    val briefing: String,
    val rewardCash: Int,
    val timeLimitSec: Int,
    val wantedRisk: Int,
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val label: String) : AiUiState
    data class Streaming(val title: String, val text: String) : AiUiState
    data class Success(val title: String, val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

/**
 * Live world intelligence powered by Firebase AI Logic (keyless App Check attestation).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) for transient rate limits / timeouts.
 */
class GeminiWorldService {

    private val missionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy 3-5 word open-world driving mission title"),
            "briefing" to Schema.string(description = "One or two crisp sentences describing the urgent delivery or street objective"),
            "rewardCash" to Schema.integer(description = "Cash reward between 250 and 2500"),
            "timeLimitSec" to Schema.integer(description = "Time limit in seconds between 45 and 120"),
            "wantedRisk" to Schema.integer(description = "Police heat risk 0 to 3"),
        ),
    )

    private fun missionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = missionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMissionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = missionConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You are the dynamic mission director for Metro Drive, a realistic open-world city driving game. Keep copy grounded, crisp, and exciting.")
            },
        )
    }

    private val fallbackMissionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = missionConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are the dynamic mission director for Metro Drive, a realistic open-world city driving game. Keep copy grounded, crisp, and exciting.")
            },
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text("You are a lifelike in-world voice for Metro Drive (pedestrian, radio DJ, or local shop guide). Reply in 1-3 short, natural sentences. No markdown or bullet lists.")
            },
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text("You are a lifelike in-world voice for Metro Drive (pedestrian, radio DJ, or local shop guide). Reply in 1-3 short, natural sentences. No markdown or bullet lists.")
            },
        )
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateMission(
        districtName: String,
        streetName: String,
        targetShopName: String,
        targetShopCategory: String,
        distanceMeters: Int,
        weather: String,
        hour: Float,
    ): GeneratedMissionSpec {
        val prompt = """
            Create a spontaneous open-world driving mission in $districtName.
            Current street: $streetName. Time: ${hour.toInt()}:00. Weather: $weather.
            Target real-world destination: $targetShopName ($targetShopCategory), about ${distanceMeters}m away.
            Keep title punchy (3-5 words) and briefing 1-2 short action sentences.
        """.trimIndent()

        val rawJson = runWithFallback(primaryMissionModel, fallbackMissionModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val obj = JSONObject(rawJson)
        return GeneratedMissionSpec(
            title = obj.optString("title", "Express Drop").take(38),
            briefing = obj.optString("briefing", "Race to $targetShopName before the clock runs out.").take(180),
            rewardCash = obj.optInt("rewardCash", 850).coerceIn(250, 2500),
            timeLimitSec = obj.optInt("timeLimitSec", 75).coerceIn(45, 120),
            wantedRisk = obj.optInt("wantedRisk", 1).coerceIn(0, 3),
        )
    }

    suspend fun streamNpcReply(
        history: List<Content>,
        userLine: String,
        districtName: String,
        streetName: String,
        nearbyShop: String?,
        weather: String,
        wantedStars: Int,
        onChunk: (String) -> Unit,
    ): String {
        val contextPrompt = buildString {
            append("[Context: Street=$streetName, District=$districtName, Weather=$weather, PoliceHeat=$wantedStars stars")
            if (!nearbyShop.isNullOrBlank()) append(", NearbyShop=$nearbyShop")
            append("] Player says: ").append(userLine)
        }
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val sb = StringBuilder()
            chat.sendMessageStream(contextPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamRadioChatter(
        districtName: String,
        streetName: String,
        speedKmh: Int,
        weather: String,
        wantedStars: Int,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = """
            Give one live FM radio DJ / traffic update line (max 25 words) for a driver on $streetName in $districtName.
            Current speed: $speedKmh km/h. Weather: $weather. Police wanted level: $wantedStars/5.
        """.trimIndent()
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamShopDescription(
        shopName: String,
        category: String,
        districtName: String,
        weather: String,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = """
            Write a vivid, grounded 2-sentence local guide description for "$shopName" ($category) in $districtName during $weather weather.
            Mention what drivers and locals stop here for.
        """.trimIndent()
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }
}
