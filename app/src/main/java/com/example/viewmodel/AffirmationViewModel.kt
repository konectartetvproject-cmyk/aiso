package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Affirmation
import com.example.model.sampleAffirmations
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed class AffirmationState {
    object Idle : AffirmationState()
    object Analyzing : AffirmationState()
    data class Feedback(val text: String, val transcription: String) : AffirmationState()
    data class Error(val message: String) : AffirmationState()
}

class AffirmationViewModel : ViewModel() {
    private val _affirmations = MutableStateFlow(sampleAffirmations)
    val affirmations: StateFlow<List<Affirmation>> = _affirmations.asStateFlow()

    private val _currentAffirmation = MutableStateFlow<Affirmation?>(null)
    val currentAffirmation: StateFlow<Affirmation?> = _currentAffirmation.asStateFlow()

    private val _state = MutableStateFlow<AffirmationState>(AffirmationState.Idle)
    val state: StateFlow<AffirmationState> = _state.asStateFlow()

    fun selectAffirmation(id: String) {
        _currentAffirmation.value = _affirmations.value.find { it.id == id }
        _state.value = AffirmationState.Idle
    }

    fun analyzeReading(spokenText: String) {
        val affirmation = _currentAffirmation.value ?: return
        if (spokenText.isBlank()) {
            _state.value = AffirmationState.Error("No se pudo reconocer la voz o no hablaste.")
            return
        }
        _state.value = AffirmationState.Analyzing
        viewModelScope.launch {
            try {
                val aiFeedback = runCatching {
                    val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                    val prompt = """
                        Eres AISO IA, mentor de mentalidad escénica, inteligencia intrapersonal y proyección vocal basado en 'Los secretos del orador exitoso'.
                        El usuario practicó en voz alta la siguiente afirmación de poder:
                        - Categoría: "${affirmation.category}"
                        - Afirmación objetivo: "${affirmation.text}"
                        - Transcripción captada de su voz: "$spokenText"
                        
                        Evalúa en español de forma inspiradora, empática y práctica:
                        1. Nivel de Convicción y Precisión Verbal (0 a 100%).
                        2. Conexión con la Inteligencia Intrapersonal (cómo esta afirmación reprograma el miedo escénico en energía positiva).
                        3. Ejercicio breve de anclaje corporal y respiración diafragmática para repetirla con máxima autoridad.
                    """.trimIndent()
                    withTimeout(30_000L) {
                        model.generateContent(prompt).text?.trim()?.takeIf { it.isNotBlank() }
                    }
                }.getOrNull() ?: AisoOfflineEngine.evaluateAffirmationReading(affirmation, spokenText)

                _state.value = AffirmationState.Feedback(aiFeedback, spokenText)
            } catch (e: Exception) {
                val fallback = AisoOfflineEngine.evaluateAffirmationReading(affirmation, spokenText)
                _state.value = AffirmationState.Feedback(fallback, spokenText)
            }
        }
    }

    fun resetState() {
        _state.value = AffirmationState.Idle
    }
}
