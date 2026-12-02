package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

data class ToxicInterruptionItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: String,
    val senderRole: String,
    val text: String,
    val counterMeasure: String
)

data class ToxicVideoState(
    val userTranscription: String = "",
    val isRecording: Boolean = false,
    val interruptions: List<ToxicInterruptionItem> = emptyList(),
    val isFrontCamera: Boolean = true,
    val audienceCalmScore: Int = 92,
    val lastDefenseFeedback: String = "",
    val isGeneratingInterruption: Boolean = false,
    val error: String? = null
)

class ToxicVideoViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val _state = MutableStateFlow(ToxicVideoState())
    val state: StateFlow<ToxicVideoState> = _state.asStateFlow()

    val userTranscription = MutableStateFlow("")
    val isRecording = MutableStateFlow(false)
    val toxicInterruptions = MutableStateFlow<List<String>>(emptyList())
    val error = MutableStateFlow<String?>(null)

    private var isTtsInitialized = false
    private var accumulatedText = ""
    private var lastSentTextLength = 0
    private var periodicJob: Job? = null

    private val toxicInterruptionSchema = Schema.obj(
        properties = mapOf(
            "sender" to Schema.string(
                description = "Nombre del arquetipo tóxico: 'Ernesto el Erudito', 'Susana la Sniper', 'Nicanor el Negativo', 'Carlos el Cotorro', 'Pedro el Susurrador' o 'Beto el Burlón'."
            ),
            "senderRole" to Schema.string(
                description = "Rol o estilo del participante tóxico en 3 palabras (ej. 'Analítico e Hiper-Técnico', 'Francotiradora Verbal', 'Escéptico Crónico')."
            ),
            "interruptionText" to Schema.string(
                description = "La interrupción u objeción directa y provocadora que lanza al orador en primera persona (1 a 2 oraciones realistas)."
            ),
            "capoteCounterMeasure" to Schema.string(
                description = "Cómo aplicar la técnica del Capote Verbal A.V.R. (Agradecer, Valorar, Redirigir) y el Escudo de la Serenidad ante este ataque."
            ),
            "calmScoreEstimate" to Schema.integer(
                description = "Puntaje de 65 a 98 del temple escénico del orador según lo que venía diciendo."
            ),
            "defenseFeedback" to Schema.string(
                description = "Breve evaluación de 1 línea sobre cómo está manejando el orador al público."
            )
        )
    )

    private val toxicAiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = toxicInterruptionSchema
            }
        )
    }

    init {
        tts = TextToSpeech(application, this)
    }

    fun toggleCamera() {
        _state.update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("es", "ES"))
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isTtsInitialized = true
            }
        }
    }

    fun speakInterruption(text: String) {
        if (isTtsInitialized) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "toxic_tts")
        }
    }

    private fun createRecognizerIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000)
        }
    }

    private fun restartListeningWithoutReset() {
        if (!_state.value.isRecording) return
        try {
            speechRecognizer?.startListening(createRecognizerIntent())
        } catch (_: Exception) {}
    }

    fun startPractice() {
        if (speechRecognizer == null) {
            setupSpeechRecognizer()
        }

        accumulatedText = ""
        lastSentTextLength = 0
        _state.update {
            it.copy(
                userTranscription = "",
                isRecording = true,
                interruptions = emptyList(),
                error = null,
                audienceCalmScore = 92,
                lastDefenseFeedback = "Escudo de la Serenidad activo. Habla con firmeza y aplica A.V.R. ante cualquier interrupción."
            )
        }
        userTranscription.value = ""
        isRecording.value = true
        toxicInterruptions.value = emptyList()
        error.value = null

        try {
            speechRecognizer?.startListening(createRecognizerIntent())
        } catch (_: Exception) {
        }

        periodicJob?.cancel()
        periodicJob = viewModelScope.launch {
            delay(10_000L)
            while (isActive && _state.value.isRecording) {
                if (_state.value.interruptions.isEmpty()) {
                    generateToxicInterruption(accumulatedText.ifBlank { "propuesta de liderazgo y comunicación efectiva" })
                }
                delay(18_000L)
            }
        }
    }

    fun triggerManualInterruption(customContext: String? = null) {
        val contextText = customContext?.takeIf { it.isNotBlank() }
            ?: accumulatedText.ifBlank { "mi discurso ante la audiencia sobre liderazgo y resultados" }
        generateToxicInterruption(contextText)
    }

    fun stopPractice() {
        periodicJob?.cancel()
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
        _state.update { it.copy(isRecording = false) }
        isRecording.value = false
        tts?.stop()
    }

    private fun setupSpeechRecognizer() {
        if (SpeechRecognizer.isRecognitionAvailable(getApplication())) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(getApplication())
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    restartListeningWithoutReset()
                }
                override fun onError(error: Int) {
                    if (_state.value.isRecording) {
                        viewModelScope.launch {
                            delay(350)
                            restartListeningWithoutReset()
                        }
                    }
                }
                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val newText = matches[0]
                        accumulatedText = (accumulatedText + " " + newText).trim()
                        _state.update { it.copy(userTranscription = accumulatedText) }
                        userTranscription.value = accumulatedText
                        checkAndTriggerInterruption(accumulatedText)
                    }
                    restartListeningWithoutReset()
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val currentPartial = matches[0]
                        val full = (accumulatedText + " " + currentPartial).trim()
                        _state.update { it.copy(userTranscription = full) }
                        userTranscription.value = full
                        checkAndTriggerInterruption(full)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun checkAndTriggerInterruption(currentText: String) {
        val remaining = if (lastSentTextLength <= currentText.length) {
            currentText.substring(lastSentTextLength).trim()
        } else {
            currentText
        }
        val newWords = remaining.split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (newWords.size >= 14 && !_state.value.isGeneratingInterruption) {
            lastSentTextLength = currentText.length
            generateToxicInterruption(remaining)
        }
    }

    private fun generateToxicInterruption(spokenText: String) {
        if (_state.value.isGeneratingInterruption) return
        _state.update { it.copy(isGeneratingInterruption = true) }

        viewModelScope.launch {
            try {
                val prompt = """
                    Eres el simulador de Público Tóxico de AISO IA basado en el libro "Los secretos del orador exitoso".
                    El orador acaba de decir en el escenario: "$spokenText"
                    Elige a uno de los participantes difíciles del libro (Ernesto el Erudito, Susana la Sniper, Nicanor el Negativo, Carlos el Cotorro, Pedro el Susurrador o Beto el Burlón) para que lance una interrupción realista, desafiante y contextualizada con lo que dijo el orador, junto con la estrategia exacta del Capote Verbal (A.V.R.: Agradecer, Valorar, Redirigir) para desarmarlo con elegancia.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    toxicAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Empty toxic AI response")
                val json = JSONObject(rawJson)

                val sender = json.optString("sender", "Susana la Sniper")
                val role = json.optString("senderRole", "Directa y Desafiante")
                val text = json.optString("interruptionText", "").ifBlank {
                    AisoOfflineEngine.generateToxicInterruption(spokenText)
                }
                val counterMeasure = json.optString(
                    "capoteCounterMeasure",
                    "Capote Verbal A.V.R.: Agradece el matiz con serenidad, valora la inquietud y redirige al propósito central con un dato verificable."
                )
                val calmScore = json.optInt("calmScoreEstimate", 88).coerceIn(60, 99)
                val defenseFeedback = json.optString("defenseFeedback", "")

                val item = ToxicInterruptionItem(
                    sender = sender,
                    senderRole = role,
                    text = text,
                    counterMeasure = counterMeasure
                )

                _state.update {
                    it.copy(
                        interruptions = it.interruptions + item,
                        audienceCalmScore = calmScore,
                        lastDefenseFeedback = defenseFeedback.ifBlank { it.lastDefenseFeedback },
                        isGeneratingInterruption = false
                    )
                }
                toxicInterruptions.value = toxicInterruptions.value + text
                speakInterruption(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ToxicVideoVM", "Fallback in generateToxicInterruption", e)
                val responseText = AisoOfflineEngine.generateToxicInterruption(spokenText)
                val archetypes = listOf(
                    Triple(
                        "Ernesto el Erudito",
                        "Técnico y Analítico",
                        "Capote A.V.R.: Agradece su precisión técnica ('Gracias por ese matiz'), valora su aporte y redirige al objetivo general sin engancharte en un debate."
                    ),
                    Triple(
                        "Susana la Sniper",
                        "Directa y Desafiante",
                        "Capote A.V.R.: Activa el Escudo de la Serenidad, haz una pausa de 2 segundos y responde con un hecho concreto sin justificarte."
                    ),
                    Triple(
                        "Nicanor el Negativo",
                        "Escéptico y Cínico",
                        "Capote A.V.R.: Valida la dificultad histórica pero pregunta qué condición concreta sí permitiría dar un primer paso hoy."
                    )
                )
                val (sender, role, counterMeasure) = archetypes[_state.value.interruptions.size % archetypes.size]
                val item = ToxicInterruptionItem(
                    sender = sender,
                    senderRole = role,
                    text = responseText,
                    counterMeasure = counterMeasure
                )
                _state.update {
                    it.copy(
                        interruptions = it.interruptions + item,
                        isGeneratingInterruption = false
                    )
                }
                toxicInterruptions.value = toxicInterruptions.value + responseText
                speakInterruption(responseText)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        periodicJob?.cancel()
        try {
            speechRecognizer?.destroy()
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
    }
}
