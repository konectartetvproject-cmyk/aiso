package com.example.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiClient"

data class InlineData(
    val mimeType: String,
    val data: String
)

data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null
)

data class Content(
    val role: String? = null,
    val parts: List<Part>
)

object GeminiClient {

    private val defaultGenerationConfig by lazy {
        generationConfig {
            temperature = 0.7f
            maxOutputTokens = 4096
        }
    }

    // Inicialización perezosa (by lazy) de los modelos oficiales de Firebase AI Logic
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = defaultGenerationConfig
        )
    }

    private val liteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = defaultGenerationConfig
        )
    }

    /**
     * Con Firebase AI Logic + App Check activo, la conexión a Gemini en la nube
     * no requiere clave API manual y está siempre habilitada.
     */
    fun isApiKeyConfigured(): Boolean = true

    private fun buildFirebasePromptContent(
        contents: List<Content>,
        systemPrompt: String?
    ): com.google.firebase.ai.type.Content {
        return content {
            val transcriptBuilder = StringBuilder()
            if (!systemPrompt.isNullOrBlank()) {
                transcriptBuilder.appendLine("=== INSTRUCCIONES DEL SISTEMA (MENTOR AISO IA) ===")
                transcriptBuilder.appendLine(systemPrompt.trim())
                transcriptBuilder.appendLine("=== FIN DE INSTRUCCIONES DEL SISTEMA ===")
                transcriptBuilder.appendLine()
            }

            if (contents.size > 1) {
                transcriptBuilder.appendLine("=== HISTORIAL RECIENTE DE LA CONVERSACIÓN ===")
                contents.dropLast(1).forEach { msg ->
                    val speaker = if (msg.role == "model") "Tutor AISO IA" else "Estudiante"
                    val msgText = msg.parts.mapNotNull { it.text }.joinToString("\n").trim()
                    if (msgText.isNotBlank()) {
                        transcriptBuilder.appendLine("$speaker: $msgText")
                    }
                }
                transcriptBuilder.appendLine("=== FIN DEL HISTORIAL ===")
                transcriptBuilder.appendLine()
            }

            val latest = contents.lastOrNull()
            if (latest != null) {
                latest.parts.forEach { part ->
                    val inline = part.inlineData
                    if (inline != null && inline.data.isNotBlank()) {
                        try {
                            val rawBytes = Base64.decode(inline.data, Base64.DEFAULT)
                            if (inline.mimeType.startsWith("image/")) {
                                val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                                if (bmp != null) {
                                    image(bmp)
                                } else {
                                    inlineData(rawBytes, inline.mimeType)
                                }
                            } else {
                                inlineData(rawBytes, inline.mimeType)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error decodificando adjunto multimodal", e)
                        }
                    }
                    if (!part.text.isNullOrBlank()) {
                        transcriptBuilder.appendLine("MENSAJE ACTUAL DEL ESTUDIANTE:")
                        transcriptBuilder.appendLine(part.text.trim())
                    }
                }
            }

            val finalPromptText = transcriptBuilder.toString().trim()
            if (finalPromptText.isNotBlank()) {
                text(finalPromptText)
            }
        }
    }

    /**
     * Transmite la respuesta real de Gemini en tiempo real (streaming) con timeout de 60s.
     * Lanza excepción si no hay red para que el ViewModel active el respaldo offline únicamente en ese caso.
     */
    suspend fun chatStream(
        contents: List<Content>,
        systemPrompt: String? = null,
        onChunk: (String) -> Unit
    ): String {
        val firebaseContent = buildFirebasePromptContent(contents, systemPrompt)
        val models = listOf(primaryModel, liteModel)
        var lastError: Exception? = null

        for (model in models) {
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    model.generateContentStream(firebaseContent).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) {
                            accumulated.append(piece)
                            onChunk(accumulated.toString())
                        }
                    }
                }
                val finalResult = accumulated.toString().trim()
                if (finalResult.isNotBlank()) {
                    return finalResult
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout en streaming de Firebase AI Logic", e)
                    lastError = e
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en modelo streaming de Firebase AI Logic, probando respaldo", e)
                lastError = e
            }
        }

        // Si el stream no devolvió fragmentos, intentamos llamada unaria antes de declarar fallo de red
        val unaryFallback = chat(contents, systemPrompt)
        if (unaryFallback.isNotBlank()) {
            onChunk(unaryFallback)
            return unaryFallback
        }
        throw lastError ?: IllegalStateException("No se pudo conectar con Gemini en la nube.")
    }

    /**
     * Consulta unaria a Gemini mediante Firebase AI Logic (`Firebase.ai`) con timeout de 60 segundos.
     */
    suspend fun chat(contents: List<Content>, systemPrompt: String? = null): String {
        val firebaseContent = buildFirebasePromptContent(contents, systemPrompt)
        val models = listOf(primaryModel, liteModel)

        for (model in models) {
            try {
                val response = withTimeout(60_000L) {
                    model.generateContent(firebaseContent)
                }
                val text = response.text?.trim().orEmpty()
                if (text.isNotBlank()) {
                    return text
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout de 60s en generación Firebase AI Logic", e)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en generación con Firebase AI Logic", e)
            }
        }
        return ""
    }

    suspend fun analyzeLiveVideoFrame(bitmap: Bitmap, speechNotes: String = ""): Result<String> {
        val localCoachingFallback = if (speechNotes.isNotBlank()) {
            "Proyecta tu diafragma al hablar, cuida tus pausas estratégicas y mantén las manos en la zona de poder entre el pecho y la cintura."
        } else {
            "Excelente presencia escénica. Relaja los hombros, mantén contacto visual constante en la lente y respira desde el diafragma."
        }

        if (!com.example.util.AiQuotaManager.canMakeRequest()) {
            return Result.success(localCoachingFallback)
        }

        val prompt = if (speechNotes.isNotBlank()) {
            "Analiza la postura corporal, contacto visual y presencia escénica del orador. Notas de su discurso: $speechNotes. Da un consejo directo, motivador y breve (máximo 2 líneas) basado en 'Los secretos del orador exitoso'."
        } else {
            "Analiza la postura corporal, mirada y presencia escénica del orador frente a la cámara. Da una recomendación correctiva o de refuerzo positiva muy breve (máximo 2 líneas) para mejorar su impacto."
        }

        return try {
            com.example.util.AiQuotaManager.recordUsage(inputTokens = 350, outputTokens = 80)
            val response = withTimeout(45_000L) {
                primaryModel.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            }
            val text = response.text?.trim()?.ifBlank { localCoachingFallback } ?: localCoachingFallback
            Result.success(text)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Timeout analizando frame en vivo", e)
                Result.success(localCoachingFallback)
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en analyzeLiveVideoFrame con Firebase AI Logic", e)
            Result.success(localCoachingFallback)
        }
    }

    suspend fun transcribeAndAnalyzeSpeechEditorial(
        rawTranscript: String,
        audioBytes: ByteArray?,
        durationSeconds: Int
    ): String {
        if (!com.example.util.AiQuotaManager.canMakeRequest()) {
            return ""
        }

        val prompt = """
            Eres el Editor y Mentor Principal de la Academia Internacional de Oratoria (AISO), basado en el libro «Los secretos del orador exitoso» de Carlos Enrique Lopez Adames.
            El estudiante acaba de pronunciar un discurso en voz alta (duración: $durationSeconds segundos).
            ${if (rawTranscript.isNotBlank()) "Transcripción preliminar capturada por voz: \"$rawTranscript\"" else "Escucha atentamente el archivo de audio adjunto."}
            IMPORTANTE: NUNCA uses códigos internos ni números de índice (no escribas I01, C01, T01, IP01, IE05, v07, Cap. ni Hoja).

            Entrega tu análisis dividido EXACTAMENTE en estas 3 secciones separadas por los encabezados indicados:

            [SECCION_EDITORIAL]
            Transcribe el discurso completo del estudiante en una VERSIÓN EDITORIAL ORDENADA Y LIMPIA:
            - Elimina muletillas (eh, este, o sea, bueno), titubeos y repeticiones involuntarias.
            - Aplica puntuación impecable, párrafos claros y precisión léxica.
            - Ordénalo siguiendo el flujo natural de los 11 Pasos y el Método AISO (Apertura → Concepto → Historia → Técnicas o Consejos → Conclusión), respetando las ideas originales del estudiante.

            [SECCION_ACIERTOS]
            Resalta con viñetas claras LO BUENO del discurso del estudiante:
            - Qué ideas, frases, intención, propósito, estructura o conexión con la audiencia logró bien.

            [SECCION_CORRECCIONES]
            Indica con viñetas prácticas las CORRECCIONES Y CÓMO MEJORAR EL MENSAJE según el Método AISO:
            - Qué mejorar en su Apertura (orden Saludo → Técnica de Inicio → Nombre → Tema), en el Desarrollo AISO (Concepto → Historia → Técnicas y sus puentes), en el Cierre (Anunciar conclusión → Técnica de Conclusión → Gracias), precisión de palabras y «Un solo ajuste concreto» para su próxima toma sin leer.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                primaryModel.generateContent(
                    content {
                        if (audioBytes != null && audioBytes.isNotEmpty() && audioBytes.size <= 15_000_000) {
                            inlineData(audioBytes, "audio/mp4")
                        }
                        text(prompt)
                    }
                )
            }
            val resultText = response.text?.trim().orEmpty()
            if (resultText.isNotBlank()) {
                com.example.util.AiQuotaManager.recordTextUsage(rawTranscript.ifBlank { "audio_$durationSeconds" }, resultText)
            }
            resultText
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                Log.e(TAG, "Timeout en transcribeAndAnalyzeSpeechEditorial", e)
                ""
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en transcribeAndAnalyzeSpeechEditorial con Firebase AI Logic", e)
            ""
        }
    }

    suspend fun testConnection(): String {
        return try {
            val response = withTimeout(30_000L) {
                primaryModel.generateContent("Responde únicamente: OK")
            }
            if (!response.text.isNullOrBlank()) {
                "✅ Tutor AISO IA Conectado en Vivo a Gemini (Firebase AI Logic • gemini-3.8-flash)."
            } else {
                "✅ Motor AISO IA Activo."
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                "⏳ Tiempo de espera agotado al verificar conexión con Gemini."
            } else {
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en testConnection", e)
            "⚠️ Sin conexión a internet; operando con respaldo local offline."
        }
    }
}
