package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.InlineData
import com.example.network.Part
import com.example.util.AiQuotaManager
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ScanAndLearnVM"

enum class ScanSourceType {
    NONE,
    CAMERA_PHOTO,
    GALLERY_IMAGE,
    PDF_DOCUMENT,
    PASTED_TEXT
}

data class ScanExerciseItem(
    val id: String,
    val inductiveHint: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val reasoningExplanation: String
)

data class ScanFeynmanChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelSimpleAnswer: String
)

data class ScanInteractiveLesson(
    val title: String,
    val depthLevel: String,
    val sourceLabel: String,
    val everydayAnalogy: String,
    val keyPrinciples: List<String>,
    val exercises: List<ScanExerciseItem>,
    val feynmanChallenge: ScanFeynmanChallenge,
    val isFromCloudAi: Boolean = true
)

class ScanAndLearnViewModel : ViewModel() {

    val depthLevels = listOf("Básico", "Intermedio", "Experto")

    val quickDocumentChatPrompts = listOf(
        "📌 Hazme un resumen de los puntos clave de este material",
        "💡 Explícame la idea más difícil del apunte con una analogía",
        "🧩 Hazme una pregunta de examen basada en este archivo",
        "🛠️ ¿Cómo puedo aplicar lo que dice este documento en la práctica?"
    )

    private val _selectedDepth = MutableStateFlow("Intermedio")
    val selectedDepth: StateFlow<String> = _selectedDepth.asStateFlow()

    private val _sourceType = MutableStateFlow(ScanSourceType.NONE)
    val sourceType: StateFlow<ScanSourceType> = _sourceType.asStateFlow()

    private val _sourceDisplayName = MutableStateFlow("")
    val sourceDisplayName: StateFlow<String> = _sourceDisplayName.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _pdfBytes = MutableStateFlow<ByteArray?>(null)
    private val _pdfPageCount = MutableStateFlow(0)
    val pdfPageCount: StateFlow<Int> = _pdfPageCount.asStateFlow()

    private val _pastedText = MutableStateFlow("")
    val pastedText: StateFlow<String> = _pastedText.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingMoreExercises = MutableStateFlow(false)
    val isGeneratingMoreExercises: StateFlow<Boolean> = _isGeneratingMoreExercises.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _currentLesson = MutableStateFlow<ScanInteractiveLesson?>(null)
    val currentLesson: StateFlow<ScanInteractiveLesson?> = _currentLesson.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<TopicChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<TopicChatMessage>> = _chatMessages.asStateFlow()

    private val _feynmanResult = MutableStateFlow<FeynmanEvaluationResult?>(null)
    val feynmanResult: StateFlow<FeynmanEvaluationResult?> = _feynmanResult.asStateFlow()

    private var exerciseBatchCounter = 0

    // Schema JSON estructurado con Schema.obj según las guías de Firebase AI Logic
    private val scanLessonSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Título claro del tema detectado en el material del usuario"),
                "everydayAnalogy" to Schema.string("Lección general inductiva (2 a 3 párrafos) que parte de una analogía cotidiana para explicar la idea central del apunte o documento subido"),
                "keyPrinciples" to Schema.array(
                    items = Schema.string("Principio o punto clave extraído directamente del documento"),
                    description = "Lista de 3 principios clave extraídos del material"
                ),
                "exercises" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "inductiveHint" to Schema.string("Cápsula inductiva previa ('Observa y Deduce') con 1 o 2 hechos o pistas del material para que el usuario deduzca la respuesta correcta sin regalarla explícitamente"),
                            "question" to Schema.string("Pregunta de comprensión aplicada basada 100% en el material subido"),
                            "options" to Schema.array(
                                items = Schema.string("Opción de respuesta"),
                                description = "Exactamente 4 opciones de respuesta"
                            ),
                            "correctIndex" to Schema.integer("Índice de la respuesta correcta entre 0 y 3"),
                            "reasoningExplanation" to Schema.string("Explicación detallada de por qué es correcta según el material y la pista inductiva")
                        )
                    ),
                    description = "Lista de 4 ejercicios interactivos con cápsula inductiva previa basados en el material"
                ),
                "feynmanChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Reto para que el usuario explique con su voz la enseñanza principal del archivo subido"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su explicación oral"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Concepto o término clave del archivo"),
                            description = "4 conceptos clave extraídos del archivo"
                        ),
                        "modelSimpleAnswer" to Schema.string("Explicación sencilla modelo en 2-3 oraciones basada en el archivo")
                    )
                )
            )
        )
    }

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.6f
                responseMimeType = "application/json"
                responseSchema = scanLessonSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.6f
                responseMimeType = "application/json"
                responseSchema = scanLessonSchema
            }
        )
    }

    private val textCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.6f
            }
        )
    }

    fun selectDepth(depth: String) {
        _selectedDepth.value = depth
    }

    fun updatePastedText(text: String) {
        _pastedText.value = text
        if (text.isNotBlank()) {
            _sourceType.value = ScanSourceType.PASTED_TEXT
            _sourceDisplayName.value = "Apuntes en texto (${text.trim().split(Regex("\\s+")).size} palabras)"
            _previewBitmap.value = null
            _pdfBytes.value = null
            _pdfPageCount.value = 0
        } else if (_sourceType.value == ScanSourceType.PASTED_TEXT) {
            _sourceType.value = ScanSourceType.NONE
            _sourceDisplayName.value = ""
        }
    }

    fun onCameraBitmapCaptured(bitmap: Bitmap) {
        val scaled = scaleBitmapDown(bitmap, maxDimension = 1400)
        _previewBitmap.value = scaled
        _pdfBytes.value = null
        _pdfPageCount.value = 0
        _sourceType.value = ScanSourceType.CAMERA_PHOTO
        _sourceDisplayName.value = "Foto de apuntes capturada con cámara (${scaled.width}x${scaled.height})"
        _statusMessage.value = null
    }

    fun onGalleryImageSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val fileName = queryFileName(context, uri) ?: "Imagen de galería"
                    val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                    if (rawBitmap != null) {
                        scaleBitmapDown(rawBitmap, maxDimension = 1400) to fileName
                    } else null
                } catch (e: Exception) {
                    Log.e(TAG, "Error leyendo imagen de galería", e)
                    null
                }
            }
            if (loaded != null) {
                _previewBitmap.value = loaded.first
                _pdfBytes.value = null
                _pdfPageCount.value = 0
                _sourceType.value = ScanSourceType.GALLERY_IMAGE
                _sourceDisplayName.value = loaded.second
                _statusMessage.value = null
            } else {
                _statusMessage.value = "No se pudo leer la imagen seleccionada."
            }
        }
    }

    fun onPdfDocumentSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loadedPdf = withContext(Dispatchers.IO) {
                try {
                    val fileName = queryFileName(context, uri) ?: "Documento.pdf"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes == null || bytes.isEmpty()) return@withContext null

                    // Renderizar miniatura de la primera página con PdfRenderer para vista previa y respaldo visual
                    var firstPageBitmap: Bitmap? = null
                    var pageCount = 1
                    try {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            val renderer = PdfRenderer(pfd)
                            pageCount = renderer.pageCount.coerceAtLeast(1)
                            if (renderer.pageCount > 0) {
                                val page = renderer.openPage(0)
                                val bmp = Bitmap.createBitmap(
                                    page.width.coerceAtLeast(1),
                                    page.height.coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                page.close()
                                firstPageBitmap = scaleBitmapDown(bmp, maxDimension = 1200)
                            }
                            renderer.close()
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "No se pudo renderizar miniatura de PDF, se enviará binario directo", e)
                    }

                    Triple(fileName, bytes, firstPageBitmap to pageCount)
                } catch (e: Exception) {
                    Log.e(TAG, "Error leyendo archivo PDF", e)
                    null
                }
            }

            if (loadedPdf != null) {
                val (fileName, bytes, pageInfo) = loadedPdf
                if (bytes.size > 19_000_000) {
                    _statusMessage.value = "El PDF supera los 19 MB. Por favor elige un PDF más ligero o sube una captura."
                    return@launch
                }
                _pdfBytes.value = bytes
                _previewBitmap.value = pageInfo.first
                _pdfPageCount.value = pageInfo.second
                _sourceType.value = ScanSourceType.PDF_DOCUMENT
                _sourceDisplayName.value = "$fileName (${pageInfo.second} pág.)"
                _statusMessage.value = null
            } else {
                _statusMessage.value = "No se pudo abrir el archivo PDF seleccionado."
            }
        }
    }

    fun clearLoadedMaterial() {
        _sourceType.value = ScanSourceType.NONE
        _sourceDisplayName.value = ""
        _previewBitmap.value = null
        _pdfBytes.value = null
        _pdfPageCount.value = 0
        _pastedText.value = ""
        _statusMessage.value = null
    }

    fun selectAnswer(exerciseId: String, optionIndex: Int) {
        if (_selectedAnswers.value.containsKey(exerciseId)) return
        _selectedAnswers.value = _selectedAnswers.value + (exerciseId to optionIndex)
    }

    fun resetExercises() {
        _selectedAnswers.value = emptyMap()
    }

    fun clearFeynmanResult() {
        _feynmanResult.value = null
    }

    fun hasMaterialReady(): Boolean {
        return when (_sourceType.value) {
            ScanSourceType.CAMERA_PHOTO, ScanSourceType.GALLERY_IMAGE -> _previewBitmap.value != null
            ScanSourceType.PDF_DOCUMENT -> _pdfBytes.value != null || _previewBitmap.value != null
            ScanSourceType.PASTED_TEXT -> _pastedText.value.isNotBlank()
            ScanSourceType.NONE -> false
        }
    }

    fun transformMaterialIntoInteractiveClass() {
        if (!hasMaterialReady() || _isLoading.value) {
            _statusMessage.value = "Primero toma una foto, sube una imagen/PDF o pega tus apuntes."
            return
        }

        val depth = _selectedDepth.value
        val sourceLabel = _sourceDisplayName.value.ifBlank { "Material de estudio" }
        exerciseBatchCounter = 0

        _isLoading.value = true
        _statusMessage.value = null
        _selectedAnswers.value = emptyMap()
        _feynmanResult.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val fallback = buildFallbackLessonFromMaterial(sourceLabel, depth, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = fallback
                    resetDocumentChat(fallback)
                    return@launch
                }

                val prompt = buildMultimodalInductivePrompt(depth, batchNumber = 1)
                val cloudLesson = requestMultimodalLessonFromGemini(prompt, sourceLabel, depth)
                if (cloudLesson != null) {
                    _currentLesson.value = cloudLesson
                    resetDocumentChat(cloudLesson)
                } else {
                    val fallback = buildFallbackLessonFromMaterial(sourceLabel, depth, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = fallback
                    resetDocumentChat(fallback)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout transformando material con Gemini", e)
                    val fallback = buildFallbackLessonFromMaterial(sourceLabel, depth, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = fallback
                    resetDocumentChat(fallback)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error transformando material en clase interactiva", e)
                val fallback = buildFallbackLessonFromMaterial(sourceLabel, depth, _pastedText.value, exerciseBatchCounter)
                _currentLesson.value = fallback
                resetDocumentChat(fallback)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreExercisesFromMaterial() {
        val current = _currentLesson.value ?: return
        if (_isGeneratingMoreExercises.value || _isLoading.value) return

        _isGeneratingMoreExercises.value = true
        exerciseBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineMore = buildFallbackLessonFromMaterial(current.sourceLabel, current.depthLevel, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.exercises.joinToString(" | ") { it.question }
                val prompt = buildMultimodalInductivePrompt(
                    depth = current.depthLevel,
                    batchNumber = exerciseBatchCounter + 1,
                    avoidQuestions = previousQuestions
                )

                val newLesson = requestMultimodalLessonFromGemini(prompt, current.sourceLabel, current.depthLevel)
                if (newLesson != null && newLesson.exercises.isNotEmpty()) {
                    _currentLesson.value = current.copy(exercises = newLesson.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    val offlineMore = buildFallbackLessonFromMaterial(current.sourceLabel, current.depthLevel, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineMore = buildFallbackLessonFromMaterial(current.sourceLabel, current.depthLevel, _pastedText.value, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando más ejercicios del archivo", e)
                val offlineMore = buildFallbackLessonFromMaterial(current.sourceLabel, current.depthLevel, _pastedText.value, exerciseBatchCounter)
                _currentLesson.value = current.copy(exercises = offlineMore.exercises)
                _selectedAnswers.value = emptyMap()
            } finally {
                _isGeneratingMoreExercises.value = false
            }
        }
    }

    fun sendDocumentChatMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[📌💡🧩🛠️]+\\s*"), "")
            .trim()
        val current = _currentLesson.value ?: return
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val userMsg = TopicChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholder = TopicChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Analizando tu material..."
        )

        _chatMessages.value = _chatMessages.value + userMsg + placeholder
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres el Tutor de Estudio Inductivo del archivo subido por el estudiante.
                    Título detectado del material: "${current.title}" (Nivel: ${current.depthLevel}).
                    Lección inductiva base del material: "${current.everydayAnalogy}"
                    Principios clave extraídos del material:
                    ${current.keyPrinciples.joinToString("\n") { "- $it" }}
                    ${if (_pastedText.value.isNotBlank()) "\nTexto original del estudiante:\n${_pastedText.value.take(5000)}" else ""}

                    REGLA OBLIGATORIA:
                    - Responde basándote 100% en el material subido por el estudiante y sus principios clave.
                    - Usa el método inductivo (ejemplos claros que lleven a deducir la conclusión).
                    - Sé claro, estructurado y breve en español (máximo 160 palabras).
                """.trimIndent()

                val latestParts = mutableListOf<Part>()
                val bmp = _previewBitmap.value
                val pdf = _pdfBytes.value
                if (pdf != null && pdf.size <= 15_000_000) {
                    latestParts.add(
                        Part(
                            inlineData = InlineData(
                                mimeType = "application/pdf",
                                data = Base64.encodeToString(pdf, Base64.NO_WRAP)
                            )
                        )
                    )
                } else if (bmp != null) {
                    val jpegBytes = bitmapToJpegBytes(bmp)
                    latestParts.add(
                        Part(
                            inlineData = InlineData(
                                mimeType = "image/jpeg",
                                data = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                            )
                        )
                    )
                }
                latestParts.add(Part(text = cleanQuestion))

                val historyContents = _chatMessages.value
                    .dropLast(2)
                    .takeLast(4)
                    .map { msg ->
                        Content(
                            role = if (msg.isUser) "user" else "model",
                            parts = listOf(Part(text = msg.text))
                        )
                    } + Content(role = "user", parts = latestParts)

                val finalReply = GeminiClient.chatStream(
                    contents = historyContents,
                    systemPrompt = systemPrompt,
                    onChunk = { chunk ->
                        _chatMessages.value = _chatMessages.value.map { m ->
                            if (m.id == aiMsgId) m.copy(text = chunk) else m
                        }
                    }
                )

                if (finalReply.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalReply)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = finalReply) else m
                    }
                } else {
                    val fallback = buildOfflineDocumentChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = fallback) else m
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineDocumentChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = fallback) else m
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en chat del archivo", e)
                val fallback = buildOfflineDocumentChatReply(current, cleanQuestion)
                _chatMessages.value = _chatMessages.value.map { m ->
                    if (m.id == aiMsgId) m.copy(text = fallback) else m
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluateFeynmanExplanation(spokenTranscript: String) {
        val current = _currentLesson.value ?: return
        val challenge = current.feynmanChallenge
        val normalizedSpoken = spokenTranscript.lowercase(Locale("es", "ES"))

        val conceptChecks = challenge.keyConcepts.map { concept ->
            val tokens = concept.lowercase(Locale("es", "ES"))
                .split(Regex("\\s+"))
                .filter { it.length >= 4 }
            val matched = if (tokens.isEmpty()) {
                normalizedSpoken.contains(concept.lowercase(Locale("es", "ES")))
            } else {
                tokens.any { t -> normalizedSpoken.contains(t.take(4)) }
            }
            concept to matched
        }

        val matchedCount = conceptChecks.count { it.second }
        val lengthBonus = (spokenTranscript.split(Regex("\\s+")).size * 3).coerceAtMost(35)
        val score = if (conceptChecks.isNotEmpty()) {
            (((matchedCount.toFloat() / conceptChecks.size) * 65).toInt() + lengthBonus).coerceIn(25, 100)
        } else {
            75
        }

        val initialFeedback = when {
            score >= 85 -> "¡Excelente dominio del archivo! Explicaste «${current.title}» con tus propias palabras integrando los conceptos clave del material."
            score >= 60 -> "¡Muy buena síntesis! Comprendiste la idea central del apunte. Intenta integrar también los términos resaltados en ámbar para redondear tu explicación."
            else -> "¡Buen intento! Revisa la analogía cotidiana y los 3 principios del archivo, y vuelve a explicarlo con tus palabras como si se lo enseñaras a un compañero."
        }

        _feynmanResult.value = FeynmanEvaluationResult(
            spokenText = spokenTranscript,
            clarityScorePercent = score,
            matchedConcepts = conceptChecks,
            aiFeedback = initialFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingFeynman.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un evaluador del Método Feynman sobre el documento "${current.title}" (Nivel ${current.depthLevel}).
                    Principios clave del archivo: ${current.keyPrinciples.joinToString(" | ")}
                    Conceptos esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Lo que el estudiante explicó con su voz: "$spokenTranscript"

                    Evalúa en español (máximo 65 palabras) con tono motivador:
                    1. Qué conceptos del material explicó con claridad.
                    2. Qué punto específico del documento debería reforzar en su próxima explicación.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    textCoachModel.generateContent(prompt)
                }
                val aiAdvice = response.text?.trim().orEmpty()
                if (aiAdvice.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiAdvice)
                    _feynmanResult.value = _feynmanResult.value?.copy(aiFeedback = aiAdvice)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando Feynman del archivo", e)
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private fun buildMultimodalInductivePrompt(
        depth: String,
        batchNumber: Int,
        avoidQuestions: String = ""
    ): String {
        val avoidClause = if (avoidQuestions.isNotBlank()) {
            "\n- NO repitas ninguna de estas preguntas anteriores: $avoidQuestions"
        } else ""

        val textNotesSection = if (_pastedText.value.isNotBlank()) {
            "\n=== TEXTO / APUNTES PROPORCIONADOS POR EL USUARIO ===\n${_pastedText.value.take(12000)}\n=== FIN DE LOS APUNTES ===\n"
        } else ""

        return """
            Actúa como un pedagogo experto en Aprendizaje Inductivo y diseño instruccional.
            Analiza detenidamente el material adjunto por el estudiante (imagen de apuntes, documento PDF o texto pegado) para el Nivel de profundidad: "$depth" (Serie #$batchNumber).
            $textNotesSection
            INSTRUCCIONES PEDAGÓGICAS OBLIGATORIAS:
            1. Basa el 100% del contenido en el material proporcionado por el usuario (NO inventes temas externos ni mezcles otros temas).
            2. Genera:
               - "title": Título claro del tema detectado en el material.
               - "everydayAnalogy": Lección general inductiva (2 a 3 párrafos claros) que parte de una analogía cotidiana para explicar la idea central del apunte y llevar al estudiante de lo concreto a la regla general.
               - "keyPrinciples": Lista de 3 principios clave extraídos directamente del documento.
               - "exercises": Lista de 4 ejercicios interactivos sobre el material. Cada ejercicio DEBE incluir:
                 * "inductiveHint": Cápsula inductiva previa ("Observa y Deduce") con 1 o 2 hechos o pistas lógicas del material para que el usuario deduzca la respuesta correcta por sí mismo sin regalarla explícitamente.
                 * "question": Pregunta de comprensión aplicada sobre el material.
                 * "options": Exactamente 4 opciones de respuesta.
                 * "correctIndex": Índice de la respuesta correcta (0 a 3).
                 * "reasoningExplanation": Explicación detallada de por qué es correcta según el documento.
               - "feynmanChallenge": Reto de voz con "promptQuestion", "guidingHint", "keyConcepts" (4 términos clave del archivo) y "modelSimpleAnswer".$avoidClause

            Devuelve únicamente un objeto JSON válido con esos campos exactos.
        """.trimIndent()
    }

    private suspend fun requestMultimodalLessonFromGemini(
        prompt: String,
        sourceLabel: String,
        depth: String
    ): ScanInteractiveLesson? {
        val bmp = _previewBitmap.value
        val pdf = _pdfBytes.value

        val multimodalContent = content {
            if (pdf != null && pdf.size <= 15_000_000) {
                inlineData(pdf, "application/pdf")
            } else if (bmp != null) {
                image(bmp)
            }
            text(prompt)
        }

        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(60_000L) {
                    model.generateContent(multimodalContent)
                }
                val rawText = response.text?.trim().orEmpty()
                if (rawText.isNotBlank()) {
                    val parsed = parseScanLessonJsonOrNull(rawText, sourceLabel, depth)
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawText)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo multimodal de Escanea y Aprende", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo multimodal estructurado, probando respaldo", e)
            }
        }

        // Si el envío del PDF binario falló pero tenemos miniatura renderizada de la primera página, reintentar con la imagen
        if (pdf != null && bmp != null) {
            try {
                val imageFallbackContent = content {
                    image(bmp)
                    text(prompt)
                }
                val response = withTimeout(45_000L) {
                    structuredModel.generateContent(imageFallbackContent)
                }
                val rawText = response.text?.trim().orEmpty()
                if (rawText.isNotBlank()) {
                    val parsed = parseScanLessonJsonOrNull(rawText, sourceLabel, depth)
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawText)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en respaldo por imagen de página PDF", e)
            }
        }

        // Respaldo adicional mediante GeminiClient.chat
        try {
            val parts = mutableListOf<Part>()
            if (bmp != null) {
                val jpegBytes = bitmapToJpegBytes(bmp)
                parts.add(
                    Part(
                        inlineData = InlineData(
                            mimeType = "image/jpeg",
                            data = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                        )
                    )
                )
            }
            parts.add(Part(text = prompt))
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = parts)),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido sin bloques markdown basado 100% en el material del usuario."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseScanLessonJsonOrNull(rawChatJson, sourceLabel, depth)
                if (parsed != null && parsed.exercises.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para Escanea y Aprende", e)
        }

        return null
    }

    private fun parseScanLessonJsonOrNull(
        rawInput: String,
        sourceLabel: String,
        depth: String
    ): ScanInteractiveLesson? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val title = json.optString("title", sourceLabel).ifBlank { sourceLabel }
            val analogy = json.optString("everydayAnalogy").trim()

            val principlesArray = json.optJSONArray("keyPrinciples")
            val principles = mutableListOf<String>()
            if (principlesArray != null) {
                for (i in 0 until principlesArray.length()) {
                    val p = principlesArray.optString(i).trim()
                    if (p.isNotBlank()) principles.add(p)
                }
            }

            val exercisesArray = json.optJSONArray("exercises")
            val exercises = mutableListOf<ScanExerciseItem>()
            if (exercisesArray != null) {
                for (i in 0 until exercisesArray.length()) {
                    val item = exercisesArray.optJSONObject(i) ?: continue
                    val optsJson = item.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optsJson != null) {
                        for (j in 0 until optsJson.length()) {
                            val opt = optsJson.optString(j).trim()
                            if (opt.isNotBlank()) opts.add(opt)
                        }
                    }
                    val question = item.optString("question").trim()
                    val hint = item.optString("inductiveHint").trim()
                    if (opts.size >= 2 && question.isNotBlank()) {
                        val safeCorrect = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        exercises.add(
                            ScanExerciseItem(
                                id = "scan_ex_${System.currentTimeMillis()}_$i",
                                inductiveHint = hint.ifBlank {
                                    "Observa los datos principales expuestos en el material sobre «$title» y relaciónalos con su consecuencia directa."
                                },
                                question = question,
                                options = opts,
                                correctIndex = safeCorrect,
                                reasoningExplanation = item.optString(
                                    "reasoningExplanation",
                                    "¡Deducción correcta basada en tu material de estudio!"
                                )
                            )
                        )
                    }
                }
            }

            if (exercises.isEmpty()) return null

            val fallback = buildFallbackLessonFromMaterial(sourceLabel, depth, _pastedText.value, exerciseBatchCounter)
            val feynmanObj = json.optJSONObject("feynmanChallenge")
            val feynman = if (feynmanObj != null) {
                val conceptsJson = feynmanObj.optJSONArray("keyConcepts")
                val concepts = mutableListOf<String>()
                if (conceptsJson != null) {
                    for (k in 0 until conceptsJson.length()) {
                        val c = conceptsJson.optString(k).trim()
                        if (c.isNotBlank()) concepts.add(c)
                    }
                }
                ScanFeynmanChallenge(
                    promptQuestion = feynmanObj.optString("promptQuestion").ifBlank { fallback.feynmanChallenge.promptQuestion },
                    guidingHint = feynmanObj.optString("guidingHint").ifBlank { fallback.feynmanChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { fallback.feynmanChallenge.keyConcepts },
                    modelSimpleAnswer = feynmanObj.optString("modelSimpleAnswer").ifBlank { fallback.feynmanChallenge.modelSimpleAnswer }
                )
            } else {
                fallback.feynmanChallenge
            }

            ScanInteractiveLesson(
                title = title,
                depthLevel = depth,
                sourceLabel = sourceLabel,
                everydayAnalogy = analogy.ifBlank { fallback.everydayAnalogy },
                keyPrinciples = principles.ifEmpty { fallback.keyPrinciples },
                exercises = exercises,
                feynmanChallenge = feynman,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de Escanea y Aprende", e)
            null
        }
    }

    private fun resetDocumentChat(lesson: ScanInteractiveLesson) {
        _chatMessages.value = listOf(
            TopicChatMessage(
                id = "doc_welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "¡He analizado tu material «${lesson.title}» (Nivel ${lesson.depthLevel})! En las pestañas tienes la lección con analogía cotidiana y ${lesson.exercises.size} ejercicios inductivos. Pregúntame aquí cualquier duda específica sobre tu archivo."
            )
        )
    }

    private fun buildOfflineDocumentChatReply(lesson: ScanInteractiveLesson, question: String): String {
        val principlesText = lesson.keyPrinciples.joinToString("\n") { "• $it" }
        return "Basándonos directamente en tu material «${lesson.title}» para responder a «$question»:\n\n" +
            "${lesson.everydayAnalogy}\n\n" +
            "Recuerda los 3 principios clave extraídos de tu apunte:\n$principlesText"
    }

    private fun buildFallbackLessonFromMaterial(
        sourceLabel: String,
        depth: String,
        pastedNotes: String,
        batchSeed: Int
    ): ScanInteractiveLesson {
        val ts = System.currentTimeMillis() + batchSeed
        val cleanNotes = pastedNotes.trim()
        val sentences = cleanNotes
            .split(Regex("[.\\n!?]+"))
            .map { it.trim() }
            .filter { it.length >= 18 }

        val detectedTitle = when {
            sentences.isNotEmpty() -> sentences.first().take(55)
            sourceLabel.isNotBlank() -> sourceLabel.replace(".pdf", "", ignoreCase = true)
            else -> "Apuntes Escaneados"
        }

        val p1 = sentences.getOrNull(0) ?: "El material establece una relación directa entre los conceptos iniciales y su aplicación práctica."
        val p2 = sentences.getOrNull(1) ?: "Cada idea secundaria del documento refuerza la tesis central mediante evidencia y estructura lógica."
        val p3 = sentences.getOrNull(2) ?: "Para dominar el contenido del archivo es indispensable conectar las causas descritas con sus efectos."

        val keywords = cleanNotes
            .split(Regex("[^A-Za-záéíóúÁÉÍÓÚñÑ0-9]+"))
            .filter { it.length >= 6 }
            .distinct()
            .take(4)
            .ifEmpty { listOf("Idea Central", "Evidencia", "Causa y Efecto", "Aplicación") }

        return ScanInteractiveLesson(
            title = detectedTitle,
            depthLevel = depth,
            sourceLabel = sourceLabel,
            everydayAnalogy = "Imagina que tu material «$detectedTitle» es como el plano maestro de un arquitecto: cada sección no está puesta al azar, sino que sostiene a la siguiente.\n\nAl observar tus apuntes de forma inductiva, partimos de los hechos concretos registrados en el documento ($p1) para descubrir la regla general que conecta todo el tema y poder aplicarla en preguntas reales.",
            keyPrinciples = listOf(p1, p2, p3),
            exercises = listOf(
                ScanExerciseItem(
                    id = "fb_scan_${ts}_1",
                    inductiveHint = "Observa y Deduce: En la primera parte de tu material se destaca lo siguiente: «$p1». Fíjate en cuál es el propósito principal de esa afirmación.",
                    question = "1. A partir de esa primera observación extraída de tu material, ¿cuál es el fundamento central sobre el que se construye el apunte?",
                    options = listOf(
                        p1,
                        "Ignorar por completo los datos iniciales del documento y actuar al azar.",
                        "Contradecir la premisa principal sin aportar ninguna evidencia.",
                        "Eliminar la relación entre los conceptos principales del texto."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Correcto! Como anticipaba la cápsula inductiva, esa premisa es la base directa sobre la que se apoya tu material."
                ),
                ScanExerciseItem(
                    id = "fb_scan_${ts}_2",
                    inductiveHint = "Observa y Deduce: El segundo punto clave detectado en tu archivo señala: «$p2». Analiza cómo complementa a la idea inicial.",
                    question = "2. Siguiendo la progresión lógica de tus apuntes, ¿qué función cumple este segundo principio dentro del tema?",
                    options = listOf(
                        "Desarrolla y respalda la idea central conectando los datos del documento: «$p2».",
                        "Niega la existencia del tema tratado en el documento.",
                        "Cambia a una disciplina ajena que no aparece en los apuntes.",
                        "Propone memorizar palabras sueltas sin entender su relación."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Muy bien deducido! En un estudio inductivo, el segundo bloque de evidencia consolida el patrón observado al inicio."
                ),
                ScanExerciseItem(
                    id = "fb_scan_${ts}_3",
                    inductiveHint = "Observa y Deduce: En la tercera conclusión del material encontramos: «$p3». Pregúntate qué ocurre cuando llevas este concepto a un caso práctico.",
                    question = "3. Si aplicas esta conclusión de tu material a un escenario real de evaluación, ¿qué resultado obtienes?",
                    options = listOf(
                        "Se confirma que «$p3», permitiendo resolver problemas prácticos del tema con criterio.",
                        "No tiene ninguna utilidad práctica ni teórica.",
                        "Se pierde la conexión entre la causa y el resultado.",
                        "Solo funciona si se ignora el resto del documento."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Exacto! La cápsula inductiva muestra cómo el tercer principio traduce la teoría del apunte en aplicación real."
                ),
                ScanExerciseItem(
                    id = "fb_scan_${ts}_4",
                    inductiveHint = "Observa y Deduce: Si unes los tres principios clave extraídos de «$detectedTitle», notarás que todos comparten un mismo hilo conductor.",
                    question = "4. Al integrar los 3 principios de tu material, ¿cuál es la mejor manera de demostrar que has dominado el documento?",
                    options = listOf(
                        "Explicar con tus propias palabras cómo se conectan la premisa inicial, el desarrollo y la aplicación práctica del archivo.",
                        "Leer únicamente el título del archivo sin revisar sus principios.",
                        "Estudiar los párrafos de forma aislada sin relacionarlos entre sí.",
                        "Omitir los ejemplos y casos prácticos del material."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Excelente síntesis! El aprendizaje inductivo culmina cuando conectas las observaciones particulares en una comprensión global."
                )
            ),
            feynmanChallenge = ScanFeynmanChallenge(
                promptQuestion = "Explica con tu propia voz de qué trata tu material «$detectedTitle» y cuáles son sus 3 ideas principales como si se lo enseñaras a un compañero.",
                guidingHint = "Comienza mencionando la idea principal del archivo, da un ejemplo concreto y cierra con la conclusión práctica.",
                keyConcepts = keywords,
                modelSimpleAnswer = "Este material sobre $detectedTitle parte de que $p1. Además, demuestra que $p2, lo cual nos permite concluir en la práctica que $p3."
            ),
            isFromCloudAi = false
        )
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (ratio > 1f) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun bitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return out.toByteArray()
    }
}
