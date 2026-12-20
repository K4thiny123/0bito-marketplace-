package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GearConstants
import com.example.data.Product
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "ObitoAiViewModel"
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
    "deadline exceeded"
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false
)

sealed interface AiInputState {
    data object Idle : AiInputState
    data object Loading : AiInputState
    data class Streaming(val messageId: String) : AiInputState
    data class Error(val message: String) : AiInputState
}

class AiAssistantViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            "You are Obito AI, the friendly official fishing gear assistant inside the Obito Marketplace Android app in the Philippines. " +
                "Reply warmly, concisely, and helpfully in the same language the user uses (Tagalog, Taglish, or English). " +
                "Always recommend real products from the Live Store Catalog provided in each message when relevant, mentioning their exact product titles and PHP prices. " +
                "For ordering help: buyers tap Add to Cart, go to the Cart tab, fill in name/phone/address, and choose COD, Bank Transfer, or GCash QR (requires entering the 6+ char GCash Reference No. for instant auto-approval, and the seller verifies it in GCash before shipping). " +
                "Never invent fake discounts or fake products outside the catalog. Keep replies crisp, structured, and easy to read on a mobile screen."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency responsive.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _inputState = MutableStateFlow<AiInputState>(AiInputState.Idle)
    val inputState: StateFlow<AiInputState> = _inputState.asStateFlow()

    private var lastPrompt: String? = null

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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun buildCatalogSnapshot(products: List<Product>): String {
        if (products.isEmpty()) return "Store catalog is currently loading."
        return products.take(20).joinToString("\n") { p ->
            "- ${p.title} | ${p.category} | ${GearConstants.formatPhp(p.pricePhp)} | Stock: ${p.stock} | ${p.specs.ifBlank { p.condition }}"
        }
    }

    fun sendMessage(rawQuestion: String, catalogProducts: List<Product>, storeName: String) {
        val question = rawQuestion.trim()
        if (question.isBlank() || _inputState.value is AiInputState.Loading || _inputState.value is AiInputState.Streaming) {
            return
        }
        lastPrompt = question

        val userMsg = AiChatMessage(isUser = true, text = question)
        val aiMsgId = UUID.randomUUID().toString()
        val placeholderAiMsg = AiChatMessage(id = aiMsgId, isUser = false, text = "", isStreaming = true)

        _messages.value = _messages.value + userMsg + placeholderAiMsg
        _inputState.value = AiInputState.Loading

        val groundedPrompt = buildString {
            appendLine("Store Name: $storeName")
            appendLine("Live Store Catalog:")
            appendLine(buildCatalogSnapshot(catalogProducts))
            appendLine()
            appendLine("Buyer Question: $question")
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(groundedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val updatedText = buffer.toString()
                            _inputState.value = AiInputState.Streaming(aiMsgId)
                            _messages.value = _messages.value.map { msg ->
                                if (msg.id == aiMsgId) {
                                    msg.copy(text = updatedText, isStreaming = true, isError = false)
                                } else msg
                            }
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(groundedPrompt) })
                    chatHistory.add(content("model") { text(replyText) })
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == aiMsgId) {
                            msg.copy(text = replyText, isStreaming = false, isError = false)
                        } else msg
                    }
                    _inputState.value = AiInputState.Idle
                } else {
                    val emptyErr = "Obito AI returned an empty answer. Please try again."
                    markErrorMessage(aiMsgId, emptyErr)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI streaming timed out after fallback", e)
                markErrorMessage(aiMsgId, "Connection timed out. Please check your internet and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat failed", e)
                val friendly = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach Obito AI right now. Please retry."
                markErrorMessage(aiMsgId, friendly)
            }
        }
    }

    fun retryLastMessage(catalogProducts: List<Product>, storeName: String) {
        val retryText = lastPrompt ?: return
        _messages.value = _messages.value.dropLastWhile { it.isError || (it.isUser && it.text == retryText) }
        _inputState.value = AiInputState.Idle
        sendMessage(retryText, catalogProducts, storeName)
    }

    fun clearChat() {
        chatHistory.clear()
        _messages.value = emptyList()
        _inputState.value = AiInputState.Idle
        lastPrompt = null
    }

    private fun markErrorMessage(aiMsgId: String, errorMessage: String) {
        _messages.value = _messages.value.map { msg ->
            if (msg.id == aiMsgId) {
                msg.copy(text = errorMessage, isStreaming = false, isError = true)
            } else msg
        }
        _inputState.value = AiInputState.Error(errorMessage)
    }
}
