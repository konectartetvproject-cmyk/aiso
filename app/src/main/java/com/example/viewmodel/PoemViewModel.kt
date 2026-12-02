package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Poem
import com.example.model.samplePoems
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

sealed class PoemState {
    object Idle : PoemState()
    object Analyzing : PoemState()
    data class Feedback(val text: String, val transcription: String) : PoemState()
    data class Error(val message: String) : PoemState()
}

class PoemViewModel : ViewModel() {
    private val _poems = MutableStateFlow(samplePoems)
    val poems: StateFlow<List<Poem>> = _poems.asStateFlow()

    private val _currentPoem = MutableStateFlow<Poem?>(samplePoems.firstOrNull())
    val currentPoem: StateFlow<Poem?> = _currentPoem.asStateFlow()

    private val _state = MutableStateFlow<PoemState>(PoemState.Idle)
    val state: StateFlow<PoemState> = _state.asStateFlow()

    private val _isGeneratingAi = MutableStateFlow(false)
    val isGeneratingAi: StateFlow<Boolean> = _isGeneratingAi.asStateFlow()

    fun selectPoem(poemId: String) {
        _currentPoem.value = _poems.value.find { it.id == poemId } ?: _poems.value.firstOrNull()
        _state.value = PoemState.Idle
    }

    fun toggleFavorite(poemId: String) {
        _poems.value = _poems.value.map { item ->
            if (item.id == poemId) item.copy(isFavorite = !item.isFavorite) else item
        }
        if (_currentPoem.value?.id == poemId) {
            _currentPoem.value = _poems.value.find { it.id == poemId }
        }
    }

    fun generatePoemWithAi(topicOrStyle: String, onCreated: (Poem) -> Unit = {}) {
        val cleanInput = topicOrStyle.trim()
        if (cleanInput.isBlank() || _isGeneratingAi.value) return
        _isGeneratingAi.value = true

        viewModelScope.launch {
            try {
                val schema = Schema.obj(
                    mapOf(
                        "title" to Schema.string("Título poético"),
                        "author" to Schema.string("Autor clásico o estilo poético inspirado"),
                        "content" to Schema.string("Poema de 2 estrofas (8 versos en total) con musicalidad ideal para declamación"),
                        "category" to Schema.string("Una de: Superación & Coraje, Filosofía & Propósito, Lírico & Emoción, Clásicos Universales"),
                        "vocalCadenceGuide" to Schema.string("Guía práctica de modulación vocal, pausas y respiración para declamarlo"),
                        "emotionTone" to Schema.string("Matiz emocional principal (ej. Fuerza Épica, Serenidad Estoica)")
                    )
                )

                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        temperature = 0.75f
                    }
                )

                val prompt = """
                    Eres AISO IA, maestro de declamación y expresión vocal basado en 'Los secretos del orador exitoso'.
                    Compón o selecciona un poema en español de 2 estrofas sobre o al estilo de: "$cleanInput".
                    Incluye guía de cadencia vocal (dónde pausar y cómo modular la voz) y el tono emocional.
                """.trimIndent()

                val response = model.generateContent(prompt)
                val json = JSONObject(response.text ?: "{}")

                val newPoem = Poem(
                    id = "poem_ai_${System.currentTimeMillis()}",
                    title = json.optString("title", "Oda a $cleanInput"),
                    author = json.optString("author", "Creación Poética AISO • $cleanInput"),
                    content = json.optString(
                        "content",
                        "Cuando la voz despierta en el silencio\ny el corazón sostiene su verdad,\nflorece en cada sílaba el coraje\nque vence a la más fría tempestad.\n\nCamina firme, dueño de tu aliento,\nque el escenario espera tu fulgor;\nquien habla con el alma y con sentido\ntransforma la palabra en esplendor."
                    ),
                    category = json.optString("category", "Superación & Coraje"),
                    vocalCadenceGuide = json.optString("vocalCadenceGuide", "Respira profundamente antes de cada estrofa y alarga las vocales tónicas al final de cada verso."),
                    emotionTone = json.optString("emotionTone", "Inspiración & Resonancia Vocal"),
                    isFavorite = true
                )

                _poems.value = listOf(newPoem) + _poems.value
                _currentPoem.value = newPoem
                onCreated(newPoem)
            } catch (_: Exception) {
                val fallback = Poem(
                    id = "poem_ai_${System.currentTimeMillis()}",
                    title = "El Vuelo de la Voz: $cleanInput",
                    author = "Lírica Escénica AISO",
                    content = "No temas al silencio de la sala\ncuando tu voz comienza a despertar;\ncada palabra firme es como un ala\nque enseña al pensamiento a navegar.\n\nRespira desde el centro de tu pecho,\nconvierte el nervio en pura claridad;\nquien mira al horizonte satisfecho\ndeclama con belleza y libertad.",
                    category = "Superación & Coraje",
                    vocalCadenceGuide = "Inicia suave en los dos primeros versos y proyecta con voz de pecho en la segunda estrofa.",
                    emotionTone = "Confianza & Musicalidad",
                    isFavorite = true
                )
                _poems.value = listOf(fallback) + _poems.value
                _currentPoem.value = fallback
                onCreated(fallback)
            } finally {
                _isGeneratingAi.value = false
            }
        }
    }

    fun analyzeReading(spokenText: String) {
        val poem = _currentPoem.value ?: return
        if (spokenText.isBlank()) {
            _state.value = PoemState.Error("No se pudo reconocer la voz o no hablaste.")
            return
        }
        _state.value = PoemState.Analyzing
        viewModelScope.launch {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash"
                )
                val prompt = """
                    Eres AISO IA, maestro de declamación poética y técnica vocal ('Los secretos del orador exitoso').
                    El usuario acaba de declamar el poema "${poem.title}" de ${poem.author}.
                    Poema original:
                    "${poem.content}"
                    Guía de cadencia esperada: "${poem.vocalCadenceGuide}"
                    Transcripción captada del usuario: "$spokenText"

                    Evalúa en español de forma estructurada y motivadora:
                    1. Precisión de Dicción y Ritmo Poético (0 a 100%).
                    2. Expresividad y Matiz Emocional (${poem.emotionTone}).
                    3. Ejercicio vocal práctico (respiración o técnica del lápiz) para perfeccionar su declamación.
                """.trimIndent()
                val response = model.generateContent(prompt)
                val feedbackText = response.text?.takeIf { it.isNotBlank() }
                    ?: AisoOfflineEngine.evaluatePoemDeclamation(
                        poemTitle = poem.title,
                        poemAuthor = poem.author,
                        poemContent = poem.content,
                        spokenText = spokenText
                    )
                _state.value = PoemState.Feedback(feedbackText, spokenText)
            } catch (_: Exception) {
                val feedback = AisoOfflineEngine.evaluatePoemDeclamation(
                    poemTitle = poem.title,
                    poemAuthor = poem.author,
                    poemContent = poem.content,
                    spokenText = spokenText
                )
                _state.value = PoemState.Feedback(feedback, spokenText)
            }
        }
    }

    fun resetState() {
        _state.value = PoemState.Idle
    }
}
