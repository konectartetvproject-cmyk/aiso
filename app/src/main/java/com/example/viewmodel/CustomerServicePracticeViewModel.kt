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

data class CSChatMessage(
    val role: String,
    val text: String
)

data class CustomerServiceState(
    val isConfiguring: Boolean = true,
    val contextInfo: String = "",
    val isRecording: Boolean = false,
    val isWaitingForAI: Boolean = false,
    val chatHistory: List<CSChatMessage> = emptyList(),
    val isFinished: Boolean = false,
    val feedback: String? = null
)

class CustomerServicePracticeViewModel : ViewModel() {
    private val _state = MutableStateFlow(CustomerServiceState())
    val state: StateFlow<CustomerServiceState> = _state.asStateFlow()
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
                val scenarioContext = curr.contextInfo.ifBlank {
                    "Cliente exigente con un reclamo urgente sobre un servicio o producto contratado."
                }

                val aiText = runCatching {
                    val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                    val transcript = historyPairs.joinToString("\n") { (role, msg) ->
                        if (role == "user") "Agente de Atención: $msg" else "Cliente: $msg"
                    }
                    val prompt = if (historyPairs.isEmpty()) {
                        """
                        Actúa como un cliente real en un simulador de entrenamiento de Atención al Cliente.
                        Contexto del caso: "$scenarioContext".
                        Inicia la conversación con tu reclamo o consulta en primera persona (máximo 2 oraciones claras, realistas y con tono desafiante pero profesional). No incluyas etiquetas como "Cliente:".
                        """.trimIndent()
                    } else {
                        """
                        Estás interpretando a un cliente en un simulacro de Atención al Cliente basado en el libro 'Los secretos del orador exitoso'.
                        Contexto del caso: "$scenarioContext".
                        Historial de la conversación:
                        $transcript
                        
                        Responde en primera persona como el cliente al último mensaje del Agente de Atención (máximo 2 a 3 oraciones).
                        ${if (bitmap != null) "También observa la expresión facial y lenguaje corporal del agente en la imagen adjunta para reaccionar sutilmente a su actitud." else ""}
                        Si el agente mostró empatía y dio una solución concreta, baja la tensión; si fue evasivo, exige claridad. No pongas prefijos como "Cliente:".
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
                    "Hola, tengo un inconveniente urgente con el servicio que contraté (${curr.contextInfo.ifBlank { "soporte general" }}) y necesito una solución clara hoy mismo."
                } else {
                    AisoOfflineEngine.generateCustomerRoleplayTurn(historyPairs, isSales = false)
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
                            if (role == "user") "Agente (Usuario): $msg" else "Cliente (IA): $msg"
                        }
                        val prompt = """
                            Eres AISO IA, mentor experto en comunicación persuasiva, desescalada de conflictos e inteligencia emocional ('Los secretos del orador exitoso').
                            Evalúa la siguiente sesión de práctica de Atención al Cliente.
                            Contexto configurado: "${curr.contextInfo.ifBlank { "Caso general de soporte y atención" }}"
                            
                            Transcripción del diálogo:
                            $transcript
                            
                            Brinda una evaluación estructurada en español con:
                            1. Puntuación Global (0 a 100%) en la Trinidad de la Influencia (Autocontrol Intrapersonal, Empatía Interpersonal y Gestión Emocional).
                            2. Aciertos clave del usuario al manejar al cliente.
                            3. Qué mejorar y un ejercicio práctico del libro (como respiración de caja o técnica del puente empático) para su próxima atención.
                        """.trimIndent()
                        withTimeout(40_000L) {
                            model.generateContent(prompt).text?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                }.getOrNull() ?: AisoOfflineEngine.evaluateCustomerRoleplay(historyPairs, isSales = false)

                _state.update { it.copy(feedback = feedback, isWaitingForAI = false) }
            } catch (e: Exception) {
                e.printStackTrace()
                val historyPairs = _state.value.chatHistory.map { it.role to it.text }
                _state.update {
                    it.copy(
                        feedback = AisoOfflineEngine.evaluateCustomerRoleplay(historyPairs, isSales = false),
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
