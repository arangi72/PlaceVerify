package `in`.cloudignite.placeverify.data.ai

import android.content.Context
import android.util.Log
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.DateUtils
import `in`.cloudignite.placeverify.core.common.DispatcherProvider
import `in`.cloudignite.placeverify.core.common.NoticeValidator
import `in`.cloudignite.placeverify.domain.model.NoticeAnalysis
import `in`.cloudignite.placeverify.domain.model.NoticeInput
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.TimeZone

class GeminiNoticeAnalyzer(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val modelNameProvider: () -> String = { NoticePrompt.DEFAULT_AI_MODEL_NAME }
) {
    private val appContext = context.applicationContext

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.1f
                responseMimeType = "application/json"
                responseSchema = NoticeSchema.extractionSchema
                // Shared with internal thinking tokens; avoids ResponseStoppedException truncation
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(NoticePrompt.SYSTEM_INSTRUCTION)
            }
        )

    private val primaryModel by lazy {
        val resolvedName = NoticePrompt.resolveFreeModelName(modelNameProvider())
        // gemini-4-hydrogen and gemini-3.8-flash require ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        // gemini-3.5-flash-lite supports ThinkingLevel.MINIMAL.
        val level = if (resolvedName == NoticePrompt.FALLBACK_AI_MODEL_NAME) {
            ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }
        createModel(modelName = resolvedName, level = level)
    }

    private val fallbackModel by lazy {
        val primaryName = NoticePrompt.resolveFreeModelName(modelNameProvider())
        if (primaryName == NoticePrompt.FALLBACK_AI_MODEL_NAME) {
            createModel(modelName = NoticePrompt.DEFAULT_AI_MODEL_NAME, level = ThinkingLevel.LOW)
        } else {
            createModel(modelName = NoticePrompt.FALLBACK_AI_MODEL_NAME, level = ThinkingLevel.MINIMAL)
        }
    }

    suspend fun analyzeNotice(input: NoticeInput): AppResult<NoticeAnalysis> = withContext(dispatchers.io) {
        try {
            val requestContent = buildRequestContent(input)
                ?: return@withContext AppResult.Error(validateInputError(input))

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return@withContext AppResult.Error(
                    "Gemini returned an empty response. Please retry or fill the form manually."
                )
            }

            val rawDto = NoticeSchema.parseJson(jsonString)
            val validated = NoticeValidator.postValidateExtraction(rawDto)
            AppResult.Success(validated)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Notice analysis timed out after primary and fallback attempts", e)
            AppResult.Error(
                "AI analysis timed out. Please check your connection and try again, or fill the form manually.",
                e
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Notice analysis failed", e)
            AppResult.Error(mapFriendlyAiError(e), e)
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary free model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary free model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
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

    private fun validateInputError(input: NoticeInput): String = when (input) {
        is NoticeInput.Image -> "Image exceeds the 10 MB size limit."
        is NoticeInput.Pdf -> "PDF exceeds the 10 MB size limit."
        is NoticeInput.Document -> if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) {
            "Document exceeds the 10 MB size limit."
        } else {
            "Unsupported document type. Please upload an Image, PDF, DOCX, or TXT file."
        }
        is NoticeInput.PastedText -> if (input.text.trim().isEmpty()) {
            "Please enter or paste notice text before analyzing."
        } else {
            "Pasted text exceeds the 20,000 character limit."
        }
    }

    private fun buildRequestContent(input: NoticeInput): Content? {
        val todayIso = DateUtils.todayIsoString()
        val tzId = TimeZone.getDefault().id
        val userPrompt = NoticePrompt.buildUserContextMessage(todayIso, tzId)

        return when (input) {
            is NoticeInput.Image -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) return null
                val bitmap = FileTextExtractor.loadAndDownscaleBitmap(appContext, input.uri)
                content {
                    image(bitmap)
                    text(userPrompt)
                }
            }
            is NoticeInput.Pdf -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) return null
                val pdfBytes = FileTextExtractor.readPdfBytes(appContext, input.uri)
                content {
                    inlineData(pdfBytes, "application/pdf")
                    text(userPrompt)
                }
            }
            is NoticeInput.Document -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) return null
                val lowerName = input.displayName.lowercase()
                val extractedText = when {
                    input.mimeType.contains("wordprocessingml", ignoreCase = true) ||
                        lowerName.endsWith(".docx") -> {
                        FileTextExtractor.extractDocxText(appContext, input.uri)
                    }
                    input.mimeType.startsWith("text/", ignoreCase = true) ||
                        lowerName.endsWith(".txt") -> {
                        FileTextExtractor.readPlainText(appContext, input.uri)
                    }
                    else -> return null
                }
                content {
                    text("$userPrompt\n\n--- BEGIN NOTICE TEXT ---\n$extractedText\n--- END NOTICE TEXT ---")
                }
            }
            is NoticeInput.PastedText -> {
                val trimmed = input.text.trim()
                if (trimmed.isEmpty() || trimmed.length > FileTextExtractor.MAX_TEXT_LENGTH) return null
                content {
                    text("$userPrompt\n\n--- BEGIN NOTICE TEXT ---\n$trimmed\n--- END NOTICE TEXT ---")
                }
            }
        }
    }

    private fun mapFriendlyAiError(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            msg.contains("deactivated", ignoreCase = true) ||
                msg.contains("enforce Firebase App Check", ignoreCase = true) ->
                "Firebase AI Logic is deactivated until App Check is enforced in Firebase Console (Build → App Check → APIs → Firebase AI Logic → Enforce)."
            msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                "App Check verification failed (${error.localizedMessage ?: "HTTP 403"}). Ensure App Check is enforced and your app/debug token is registered in Firebase Console."
            msg.contains("quota", ignoreCase = true) || msg.contains("429") ->
                "Free-tier AI quota is temporarily busy. Please wait a moment and retry, or fill the form manually."
            msg.contains("network", ignoreCase = true) || msg.contains("Unable to resolve host", ignoreCase = true) ->
                "Network error while contacting Gemini AI. Please check your internet connection."
            msg.contains("safety", ignoreCase = true) || msg.contains("blocked", ignoreCase = true) ->
                "The notice content was flagged by safety filters. You can fill the form manually."
            msg.contains("not found", ignoreCase = true) || msg.contains("404") ->
                "The AI model could not be reached (${error.localizedMessage ?: "404"}). Please retry or fill manually."
            else ->
                error.localizedMessage ?: "Could not analyze notice with AI. You can retry or fill the form manually."
        }
    }

    private companion object {
        const val TAG = "GeminiNoticeAnalyzer"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
