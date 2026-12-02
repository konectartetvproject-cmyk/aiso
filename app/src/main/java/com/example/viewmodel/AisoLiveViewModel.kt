package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AiQuotaManager
import com.example.util.QuotaInfo
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "AisoLiveVM"

data class LiveFeedback(
    val personDetected: Boolean = true,
    val whatCameraSees: String = "",
    val feedbackText: String,
    val instantCorrection: String = "",
    val postureScore: Int = 0,
    val eyeContactScore: Int = 0,
    val vocalRhythmScore: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

data class TeleprompterTemplate(
    val id: String,
    val title: String,
    val script: String
)

val defaultTeleprompterTemplates = listOf(
    TeleprompterTemplate(
        id = "trinidad",
        title = "Trinidad de la Influencia",
        script = "[MIRAR AL LENTE] ¿Alguna vez han sentido que una idea brillante se pierde por no saber transmitirla con fuerza?\n\n" +
            "[PAUSA 2s] Hoy quiero compartirles los tres pilares de la Trinidad de la Influencia.\n\n" +
            "[GESTO ABIERTO] Primero: la Inteligencia Intrapersonal. Antes de convencer a un auditorio, debemos dominar nuestro diálogo interno y transformar la adrenalina en enfoque.\n\n" +
            "Segundo: la Inteligencia Interpersonal. Hablar en público no trata sobre el orador, trata sobre servir y comprender a quienes nos escuchan.\n\n" +
            "[ÉNFASIS VOCAL] Tercero: la Inteligencia Emocional. Las estadísticas informan, pero solo la emoción genuina moviliza a la acción.\n\n" +
            "[MIRAR AL LENTE] Hoy los invito a dar el paso y hablar desde el corazón. ¡Muchas gracias!"
    ),
    TeleprompterTemplate(
        id = "pitch",
        title = "Pitch Persuasivo (60s)",
        script = "[MIRAR AL LENTE] Imaginen por un momento que pudiéramos duplicar el impacto de nuestras decisiones en los próximos treinta días.\n\n" +
            "[PAUSA 2s] El mayor obstáculo no es la falta de talento, sino la falta de claridad al comunicar nuestra visión.\n\n" +
            "[GESTO ABIERTO] Por eso hemos diseñado una estrategia en tres pasos simples, medibles y accionables desde hoy mismo.\n\n" +
            "[ÉNFASIS VOCAL] No esperemos el momento perfecto: creemos el momento ahora. ¿Están listos para liderar este cambio?"
    ),
    TeleprompterTemplate(
        id = "story",
        title = "Storytelling (Juan y Laura)",
        script = "[MIRAR AL LENTE] Hace tres años, frente a un auditorio de quinientas personas, mis manos temblaban tanto que apenas podía sostener el micrófono.\n\n" +
            "[PAUSA 2s] En ese instante comprendí el secreto de los grandes oradores: el miedo escénico no desaparece, se convierte en energía vital cuando respiras desde el diafragma y miras a los ojos con propósito.\n\n" +
            "[GESTO ABIERTO] Hoy quiero mostrarles cómo transformar cada desafío en su mayor ventaja competitiva."
    )
)

class AisoLiveViewModel(application: Application) : AndroidViewModel(application) {

    private val _isAiProcessing = MutableStateFlow(false)
    val isAiProcessing: StateFlow<Boolean> = _isAiProcessing.asStateFlow()

    private val _isGeneratingScript = MutableStateFlow(false)
    val isGeneratingScript: StateFlow<Boolean> = _isGeneratingScript.asStateFlow()

    private val _latestFeedback = MutableStateFlow<LiveFeedback?>(null)
    val latestFeedback: StateFlow<LiveFeedback?> = _latestFeedback.asStateFlow()

    private val _feedbacks = MutableStateFlow<List<LiveFeedback>>(emptyList())
    val feedbacks: StateFlow<List<LiveFeedback>> = _feedbacks.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(true)
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    // Teleprompter State
    private val _teleprompterVisible = MutableStateFlow(true)
    val teleprompterVisible: StateFlow<Boolean> = _teleprompterVisible.asStateFlow()

    private val _teleprompterScript = MutableStateFlow(defaultTeleprompterTemplates.first().script)
    val teleprompterScript: StateFlow<String> = _teleprompterScript.asStateFlow()

    private val _teleprompterSpeed = MutableStateFlow(1.0f) // 0.5x a 2.5x
    val teleprompterSpeed: StateFlow<Float> = _teleprompterSpeed.asStateFlow()

    private val _teleprompterFontSize = MutableStateFlow(18) // sp
    val teleprompterFontSize: StateFlow<Int> = _teleprompterFontSize.asStateFlow()

    private val _mirrorMode = MutableStateFlow(false)
    val mirrorMode: StateFlow<Boolean> = _mirrorMode.asStateFlow()

    private val _voiceFollowEnabled = MutableStateFlow(true)
    val voiceFollowEnabled: StateFlow<Boolean> = _voiceFollowEnabled.asStateFlow()

    // Métricas en vivo de Ritmo (PPM), Muletillas y Transcripción
    private val _wpm = MutableStateFlow(0)
    val wpm: StateFlow<Int> = _wpm.asStateFlow()

    private val _fillerWordCount = MutableStateFlow(0)
    val fillerWordCount: StateFlow<Int> = _fillerWordCount.asStateFlow()

    private val _detectedFillers = MutableStateFlow<List<String>>(emptyList())
    val detectedFillers: StateFlow<List<String>> = _detectedFillers.asStateFlow()

    private val _totalWordsSpoken = MutableStateFlow(0)
    val totalWordsSpoken: StateFlow<Int> = _totalWordsSpoken.asStateFlow()

    private val _spokenTranscript = MutableStateFlow("")
    val spokenTranscript: StateFlow<String> = _spokenTranscript.asStateFlow()

    val quotaInfo: StateFlow<QuotaInfo> = AiQuotaManager.quotaState
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiQuotaManager.quotaState.value)

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var sessionStartTimeMs: Long = 0L

    private val fillerPatterns = listOf(
        "eh", "ehh", "este", "o sea", "bueno", "pues", "mmm", "verdad", "básicamente", "digamos", "entonces", "literal"
    )

    private val liveVisionCoachSchema = Schema.obj(
        properties = mapOf(
            "personDetected" to Schema.boolean(
                description = "True ONLY if a human face, head, or torso is visible in the camera frame. False if the camera points at a wall, ceiling, desk, or empty room."
            ),
            "whatCameraSees" to Schema.string(
                description = "Descripción realista y breve en español de lo que se ve en la cámara (encuadre, postura, si mira al lente o lee abajo, expresión facial)."
            ),
            "postureScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 de la postura y Columna de Oro observada en la imagen. 0 si no hay persona."
            ),
            "eyeContactScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 de contacto visual con el lente de la cámara mientras lee el teleprompter. 0 si no hay persona."
            ),
            "vocalRhythmScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 del ritmo vocal (PPM), dicción y limpieza sin muletillas."
            ),
            "feedbackText" to Schema.string(
                description = "Diagnóstico integral y realista en español combinando lo observado en la cámara con el ritmo vocal (PPM) y muletillas."
            ),
            "instantCorrection" to Schema.string(
                description = "Una instrucción corta y accionable de 1 línea para mejorar de inmediato frente al teleprompter."
            )
        )
    )

    private val scriptGeneratorSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Título atractivo del guion"),
            "scriptWithCues" to Schema.string(
                description = "Guion completo en español optimizado para leer en Teleprompter, separado en párrafos cortos y con marcas escénicas entre corchetes como [MIRAR AL LENTE], [PAUSA 2s], [ÉNFASIS VOCAL], [GESTO ABIERTO]."
            )
        )
    )

    private val liveCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = liveVisionCoachSchema
            }
        )
    }

    private val scriptGeneratorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptGeneratorSchema
            }
        )
    }

    init {
        tts = TextToSpeech(application) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("es", "ES")
                isTtsReady = true
            }
        }
    }

    fun toggleTts() {
        _ttsEnabled.value = !_ttsEnabled.value
        if (!_ttsEnabled.value) {
            tts?.stop()
        }
    }

    fun toggleTeleprompter() {
        _teleprompterVisible.value = !_teleprompterVisible.value
    }

    fun toggleMirrorMode() {
        _mirrorMode.value = !_mirrorMode.value
    }

    fun toggleVoiceFollow() {
        _voiceFollowEnabled.value = !_voiceFollowEnabled.value
    }

    fun updateTeleprompterScript(newScript: String) {
        _teleprompterScript.value = newScript
    }

    fun setTeleprompterSpeed(speed: Float) {
        _teleprompterSpeed.value = speed.coerceIn(0.5f, 2.5f)
    }

    fun cycleTeleprompterFontSize() {
        _teleprompterFontSize.value = when (_teleprompterFontSize.value) {
            16 -> 18
            18 -> 21
            21 -> 25
            25 -> 28
            else -> 16
        }
    }

    fun startSpeechMetricsSession() {
        sessionStartTimeMs = System.currentTimeMillis()
        _wpm.value = 0
        _fillerWordCount.value = 0
        _detectedFillers.value = emptyList()
        _totalWordsSpoken.value = 0
        _spokenTranscript.value = ""
    }

    fun processRecognizedSpeechChunk(spokenChunk: String) {
        if (spokenChunk.isBlank()) return
        if (sessionStartTimeMs == 0L) {
            sessionStartTimeMs = System.currentTimeMillis() - 4000L
        }

        val words = spokenChunk.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return

        _totalWordsSpoken.value += words.size
        _spokenTranscript.value = (_spokenTranscript.value + " " + spokenChunk.trim()).trim().takeLast(600)

        val elapsedMinutes = ((System.currentTimeMillis() - sessionStartTimeMs).coerceAtLeast(3000L)) / 60000.0
        val calculatedWpm = (_totalWordsSpoken.value / elapsedMinutes).toInt().coerceIn(55, 230)
        _wpm.value = calculatedWpm

        val lowerText = " " + spokenChunk.lowercase(Locale.getDefault()) + " "
        var newFillersCount = 0
        val matchedLabels = mutableListOf<String>()
        for (filler in fillerPatterns) {
            val regex = Regex("\\b${Regex.escape(filler)}\\b")
            val matches = regex.findAll(lowerText).count()
            if (matches > 0) {
                newFillersCount += matches
                matchedLabels.add(filler)
            }
        }
        if (newFillersCount > 0) {
            _fillerWordCount.value += newFillersCount
            _detectedFillers.value = (_detectedFillers.value + matchedLabels).distinct().takeLast(6)
        }
    }

    fun generateTeleprompterScriptWithAi(
        topic: String,
        durationLabel: String,
        toneLabel: String,
        onComplete: ((String) -> Unit)? = null
    ) {
        if (topic.isBlank() || _isGeneratingScript.value) return
        _isGeneratingScript.value = true

        viewModelScope.launch {
            try {
                val targetWords = when {
                    durationLabel.contains("30") -> 70
                    durationLabel.contains("60") || durationLabel.contains("1 min") -> 135
                    durationLabel.contains("2 min") -> 260
                    else -> 380
                }
                val prompt = """
                    Eres AISO IA, mentor experto en oratoria persuasiva del libro "Los secretos del orador exitoso".
                    Redacta un guion de alto impacto listo para leerse en el Teleprompter sobre el tema: "$topic".
                    - Duración objetivo: $durationLabel (aprox. $targetWords palabras a 130 PPM).
                    - Tono y estilo: $toneLabel.
                    - Estructura con un inicio magnético (pregunta retórica, historia o dato impactante), desarrollo claro aplicando la Trinidad de la Influencia y cierre memorable con llamado a la acción.
                    - Inserta marcas escénicas breves entre corchetes como [MIRAR AL LENTE], [PAUSA 2s], [ÉNFASIS VOCAL] y [GESTO ABIERTO] para guiar la actuación del orador frente a la cámara.
                """.trimIndent()

                val response = withTimeout(45_000L) {
                    scriptGeneratorModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Respuesta vacía al generar guion.")
                val json = JSONObject(rawJson)
                val script = json.optString("scriptWithCues", "").ifBlank { _teleprompterScript.value }

                _teleprompterScript.value = script
                onComplete?.invoke(script)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generating teleprompter script with AI", e)
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    fun analyzeFrame(bitmap: Bitmap, speechNotes: String = "") {
        if (_isAiProcessing.value) return
        _isAiProcessing.value = true

        viewModelScope.launch {
            try {
                val scaledBitmap = scaleBitmap(bitmap, 768)
                val currentWpm = _wpm.value
                val fillersCount = _fillerWordCount.value
                val fillersList = _detectedFillers.value.joinToString(", ")
                val recentSpeech = _spokenTranscript.value.takeLast(350)
                val scriptPreview = _teleprompterScript.value.take(300)

                val prompt = """
                    Eres AISO IA, director escénico en vivo y coach de teleprompter basado en "Los secretos del orador exitoso".
                    Analiza de forma multimodal y 100% realista:
                    1) La imagen real de la cámara del orador mientras practica frente al Teleprompter.
                    2) Sus métricas vocales reales:
                       - Ritmo actual: ${if (currentWpm > 0) "$currentWpm Palabras Por Minuto (ideal: 120-150 PPM)" else "Aún sin medición de voz activa"}
                       - Muletillas detectadas ($fillersCount): ${if (fillersList.isNotBlank()) fillersList else "ninguna"}
                       - Fragmento dicho por el orador: "${if (recentSpeech.isNotBlank()) recentSpeech else "Solo evaluación visual de cámara"}"
                       - Guion en Teleprompter: "$scriptPreview"
                       ${if (speechNotes.isNotBlank()) "- Nota adicional: $speechNotes" else ""}

                    REGLAS DE REALISMO:
                    - Si en la cámara NO se ve ninguna persona (pared, techo, escritorio vacío u oscuridad), pon personDetected = false, postureScore = 0, eyeContactScore = 0 y explica en whatCameraSees qué se ve realmente pidiéndole que se ubique frente al lente.
                    - Si se ve al orador, evalúa honestamente si parece estar leyendo con los ojos bajos o si mantiene contacto visual hacia el lente superior, cómo está su postura (Columna de Oro) y su expresividad, junto con su ritmo PPM y muletillas.
                """.trimIndent()

                val response = withTimeout(45_000L) {
                    liveCoachModel.generateContent(
                        content {
                            image(scaledBitmap)
                            text(prompt)
                        }
                    )
                }

                val rawJson = response.text ?: throw IllegalStateException("Respuesta vacía del coach IA.")
                val json = JSONObject(rawJson)

                val personDetected = json.optBoolean("personDetected", true)
                val whatCameraSees = json.optString("whatCameraSees", "")
                val postureScore = if (personDetected) json.optInt("postureScore", 78).coerceIn(0, 100) else 0
                val eyeScore = if (personDetected) json.optInt("eyeContactScore", 76).coerceIn(0, 100) else 0
                val rhythmScore = json.optInt("vocalRhythmScore", if (currentWpm in 115..155) 90 else 75).coerceIn(0, 100)
                val feedbackText = json.optString("feedbackText", "")
                val instantCorrection = json.optString("instantCorrection", "")

                val feedback = LiveFeedback(
                    personDetected = personDetected,
                    whatCameraSees = whatCameraSees,
                    feedbackText = feedbackText,
                    instantCorrection = instantCorrection,
                    postureScore = postureScore,
                    eyeContactScore = eyeScore,
                    vocalRhythmScore = rhythmScore
                )

                _latestFeedback.value = feedback
                _feedbacks.value = listOf(feedback) + _feedbacks.value.take(15)

                if (_ttsEnabled.value && isTtsReady) {
                    val spoken = buildString {
                        if (!personDetected) {
                            append("No te veo frente a la cámara. $whatCameraSees")
                        } else {
                            append("$feedbackText. $instantCorrection")
                        }
                    }.replace("*", "").replace("#", "")
                    tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "live_coach_${System.currentTimeMillis()}")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout in AisoLive analyzeFrame", e)
                _latestFeedback.value = LiveFeedback(
                    personDetected = false,
                    whatCameraSees = "Tiempo de espera agotado al conectar con AISO IA.",
                    feedbackText = "Intenta evaluar nuevamente con buena conexión a internet.",
                    postureScore = 0,
                    eyeContactScore = 0,
                    vocalRhythmScore = 0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error in AisoLive analyzeFrame", e)
                _latestFeedback.value = LiveFeedback(
                    personDetected = false,
                    whatCameraSees = "No se pudo procesar la captura con IA.",
                    feedbackText = e.localizedMessage ?: "Error al analizar cuadro de cámara.",
                    postureScore = 0,
                    eyeContactScore = 0,
                    vocalRhythmScore = 0
                )
            } finally {
                _isAiProcessing.value = false
            }
        }
    }

    private fun scaleBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = w.toFloat() / h.toFloat()
        val targetW: Int
        val targetH: Int
        if (w > h) {
            targetW = maxDim
            targetH = (maxDim / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDim
            targetW = (maxDim * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }
}
