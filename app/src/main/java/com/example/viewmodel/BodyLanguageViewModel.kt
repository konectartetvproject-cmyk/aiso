package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "BodyLanguageVM"

enum class BodyDimension(
    val title: String,
    val iconLabel: String,
    val description: String,
    val targetPromptFocus: String
) {
    GENERAL(
        title = "Presencia General",
        iconLabel = "🏛️",
        description = "Evalúa postura integral, aplomo, encuadre y autoridad escénica",
        targetPromptFocus = "presencia escénica integral, simetría corporal, encuadre de torso y seguridad proyectada"
    ),
    POSTURA(
        title = "Columna de Oro",
        iconLabel = "📏",
        description = "Alineación vertical de cabeza, cuello, hombros y barbilla paralela al piso",
        targetPromptFocus = "la Columna de Oro: cabeza erguida sin inclinación lateral, barbilla paralela al suelo y hombros nivelados y relajados"
    ),
    MANOS_GESTOS(
        title = "Zona de Influencia",
        iconLabel = "👐",
        description = "Manos visibles entre el pecho y la cintura con gestos abiertos",
        targetPromptFocus = "la Zona de Influencia (plexo solar): visibilidad de manos y brazos, apertura de palmas y ausencia de brazos cruzados o rigidez"
    ),
    CONTACTO_VISUAL(
        title = "Mirada al Lente 180°",
        iconLabel = "👀",
        description = "Conexión ocular directa hacia el lente de la cámara sin bajar la vista",
        targetPromptFocus = "el contacto visual directo con el lente de la cámara, apertura ocular, dirección de la mirada y expresión facial despierta"
    ),
    CARISMA_EXPRESION(
        title = "Expresión & Carisma",
        iconLabel = "✨",
        description = "Microexpresiones faciales, serenidad, sonrisa sutil y empatía visual",
        targetPromptFocus = "la expresión facial, calidez, microexpresiones de seguridad, relajación de ceño/mandíbula y carisma frente a la audiencia"
    )
}

data class BodyScanHistoryItem(
    val id: Long = System.currentTimeMillis(),
    val dimensionTitle: String,
    val overallScore: Int,
    val whatAiSaw: String,
    val primaryCorrection: String
)

data class BodyLanguageState(
    val isAnalyzing: Boolean = false,
    val personDetected: Boolean = true,
    val whatAiSees: String = "Colócate frente a la cámara y presiona «Escanear con Visión IA» o activa el Radar Automático para que AISO IA analice tu postura real.",
    val feedback: String = "Alinea tu cabeza en el óvalo superior y tu torso/manos dentro de la Zona de Influencia para comenzar el diagnóstico.",
    val strengths: List<String> = emptyList(),
    val corrections: List<String> = emptyList(),
    val activeDrill: String = "Respira profundo, relaja los hombros hacia atrás, mantén la barbilla paralela al suelo y mira directamente al lente.",
    val error: String? = null,
    val activeDimension: BodyDimension = BodyDimension.GENERAL,
    val isFrontCamera: Boolean = true,
    val showGuides: Boolean = true,
    val autoRadarEnabled: Boolean = false,
    val voiceCoachEnabled: Boolean = true,
    val postureScore: Int = 0,
    val eyeContactScore: Int = 0,
    val handsScore: Int = 0,
    val expressionScore: Int = 0,
    val framesAnalyzed: Int = 0,
    val history: List<BodyScanHistoryItem> = emptyList()
) {
    val overallScore: Int
        get() = if (framesAnalyzed == 0 || !personDetected) 0
        else ((postureScore + eyeContactScore + handsScore + expressionScore) / 4)
}

class BodyLanguageViewModel : ViewModel() {

    private val _state = MutableStateFlow(BodyLanguageState())
    val state: StateFlow<BodyLanguageState> = _state.asStateFlow()

    private val bodyVisionSchema = Schema.obj(
        properties = mapOf(
            "personDetected" to Schema.boolean(
                description = "True ONLY if a human face, head, or torso is clearly visible in the camera image. False if the camera points to an empty room, wall, ceiling, desk, or dark frame."
            ),
            "whatAiSees" to Schema.string(
                description = "Descripción objetiva y realista en español de lo que se observa exactamente en la imagen (posición de la cabeza, hombros, mirada hacia el lente o hacia la pantalla, manos visibles o no, iluminación y encuadre)."
            ),
            "postureScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 de la Columna de Oro (alineación de cabeza, cuello, barbilla y hombros). 0 si no hay persona."
            ),
            "eyeContactScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 de contacto visual directo con el lente de la cámara. Más bajo si mira hacia abajo a la pantalla o hacia un lado. 0 si no hay persona."
            ),
            "handsScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 del uso de manos/brazos en la Zona de Influencia. Si las manos no están en cuadro pero los hombros denotan apertura, evalúa de 55 a 75 e indica subir las manos al plexo solar. 0 si no hay persona."
            ),
            "expressionScore" to Schema.integer(
                description = "Puntaje real de 0 a 100 de seguridad facial, naturalidad, empatía y ausencia de tensión en ceño o mandíbula. 0 si no hay persona."
            ),
            "mentorFeedback" to Schema.string(
                description = "Diagnóstico directo y experto en español basado en el libro 'Los secretos del orador exitoso' sobre lo observado en la foto."
            ),
            "strengths" to Schema.array(
                items = Schema.string(),
                description = "2 fortalezas reales observadas en la postura o expresión actual."
            ),
            "corrections" to Schema.array(
                items = Schema.string(),
                description = "2 ajustes físicos inmediatos y específicos que el usuario debe hacer ahora mismo frente a la cámara."
            ),
            "activeDrill" to Schema.string(
                description = "Un micro-ejercicio práctico de 15 segundos para corregir el punto más débil detectado en esta captura."
            )
        )
    )

    private val visionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = bodyVisionSchema
            }
        )
    }

    fun toggleCamera() {
        _state.update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }

    fun toggleGuides() {
        _state.update { it.copy(showGuides = !it.showGuides) }
    }

    fun toggleAutoRadar() {
        _state.update { it.copy(autoRadarEnabled = !it.autoRadarEnabled) }
    }

    fun toggleVoiceCoach() {
        _state.update { it.copy(voiceCoachEnabled = !it.voiceCoachEnabled) }
    }

    fun setDimension(dimension: BodyDimension) {
        _state.update {
            it.copy(
                activeDimension = dimension,
                activeDrill = getDimensionInstantDrill(dimension)
            )
        }
    }

    private fun getDimensionInstantDrill(dimension: BodyDimension): String {
        return when (dimension) {
            BodyDimension.GENERAL -> "Colócate a 60-90 cm de la cámara para que se vean tu cabeza, hombros y pecho, y mira fijo al lente."
            BodyDimension.POSTURA -> "Columna de Oro: imagina un hilo invisible que eleva tu coronilla al techo y nivela ambos hombros."
            BodyDimension.MANOS_GESTOS -> "Zona de Influencia: sube tus manos a la altura del pecho con las palmas ligeramente abiertas."
            BodyDimension.CONTACTO_VISUAL -> "No mires tu propia imagen en la pantalla; clava tu mirada directamente en el lente físico de la cámara."
            BodyDimension.CARISMA_EXPRESION -> "Relaja la frente y la mandíbula, esboza una micro-sonrisa de serenidad y proyecta cercanía."
        }
    }

    fun analyzeCameraBitmap(
        bitmap: Bitmap,
        onVoiceAnnouncement: ((String) -> Unit)? = null
    ) {
        if (_state.value.isAnalyzing) return

        val currentDim = _state.value.activeDimension
        _state.update { it.copy(isAnalyzing = true, error = null) }

        viewModelScope.launch {
            try {
                val scaledBitmap = scaleBitmapForVision(bitmap, 768)
                val prompt = """
                    Eres AISO IA, coach biomecánico y experto en lenguaje no verbal del libro "Los secretos del orador exitoso".
                    Analiza con total realismo y honestidad esta fotografía capturada por la cámara del usuario en el módulo "Espejo Corporal 180°".
                    
                    Enfoque prioritario seleccionado por el usuario: ${currentDim.title} (${currentDim.targetPromptFocus}).
                    
                    REGLAS DE HONESTIDAD VISUAL:
                    1. Si en la imagen NO se ve ninguna persona (por ejemplo: se ve el techo, una pared, una mesa, oscuridad o un objeto), pon personDetected = false y todos los puntajes en 0, e indica en whatAiSees exactamente lo que se ve en la cámara pidiéndole al usuario colocarse frente al lente.
                    2. Si se ve a la persona, describe con precisión quirúrgica en whatAiSees cómo está posicionada: si su cabeza está centrada o inclinada, si sus ojos miran al lente de la cámara o hacia abajo a la pantalla, cómo están sus hombros, su expresión facial y si sus manos son visibles en la Zona de Influencia (pecho/torso).
                    3. Evalúa con puntajes reales (0 a 100) sin regalar calificaciones falsas. Si las manos no aparecen en el encuadre, da un puntaje moderado en handsScore (ej. 45-65) y recomiéndale alejar un poco el teléfono o elevar las manos a la Zona de Influencia.
                """.trimIndent()

                val response = withTimeout(45_000L) {
                    visionModel.generateContent(
                        content {
                            image(scaledBitmap)
                            text(prompt)
                        }
                    )
                }

                val rawJson = response.text ?: throw IllegalStateException("Respuesta vacía del modelo de visión.")
                val json = JSONObject(rawJson)

                val personDetected = json.optBoolean("personDetected", true)
                val whatAiSees = json.optString("whatAiSees", "")
                val postureScore = if (personDetected) json.optInt("postureScore", 75).coerceIn(0, 100) else 0
                val eyeScore = if (personDetected) json.optInt("eyeContactScore", 75).coerceIn(0, 100) else 0
                val handsScore = if (personDetected) json.optInt("handsScore", 70).coerceIn(0, 100) else 0
                val exprScore = if (personDetected) json.optInt("expressionScore", 78).coerceIn(0, 100) else 0
                val mentorFeedback = json.optString("mentorFeedback", "")
                val activeDrill = json.optString("activeDrill", getDimensionInstantDrill(currentDim))

                val strengthsArr = json.optJSONArray("strengths")
                val strengths = buildList {
                    if (strengthsArr != null) {
                        for (i in 0 until strengthsArr.length()) {
                            val item = strengthsArr.optString(i)
                            if (item.isNotBlank()) add(item)
                        }
                    }
                }

                val correctionsArr = json.optJSONArray("corrections")
                val corrections = buildList {
                    if (correctionsArr != null) {
                        for (i in 0 until correctionsArr.length()) {
                            val item = correctionsArr.optString(i)
                            if (item.isNotBlank()) add(item)
                        }
                    }
                }

                val newCount = _state.value.framesAnalyzed + 1
                val avgScore = if (personDetected) ((postureScore + eyeScore + handsScore + exprScore) / 4) else 0

                val historyEntry = BodyScanHistoryItem(
                    dimensionTitle = currentDim.title,
                    overallScore = avgScore,
                    whatAiSaw = whatAiSees,
                    primaryCorrection = corrections.firstOrNull() ?: mentorFeedback
                )

                _state.update { prev ->
                    prev.copy(
                        isAnalyzing = false,
                        personDetected = personDetected,
                        whatAiSees = whatAiSees,
                        feedback = mentorFeedback,
                        strengths = strengths,
                        corrections = corrections,
                        activeDrill = activeDrill,
                        postureScore = postureScore,
                        eyeContactScore = eyeScore,
                        handsScore = handsScore,
                        expressionScore = exprScore,
                        framesAnalyzed = newCount,
                        history = (listOf(historyEntry) + prev.history).take(10),
                        error = null
                    )
                }

                if (_state.value.voiceCoachEnabled && onVoiceAnnouncement != null) {
                    val spokenSummary = if (!personDetected) {
                        "No logro verte en el encuadre. $whatAiSees"
                    } else {
                        val firstCorrection = corrections.firstOrNull().orEmpty()
                        "Puntaje corporal $avgScore por ciento. $mentorFeedback $firstCorrection"
                    }
                    onVoiceAnnouncement(spokenSummary)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout analyzing body frame", e)
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        error = "El análisis visual tardó demasiado. Verifica tu conexión e inténtalo de nuevo."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error analyzing body frame with Gemini Vision", e)
                _state.update {
                    it.copy(
                        isAnalyzing = false,
                        error = e.localizedMessage ?: "No se pudo completar el análisis visual con IA."
                    )
                }
            }
        }
    }

    private fun scaleBitmapForVision(source: Bitmap, maxDim: Int): Bitmap {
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
}
