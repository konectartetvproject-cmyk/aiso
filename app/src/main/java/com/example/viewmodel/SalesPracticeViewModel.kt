package com.example.viewmodel

import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class SalesState(
    val isConfiguring: Boolean = true,
    val contextInfo: String = "",
    val isRecording: Boolean = false,
    val isWaitingForAI: Boolean = false,
    val chatHistory: List<CSChatMessage> = emptyList(),
    val isFinished: Boolean = false,
    val feedback: String? = null
)

class SalesPracticeViewModel : ViewModel() {
    private val _state = MutableStateFlow(SalesState())
    val state: StateFlow<SalesState> = _state.asStateFlow()
    private var tts: TextToSpeech? = null

    fun updateContextInfo(info: String) {
        _state.update { it.copy(contextInfo = info) }
    }

    fun startPractice() {
        _state.update {
            it.copy(
                isConfiguring = false,
                isFinished = false,
                chatHistory = listOf(),
                feedback = null
            )
        }
        triggerAIResponse()
    }

    fun toggleRecording() {
        _state.update { it.copy(isRecording = !it.isRecording) }
    }

    fun onUserSpeechResult(text: String, bitmap: Bitmap?) {
        if (text.isBlank()) return

        _state.update {
            val newHistory = it.chatHistory + CSChatMessage(role = "user", text = text)
            it.copy(chatHistory = newHistory, isRecording = false, isWaitingForAI = true)
        }
        triggerAIResponse(bitmap)
    }

    private fun triggerAIResponse(bitmap: Bitmap? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isWaitingForAI = true) }
            try {
                val curr = _state.value
                val historyPairs = curr.chatHistory.map { it.role to it.text }
                val salesContext = curr.contextInfo.ifBlank {
                    "Venta consultiva de un servicio o producto de alto valor ante un comprador analítico."
                }

                val aiText = runCatching {
                    val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                    val transcript = historyPairs.joinToString("\n") { (role, msg) ->
                        if (role == "user") "Vendedor: $msg" else "Prospecto: $msg"
                    }
                    val prompt = if (historyPairs.isEmpty()) {
                        """
                        Actúa como un cliente potencial (prospecto) en un simulador de Práctica de Ventas y Negociación.
                        Producto o escenario de venta: "$salesContext".
                        Inicia la conversación en primera persona preguntando por la propuesta de valor y planteando una primera inquietud realista (máximo 2 oraciones). No pongas prefijos como "Prospecto:".
                        """.trimIndent()
                    } else {
                        """
                        Estás interpretando a un cliente potencial (prospecto) en un entrenamiento de Ventas Persuasivas basado en 'Los secretos del orador exitoso'.
                        Producto o escenario de venta: "$salesContext".
                        Historial de la conversación:
                        $transcript
                        
                        Responde en primera persona al último argumento del Vendedor (máximo 2 a 3 oraciones).
                        ${if (bitmap != null) "Observa también la seguridad escénica y lenguaje no verbal del vendedor en la imagen adjunta." else ""}
                        Plantea objeciones realistas (retorno de inversión, precio, garantías o implementación) o muestra interés de cierre si el vendedor fue claro y persuasivo. No incluyas etiquetas como "Prospecto:".
                        """.trimIndent()
                    }

                    val response = withTimeout(35_000L) {
                        if (bitmap != null) {
                            model.generateContent(
                                content {
                                    image(bitmap)
                                    text(prompt)
                                }
                            )
                        } else {
                            model.generateContent(prompt)
                        }
                    }
                    response.text?.trim()?.takeIf { it.isNotBlank() }
                }.getOrNull() ?: if (historyPairs.isEmpty()) {
                    "Hola, he escuchado sobre su propuesta comercial (${curr.contextInfo.ifBlank { "su servicio" }}). ¿De qué se trata exactamente y qué retorno o beneficio concreto me ofrece?"
                } else {
                    AisoOfflineEngine.generateCustomerRoleplayTurn(historyPairs, isSales = true)
                }

                _state.update {
                    it.copy(
                        chatHistory = it.chatHistory + CSChatMessage(role = "model", text = aiText),
                        isWaitingForAI = false
                    )
                }
                speak(aiText)
            } catch (e: Exception) {
                e.printStackTrace()
                _state.update { it.copy(isWaitingForAI = false) }
            }
        }
    }

    fun finishPractice() {
        _state.update { it.copy(isFinished = true, isWaitingForAI = true) }
        viewModelScope.launch {
            try {
                val curr = _state.value
                val historyPairs = curr.chatHistory.map { it.role to it.text }
                val feedback = runCatching {
                    if (historyPairs.isEmpty()) null else {
                        val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                        val transcript = historyPairs.joinToString("\n") { (role, msg) ->
                            if (role == "user") "Vendedor (Usuario): $msg" else "Prospecto (IA): $msg"
                        }
                        val prompt = """
                            Eres AISO IA, mentor experto en ventas consultivas, oratoria persuasiva y manejo de objeciones ('Los secretos del orador exitoso').
                            Evalúa la siguiente práctica de Ventas.
                            Contexto del producto/servicio: "${curr.contextInfo.ifBlank { "Propuesta comercial general" }}"
                            
                            Transcripción de la negociación:
                            $transcript
                            
                            Entrega un informe ejecutivo en español con:
                            1. Puntuación Persuasiva Global (0 a 100%) evaluando la Trinidad de la Influencia en ventas.
                            2. Fortalezas demostradas en la propuesta de valor y manejo de objeciones.
                            3. Oportunidades de mejora y una técnica práctica de cierre o reencuadre retórico del libro para duplicar su efectividad.
                        """.trimIndent()
                        withTimeout(40_000L) {
                            model.generateContent(prompt).text?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                }.getOrNull() ?: AisoOfflineEngine.evaluateCustomerRoleplay(historyPairs, isSales = true)

                _state.update { it.copy(feedback = feedback, isWaitingForAI = false) }
            } catch (e: Exception) {
                e.printStackTrace()
                val historyPairs = _state.value.chatHistory.map { it.role to it.text }
                _state.update {
                    it.copy(
                        feedback = AisoOfflineEngine.evaluateCustomerRoleplay(historyPairs, isSales = true),
                        isWaitingForAI = false
                    )
                }
            }
        }
    }

    fun setTts(textToSpeech: TextToSpeech) {
        tts = textToSpeech
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    override fun onCleared() {
        tts?.shutdown()
        super.onCleared()
    }
}
