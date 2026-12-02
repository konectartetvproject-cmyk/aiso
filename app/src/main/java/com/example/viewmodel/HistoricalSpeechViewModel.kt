package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.HistoricalSpeech
import com.example.model.sampleHistoricalSpeeches
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed class HistoricalSpeechState {
    object Idle : HistoricalSpeechState()
    object Analyzing : HistoricalSpeechState()
    data class Feedback(val text: String, val transcription: String) : HistoricalSpeechState()
    data class Error(val message: String) : HistoricalSpeechState()
}

class HistoricalSpeechViewModel : ViewModel() {
    private val _speeches = MutableStateFlow(sampleHistoricalSpeeches)
    val speeches: StateFlow<List<HistoricalSpeech>> = _speeches.asStateFlow()

    private val _currentSpeech = MutableStateFlow<HistoricalSpeech?>(sampleHistoricalSpeeches.firstOrNull())
    val currentSpeech: StateFlow<HistoricalSpeech?> = _currentSpeech.asStateFlow()

    private val _state = MutableStateFlow<HistoricalSpeechState>(HistoricalSpeechState.Idle)
    val state: StateFlow<HistoricalSpeechState> = _state.asStateFlow()

    private val _isGeneratingAi = MutableStateFlow(false)
    val isGeneratingAi: StateFlow<Boolean> = _isGeneratingAi.asStateFlow()

    fun selectSpeech(speechId: String) {
        _currentSpeech.value = _speeches.value.find { it.id == speechId } ?: _speeches.value.firstOrNull()
        _state.value = HistoricalSpeechState.Idle
    }

    fun toggleFavorite(speechId: String) {
        _speeches.value = _speeches.value.map { item ->
            if (item.id == speechId) item.copy(isFavorite = !item.isFavorite) else item
        }
        if (_currentSpeech.value?.id == speechId) {
            _currentSpeech.value = _speeches.value.find { it.id == speechId }
        }
    }

    fun generateHistoricalSpeechWithAi(topicOrSpeaker: String, onCreated: (HistoricalSpeech) -> Unit = {}) {
        val cleanInput = topicOrSpeaker.trim()
        if (cleanInput.isBlank() || _isGeneratingAi.value) return
        _isGeneratingAi.value = true

        viewModelScope.launch {
            try {
                val schema = Schema.obj(
                    mapOf(
                        "title" to Schema.string("Título épico del discurso"),
                        "author" to Schema.string("Nombre del orador histórico o estilo inspirado"),
                        "context" to Schema.string("Contexto histórico o escénico en 2 oraciones"),
                        "excerpt" to Schema.string("Fragmento poderoso del discurso (2 párrafos con alta carga retórica para declamar)"),
                        "category" to Schema.string("Una de: Derechos & Libertad, Innovación & Propósito, Liderazgo & Crisis, Coraje & Acción"),
                        "rhetoricalTechnique" to Schema.string("Técnica retórica principal empleada (ej. Anáfora, Quiasmo, Tríada)"),
                        "stageDirection" to Schema.string("Guía práctica de dirección escénica: pausas, tono de voz y énfasis")
                    )
                )

                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        temperature = 0.7f
                    }
                )

                val prompt = """
                    Eres AISO IA, mentor experto en oratoria histórica basado en 'Los secretos del orador exitoso'.
                    Crea o reconstruye un fragmento magistral de discurso histórico o inspirado en: "$cleanInput".
                    Debe estar en español, listo para ser declamado en voz alta con fuerza retórica, incluyendo su técnica retórica y nota de dirección escénica.
                """.trimIndent()

                val response = model.generateContent(prompt)
                val json = JSONObject(response.text ?: "{}")

                val newSpeech = HistoricalSpeech(
                    id = "hs_ai_${System.currentTimeMillis()}",
                    title = json.optString("title", "Discurso sobre $cleanInput"),
                    author = json.optString("author", cleanInput),
                    context = json.optString("context", "Discurso generado con IA para entrenamiento de lectura escénica y liderazgo."),
                    excerpt = json.optString("excerpt", "Hoy nos encontramos ante un momento decisivo sobre $cleanInput. No es el miedo lo que escribirá nuestra historia, sino la firmeza de nuestra voz y la claridad de nuestras acciones."),
                    category = json.optString("category", "Liderazgo & Crisis"),
                    rhetoricalTechnique = json.optString("rhetoricalTechnique", "Anáfora + Contraste Retórico"),
                    stageDirection = json.optString("stageDirection", "Inicia con voz firme y pausada; marca 2 segundos de silencio antes de la oración final."),
                    isFavorite = true
                )

                _speeches.value = listOf(newSpeech) + _speeches.value
                _currentSpeech.value = newSpeech
                onCreated(newSpeech)
            } catch (_: Exception) {
                val fallback = HistoricalSpeech(
                    id = "hs_ai_${System.currentTimeMillis()}",
                    title = "Llamado a la Grandeza: $cleanInput",
                    author = "Oratoria Histórica AISO • $cleanInput",
                    context = "Reconstrucción retórica inspirada en los grandes discursos de la historia para practicar proyección, pausas y autoridad.",
                    excerpt = "No hemos llegado hasta aquí para retroceder ante la incertidumbre. Cada generación enfrenta su propia prueba respecto a $cleanInput, y hoy nos corresponde a nosotros demostrar que la convicción supera al temor.\n\nAlcemos la voz con serenidad, actuemos con propósito y dejemos una huella que inspire a quienes vendrán mañana.",
                    category = "Liderazgo & Crisis",
                    rhetoricalTechnique = "Tríada de Acción + Cierre Inspirador",
                    stageDirection = "Mantén la columna de oro erguida, respira desde el diafragma y enfatiza los tres verbos del párrafo final.",
                    isFavorite = true
                )
                _speeches.value = listOf(fallback) + _speeches.value
                _currentSpeech.value = fallback
                onCreated(fallback)
            } finally {
                _isGeneratingAi.value = false
            }
        }
    }

    fun analyzeReading(spokenText: String) {
        val speech = _currentSpeech.value ?: return
        if (spokenText.isBlank()) {
            _state.value = HistoricalSpeechState.Error("No se pudo reconocer la voz o no hablaste.")
            return
        }
        _state.value = HistoricalSpeechState.Analyzing
        viewModelScope.launch {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash"
                )
                val prompt = """
                    Eres AISO IA, coach experto en lectura escénica y oratoria histórica ('Los secretos del orador exitoso').
                    El usuario acaba de declamar el discurso "${speech.title}" de ${speech.author}.
                    Texto original: "${speech.excerpt}"
                    Nota escénica esperada: "${speech.stageDirection}"
                    Transcripción captada del usuario: "$spokenText"

                    Evalúa en español con formato claro y motivador:
                    1. Fidelidad y Precisión Articulatoria (0 a 100%).
                    2. Dominio de la Técnica Retórica (${speech.rhetoricalTechnique}).
                    3. Consejo práctico de dirección escénica y respiración diafragmática para su siguiente toma.
                """.trimIndent()
                val response = model.generateContent(prompt)
                val feedbackText = response.text?.takeIf { it.isNotBlank() }
                    ?: AisoOfflineEngine.evaluateHistoricalSpeech(speech, spokenText)
                _state.value = HistoricalSpeechState.Feedback(feedbackText, spokenText)
            } catch (_: Exception) {
                val feedback = AisoOfflineEngine.evaluateHistoricalSpeech(speech, spokenText)
                _state.value = HistoricalSpeechState.Feedback(feedback, spokenText)
            }
        }
    }

    fun resetState() {
        _state.value = HistoricalSpeechState.Idle
    }
}
