package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.Part
import com.example.util.AiQuotaManager
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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

private const val TAG = "YoutubeLearnVM"

data class YoutubeExerciseItem(
    val id: String,
    val inductiveHint: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val reasoningExplanation: String
)

data class YoutubeFeynmanChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelSimpleAnswer: String
)

data class YoutubeInteractiveLesson(
    val videoUrl: String,
    val videoId: String,
    val title: String,
    val authorChannel: String,
    val depthLevel: String,
    val everydayAnalogy: String,
    val keyPrinciples: List<String>,
    val exercises: List<YoutubeExerciseItem>,
    val feynmanChallenge: YoutubeFeynmanChallenge,
    val isFromCloudAi: Boolean = true
)

class YoutubeLearnViewModel : ViewModel() {

    val depthLevels = listOf(
        "Básico (Intuitivo)",
        "Intermedio (Aplicado)",
        "Experto (Profundo)"
    )

    val quickVideoChatPrompts = listOf(
        "🎯 ¿Cuál es la conclusión principal?",
        "🛠️ Dame un ejemplo práctico de esto",
        "💡 Explícame el punto más difícil",
        "🧩 Hazme una pregunta socrática sobre el video"
    )

    private val _youtubeUrlInput = MutableStateFlow("")
    val youtubeUrlInput: StateFlow<String> = _youtubeUrlInput.asStateFlow()

    private val _selectedDepth = MutableStateFlow("Intermedio (Aplicado)")
    val selectedDepth: StateFlow<String> = _selectedDepth.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadingStageMessage = MutableStateFlow("Analizando audio y contenido visual del video...")
    val loadingStageMessage: StateFlow<String> = _loadingStageMessage.asStateFlow()

    private val _isGeneratingMoreExercises = MutableStateFlow(false)
    val isGeneratingMoreExercises: StateFlow<Boolean> = _isGeneratingMoreExercises.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _currentLesson = MutableStateFlow<YoutubeInteractiveLesson?>(null)
    val currentLesson: StateFlow<YoutubeInteractiveLesson?> = _currentLesson.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<TopicChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<TopicChatMessage>> = _chatMessages.asStateFlow()

    private val _feynmanResult = MutableStateFlow<FeynmanEvaluationResult?>(null)
    val feynmanResult: StateFlow<FeynmanEvaluationResult?> = _feynmanResult.asStateFlow()

    private var exerciseBatchCounter = 0

    // Schema JSON estructurado con Schema.obj según las guías de Firebase AI Logic
    private val youtubeLessonSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Título claro del tema principal del video de YouTube"),
                "everydayAnalogy" to Schema.string("Lección general inductiva (2 a 3 párrafos) que resume el mensaje central del video partiendo de una analogía cotidiana"),
                "keyPrinciples" to Schema.array(
                    items = Schema.string("Principio o idea clave extraída directamente del video"),
                    description = "Lista de 3 principios o ideas clave extraídas directamente del video"
                ),
                "exercises" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "inductiveHint" to Schema.string("Cápsula inductiva previa ('Observa y Deduce') con 1 o 2 hechos o ejemplos mencionados en el video para que el usuario deduzca la respuesta antes de ver las opciones"),
                            "question" to Schema.string("Pregunta de comprensión aplicada sobre el video"),
                            "options" to Schema.array(
                                items = Schema.string("Opción de respuesta"),
                                description = "Exactamente 4 opciones de respuesta"
                            ),
                            "correctIndex" to Schema.integer("Índice de la respuesta correcta entre 0 y 3"),
                            "reasoningExplanation" to Schema.string("Explicación detallada conectada con el contenido del video")
                        )
                    ),
                    description = "Lista de 4 ejercicios interactivos con cápsula inductiva previa sobre el video"
                ),
                "feynmanChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Pregunta reto para que el usuario explique con su voz lo que aprendió del video"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su explicación oral"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Concepto o punto clave mencionado en el video"),
                            description = "4 conceptos clave del video"
                        ),
                        "modelSimpleAnswer" to Schema.string("Explicación sencilla modelo en 2-3 oraciones de la enseñanza del video")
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
                responseSchema = youtubeLessonSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.6f
                responseMimeType = "application/json"
                responseSchema = youtubeLessonSchema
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

    fun updateYoutubeUrl(url: String) {
        _youtubeUrlInput.value = url
        if (_errorMessage.value != null) {
            _errorMessage.value = null
        }
    }

    fun selectDepth(depth: String) {
        _selectedDepth.value = depth
    }

    fun clearError() {
        _errorMessage.value = null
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

    /**
     * Valida URLs de YouTube (youtube.com/watch?v=, youtu.be/, youtube.com/shorts/, youtube.com/live/, youtube.com/embed/)
     * y extrae el ID de 11 caracteres del video.
     */
    fun extractYoutubeVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null

        val patterns = listOf(
            Regex("(?:youtube\\.com/(?:watch\\?.*v=|embed/|v/|shorts/|live/)|youtu\\.be/)([A-Za-z0-9_-]{11})"),
            Regex("^([A-Za-z0-9_-]{11})$")
        )
        for (regex in patterns) {
            val match = regex.find(trimmed)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return null
    }

    fun isValidYoutubeUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase(Locale.US)
        val hasYoutubeDomain = lower.contains("youtube.com") || lower.contains("youtu.be")
        return hasYoutubeDomain && extractYoutubeVideoId(rawUrl) != null
    }

    fun transformYoutubeVideoIntoLesson() {
        val rawUrl = _youtubeUrlInput.value.trim()
        if (!isValidYoutubeUrl(rawUrl)) {
            _errorMessage.value = "Introduce un enlace válido de YouTube (ej: https://www.youtube.com/watch?v=... o https://youtu.be/...)."
            return
        }

        val videoId = extractYoutubeVideoId(rawUrl) ?: run {
            _errorMessage.value = "No se pudo identificar el ID del video de YouTube. Verifica que el enlace esté completo."
            return
        }

        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
        val depth = _selectedDepth.value
        exerciseBatchCounter = 0

        _isLoading.value = true
        _errorMessage.value = null
        _selectedAnswers.value = emptyMap()
        _feynmanResult.value = null
        _loadingStageMessage.value = "Verificando disponibilidad pública del video en YouTube..."

        viewModelScope.launch {
            try {
                // 1. Verificar metadatos públicos oEmbed para comprobar si el video existe y es público
                val oEmbedMeta = fetchYoutubeOEmbedMetadata(canonicalUrl)
                if (oEmbedMeta != null && oEmbedMeta.isPrivateOrUnavailable) {
                    _errorMessage.value = "Este video es privado, tiene restricciones de edad/región o no está disponible públicamente en YouTube."
                    return@launch
                }

                val detectedTitle = oEmbedMeta?.title.orEmpty()
                val detectedAuthor = oEmbedMeta?.authorName.orEmpty()

                _loadingStageMessage.value = "Analizando audio y contenido visual del video con Gemini IA..."

                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildFallbackLessonForVideo(canonicalUrl, videoId, detectedTitle, detectedAuthor, depth, exerciseBatchCounter)
                    _currentLesson.value = offline
                    resetVideoChat(offline)
                    return@launch
                }

                val prompt = buildYoutubeInductivePrompt(
                    canonicalUrl = canonicalUrl,
                    knownTitle = detectedTitle,
                    knownAuthor = detectedAuthor,
                    depth = depth,
                    batchNumber = 1
                )

                val cloudLesson = requestYoutubeLessonFromGemini(
                    canonicalUrl = canonicalUrl,
                    videoId = videoId,
                    knownTitle = detectedTitle,
                    knownAuthor = detectedAuthor,
                    depth = depth,
                    prompt = prompt
                )

                if (cloudLesson != null) {
                    _currentLesson.value = cloudLesson
                    resetVideoChat(cloudLesson)
                } else {
                    if (detectedTitle.isNotBlank()) {
                        val fallback = buildFallbackLessonForVideo(canonicalUrl, videoId, detectedTitle, detectedAuthor, depth, exerciseBatchCounter)
                        _currentLesson.value = fallback
                        resetVideoChat(fallback)
                    } else {
                        _errorMessage.value = "No se pudo acceder al contenido del video. Asegúrate de que el video sea público, sin restricción de edad ni región, e inténtalo de nuevo."
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout analizando video de YouTube", e)
                    _errorMessage.value = "El análisis del video tardó demasiado. Intenta con un video público más corto (recomendado hasta 30-45 min)."
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error procesando video de YouTube", e)
                val msg = e.localizedMessage.orEmpty()
                _errorMessage.value = if (msg.contains("403") || msg.contains("private", ignoreCase = true) || msg.contains("permission", ignoreCase = true)) {
                    "El video parece ser privado o tener restricciones de reproducción. Prueba con otro video público de YouTube."
                } else {
                    "No fue posible analizar este enlace de YouTube en este momento. Verifica tu conexión y que el video sea público."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreExercisesFromVideo() {
        val current = _currentLesson.value ?: return
        if (_isGeneratingMoreExercises.value || _isLoading.value) return

        _isGeneratingMoreExercises.value = true
        exerciseBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val more = buildFallbackLessonForVideo(
                        current.videoUrl,
                        current.videoId,
                        current.title,
                        current.authorChannel,
                        current.depthLevel,
                        exerciseBatchCounter
                    )
                    _currentLesson.value = current.copy(exercises = more.exercises)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.exercises.joinToString(" | ") { it.question }
                val prompt = buildYoutubeInductivePrompt(
                    canonicalUrl = current.videoUrl,
                    knownTitle = current.title,
                    knownAuthor = current.authorChannel,
                    depth = current.depthLevel,
                    batchNumber = exerciseBatchCounter + 1,
                    avoidQuestions = previousQuestions
                )

                val newLesson = requestYoutubeLessonFromGemini(
                    canonicalUrl = current.videoUrl,
                    videoId = current.videoId,
                    knownTitle = current.title,
                    knownAuthor = current.authorChannel,
                    depth = current.depthLevel,
                    prompt = prompt
                )

                if (newLesson != null && newLesson.exercises.isNotEmpty()) {
                    _currentLesson.value = current.copy(exercises = newLesson.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    val more = buildFallbackLessonForVideo(
                        current.videoUrl,
                        current.videoId,
                        current.title,
                        current.authorChannel,
                        current.depthLevel,
                        exerciseBatchCounter
                    )
                    _currentLesson.value = current.copy(exercises = more.exercises)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generando más ejercicios del video", e)
            } finally {
                _isGeneratingMoreExercises.value = false
            }
        }
    }

    fun sendVideoChatMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[🎯🛠️💡🧩]+\\s*"), "")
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
            text = "Consultando el contenido del video..."
        )

        _chatMessages.value = _chatMessages.value + userMsg + placeholder
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres el Tutor Inductivo del video de YouTube "${current.title}"${if (current.authorChannel.isNotBlank()) " (Canal: ${current.authorChannel})" else ""}.
                    URL del video: ${current.videoUrl}
                    Nivel de profundidad: ${current.depthLevel}.
                    Resumen inductivo del video: "${current.everydayAnalogy}"
                    Principios clave del video:
                    ${current.keyPrinciples.joinToString("\n") { "- $it" }}

                    REGLA OBLIGATORIA:
                    - Responde basándote exclusivamente en lo que enseña el video "${current.title}".
                    - Usa el método inductivo (ejemplos concretos del video que llevan a deducir la conclusión).
                    - Responde en español claro, motivador y estructurado (máximo 160 palabras).
                """.trimIndent()

                val historyContents = _chatMessages.value
                    .dropLast(1)
                    .takeLast(6)
                    .map { msg ->
                        Content(
                            role = if (msg.isUser) "user" else "model",
                            parts = listOf(Part(text = msg.text))
                        )
                    }

                val finalReply = GeminiClient.chatStream(
                    contents = historyContents,
                    systemPrompt = systemPrompt,
                    onChunk = { partial ->
                        _chatMessages.value = _chatMessages.value.map { m ->
                            if (m.id == aiMsgId) m.copy(text = partial) else m
                        }
                    }
                )

                if (finalReply.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalReply)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = finalReply) else m
                    }
                } else {
                    val fallback = buildOfflineVideoChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = fallback) else m
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineVideoChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { m ->
                        if (m.id == aiMsgId) m.copy(text = fallback) else m
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en chat del video", e)
                val fallback = buildOfflineVideoChatReply(current, cleanQuestion)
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
        val wordCountBonus = (spokenTranscript.split(Regex("\\s+")).size * 3).coerceAtMost(35)
        val score = if (conceptChecks.isNotEmpty()) {
            (((matchedCount.toFloat() / conceptChecks.size) * 65).toInt() + wordCountBonus).coerceIn(25, 100)
        } else {
            75
        }

        val initialFeedback = when {
            score >= 85 -> "¡Excelente síntesis con el Método Feynman! Explicaste la enseñanza central del video «${current.title}» con total claridad."
            score >= 60 -> "¡Muy buena explicación! Captaste el mensaje principal del video. Intenta conectar también los puntos clave resaltados para que tu síntesis sea completa."
            else -> "¡Buen primer intento! Escucha la síntesis modelo o repasa los 3 principios clave del video y vuelve a contarlo con tus propias palabras."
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
                    Eres un evaluador del Método Feynman sobre el video de YouTube "${current.title}".
                    Principios clave del video: ${current.keyPrinciples.joinToString(" | ")}
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Explicación hablada del estudiante: "$spokenTranscript"

                    Evalúa en español (máximo 65 palabras) con tono alentador:
                    1. Qué aciertos conceptuales tuvo al resumir el video.
                    2. Qué punto del video debería reforzar para una explicación aún más clara.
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
                Log.e(TAG, "Error evaluando Feynman del video", e)
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private data class YoutubeOEmbedInfo(
        val title: String,
        val authorName: String,
        val isPrivateOrUnavailable: Boolean
    )

    private suspend fun fetchYoutubeOEmbedMetadata(canonicalUrl: String): YoutubeOEmbedInfo? {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val encoded = URLEncoder.encode(canonicalUrl, "UTF-8")
                val oembedUrl = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
                connection = (oembedUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                val code = connection.responseCode
                if (code == 401 || code == 403 || code == 404) {
                    return@withContext YoutubeOEmbedInfo("", "", isPrivateOrUnavailable = true)
                }
                if (code in 200..299) {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    YoutubeOEmbedInfo(
                        title = json.optString("title").trim(),
                        authorName = json.optString("author_name").trim(),
                        isPrivateOrUnavailable = false
                    )
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo consultar oEmbed de YouTube (continuando con análisis directo)", e)
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun buildYoutubeInductivePrompt(
        canonicalUrl: String,
        knownTitle: String,
        knownAuthor: String,
        depth: String,
        batchNumber: Int,
        avoidQuestions: String = ""
    ): String {
        val metaLine = if (knownTitle.isNotBlank()) {
            "\nMetadatos verificados del video: Título: \"$knownTitle\"${if (knownAuthor.isNotBlank()) " · Canal/Autor: \"$knownAuthor\"" else ""}."
        } else ""

        val avoidClause = if (avoidQuestions.isNotBlank()) {
            "\n- NO repitas ninguna de estas preguntas anteriores: $avoidQuestions"
        } else ""

        return """
            Actúa como un pedagogo experto en Aprendizaje Inductivo.
            Analiza el video completo de YouTube adjunto ($canonicalUrl) considerando tanto su explicación hablada como su contenido visual para el Nivel de profundidad: "$depth" (Serie #$batchNumber).$metaLine

            INSTRUCCIONES PEDAGÓGICAS OBLIGATORIAS:
            1. Basa el 100% del contenido en lo que se explica y se muestra en el video de YouTube (NO inventes información externa ni mezcles temas ajenos).
            2. Genera:
               - "title": Título claro del tema principal del video.
               - "everydayAnalogy": Lección general inductiva (2 a 3 párrafos claros) que resume el mensaje central del video partiendo de una analogía cotidiana para llevar al usuario de lo concreto al principio general.
               - "keyPrinciples": Lista de 3 principios o ideas clave extraídas directamente del video.
               - "exercises": Lista de 4 ejercicios interactivos sobre el video. Cada ejercicio DEBE incluir:
                 * "inductiveHint": Cápsula inductiva previa ("Observa y Deduce") con 1 o 2 hechos o ejemplos mencionados en el video para que el usuario deduzca la respuesta correcta antes de ver las opciones.
                 * "question": Pregunta de comprensión aplicada sobre el video.
                 * "options": Exactamente 4 opciones de respuesta.
                 * "correctIndex": Índice de la respuesta correcta (0 a 3).
                 * "reasoningExplanation": Explicación detallada conectada directamente con el contenido del video.
               - "feynmanChallenge": Reto de voz con "promptQuestion", "guidingHint", "keyConcepts" (4 conceptos clave del video) y "modelSimpleAnswer".$avoidClause

            Devuelve únicamente un objeto JSON válido con esos campos exactos.
        """.trimIndent()
    }

    private suspend fun requestYoutubeLessonFromGemini(
        canonicalUrl: String,
        videoId: String,
        knownTitle: String,
        knownAuthor: String,
        depth: String,
        prompt: String
    ): YoutubeInteractiveLesson? {
        // 1. Envío multimodal directo con fileData(uri = canonicalUrl, mimeType = "video/mp4")
        val multimodalVideoContent = content {
            fileData(uri = canonicalUrl, mimeType = "video/mp4")
            text(prompt)
        }

        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(60_000L) {
                    model.generateContent(multimodalVideoContent)
                }
                val rawText = response.text?.trim().orEmpty()
                if (rawText.isNotBlank()) {
                    val parsed = parseYoutubeLessonJsonOrNull(
                        rawInput = rawText,
                        canonicalUrl = canonicalUrl,
                        videoId = videoId,
                        knownTitle = knownTitle,
                        knownAuthor = knownAuthor,
                        depth = depth
                    )
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawText)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en análisis multimodal fileData de YouTube", e)
            } catch (e: Exception) {
                Log.w(TAG, "Fallo en modelo multimodal fileData de YouTube, probando siguiente modelo", e)
            }
        }

        // 2. Respaldo estructurado cuando fileData tiene restricción regional pero conocemos el video y sus metadatos
        if (knownTitle.isNotBlank()) {
            for (model in models) {
                try {
                    val response = withTimeout(45_000L) {
                        model.generateContent(prompt)
                    }
                    val rawText = response.text?.trim().orEmpty()
                    if (rawText.isNotBlank()) {
                        val parsed = parseYoutubeLessonJsonOrNull(
                            rawInput = rawText,
                            canonicalUrl = canonicalUrl,
                            videoId = videoId,
                            knownTitle = knownTitle,
                            knownAuthor = knownAuthor,
                            depth = depth
                        )
                        if (parsed != null && parsed.exercises.isNotEmpty()) {
                            AiQuotaManager.recordTextUsage(prompt, rawText)
                            return parsed
                        }
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Fallo en respaldo estructurado con metadatos de YouTube", e)
                }
            }
        }

        return null
    }

    private fun parseYoutubeLessonJsonOrNull(
        rawInput: String,
        canonicalUrl: String,
        videoId: String,
        knownTitle: String,
        knownAuthor: String,
        depth: String
    ): YoutubeInteractiveLesson? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val fallbackTitle = knownTitle.ifBlank { "Video de YouTube ($videoId)" }
            val title = json.optString("title", fallbackTitle).ifBlank { fallbackTitle }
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
            val exercises = mutableListOf<YoutubeExerciseItem>()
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
                            YoutubeExerciseItem(
                                id = "yt_ex_${System.currentTimeMillis()}_$i",
                                inductiveHint = hint.ifBlank {
                                    "Observa los ejemplos presentados en el video «$title» y relaciónalos con la conclusión que demuestra el autor."
                                },
                                question = question,
                                options = opts,
                                correctIndex = safeCorrect,
                                reasoningExplanation = item.optString(
                                    "reasoningExplanation",
                                    "¡Deducción correcta basada en la explicación del video!"
                                )
                            )
                        )
                    }
                }
            }

            if (exercises.isEmpty()) return null

            val fallback = buildFallbackLessonForVideo(
                canonicalUrl,
                videoId,
                title,
                knownAuthor,
                depth,
                exerciseBatchCounter
            )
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
                YoutubeFeynmanChallenge(
                    promptQuestion = feynmanObj.optString("promptQuestion").ifBlank { fallback.feynmanChallenge.promptQuestion },
                    guidingHint = feynmanObj.optString("guidingHint").ifBlank { fallback.feynmanChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { fallback.feynmanChallenge.keyConcepts },
                    modelSimpleAnswer = feynmanObj.optString("modelSimpleAnswer").ifBlank { fallback.feynmanChallenge.modelSimpleAnswer }
                )
            } else {
                fallback.feynmanChallenge
            }

            YoutubeInteractiveLesson(
                videoUrl = canonicalUrl,
                videoId = videoId,
                title = title,
                authorChannel = knownAuthor,
                depthLevel = depth,
                everydayAnalogy = analogy.ifBlank { fallback.everydayAnalogy },
                keyPrinciples = principles.ifEmpty { fallback.keyPrinciples },
                exercises = exercises,
                feynmanChallenge = feynman,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de lección de YouTube", e)
            null
        }
    }

    private fun resetVideoChat(lesson: YoutubeInteractiveLesson) {
        val channelInfo = if (lesson.authorChannel.isNotBlank()) " del canal «${lesson.authorChannel}»" else ""
        _chatMessages.value = listOf(
            TopicChatMessage(
                id = "yt_welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "¡He transformado el video «${lesson.title}»$channelInfo en una clase interactiva (${lesson.depthLevel})! Puedes revisar la lección inductiva, resolver los ${lesson.exercises.size} ejercicios con pistas previas o preguntarme aquí cualquier duda sobre el video."
            )
        )
    }

    private fun buildOfflineVideoChatReply(lesson: YoutubeInteractiveLesson, question: String): String {
        val principles = lesson.keyPrinciples.joinToString("\n") { "• $it" }
        return "Analizando tu pregunta «$question» sobre el video **${lesson.title}**:\n\n" +
            "${lesson.everydayAnalogy}\n\n" +
            "Ideas clave expuestas en el video:\n$principles"
    }

    private fun buildFallbackLessonForVideo(
        canonicalUrl: String,
        videoId: String,
        knownTitle: String,
        knownAuthor: String,
        depth: String,
        batchSeed: Int
    ): YoutubeInteractiveLesson {
        val ts = System.currentTimeMillis() + batchSeed
        val cleanTitle = knownTitle.ifBlank { "Lección del Video ($videoId)" }
        val authorText = if (knownAuthor.isNotBlank()) " por $knownAuthor" else ""

        val keywords = cleanTitle
            .split(Regex("[^A-Za-záéíóúÁÉÍÓÚñÑ0-9]+"))
            .filter { it.length >= 4 }
            .distinct()
            .take(4)
            .ifEmpty { listOf("Idea Central", "Ejemplo Visual", "Causa y Efecto", "Conclusión") }

        return YoutubeInteractiveLesson(
            videoUrl = canonicalUrl,
            videoId = videoId,
            title = cleanTitle,
            authorChannel = knownAuthor,
            depthLevel = depth,
            everydayAnalogy = "En el video «$cleanTitle»$authorText, la explicación funciona como armar un rompecabezas a partir de piezas cotidianas: primero nos muestra una situación real y observable para despertar nuestra intuición, luego conecta los hechos paso a paso y finalmente revela el principio general que explica cómo funciona el tema en la práctica.",
            keyPrinciples = listOf(
                "Punto de partida del video: Comprender el problema o fenómeno real sobre «$cleanTitle» desde la observación directa.",
                "Mecanismo central: Identificar qué causas y pasos concretos explicados en el video producen el resultado.",
                "Aplicación práctica: Llevar la conclusión principal de «$cleanTitle» a decisiones y casos reales."
            ),
            exercises = listOf(
                YoutubeExerciseItem(
                    id = "yt_fb_${ts}_1",
                    inductiveHint = "Observa y Deduce: Al inicio del video «$cleanTitle» se plantea una situación concreta antes de dar la definición teórica, con el fin de que el espectador vea el problema en acción.",
                    question = "1. ¿Cuál es el propósito inductivo de partir de ese caso concreto al comienzo de «$cleanTitle»?",
                    options = listOf(
                        "Permitir que el espectador observe el fenómeno en la realidad y deduzca por sí mismo la necesidad del principio principal.",
                        "Distraer la atención con un tema que no tiene relación con el video.",
                        "Evitar explicar el tema principal durante todo el video.",
                        "Pedir que se memoricen datos sin comprender su contexto."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Correcto! En el aprendizaje inductivo del video, el ejemplo inicial sirve de ancla tangible para deducir la regla general."
                ),
                YoutubeExerciseItem(
                    id = "yt_fb_${ts}_2",
                    inductiveHint = "Observa y Deduce: A lo largo del desarrollo de «$cleanTitle», cada argumento visual y verbal se apoya en una relación de causa y efecto verificable.",
                    question = "2. Siguiendo la explicación del video, ¿qué ocurre cuando aplicamos correctamente el mecanismo central expuesto?",
                    options = listOf(
                        "Se obtiene un resultado consistente y predecible porque actuamos sobre la causa principal explicada en «$cleanTitle».",
                        "El resultado depende exclusivamente del azar sin importar el método.",
                        "Se contradice la tesis central demostrada por el autor.",
                        "No se produce ningún cambio en la práctica."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Exacto! El video demuestra cómo comprender la causa raíz permite reproducir el resultado con éxito."
                ),
                YoutubeExerciseItem(
                    id = "yt_fb_${ts}_3",
                    inductiveHint = "Observa y Deduce: El video contrasta lo que hace la mayoría por inercia frente a lo que ocurre cuando se aplica un enfoque estructurado sobre «$cleanTitle».",
                    question = "3. A partir de ese contraste mostrado en el video, ¿qué error común debemos evitar?",
                    options = listOf(
                        "Quedarnos solo en la superficie del problema sin aplicar los principios clave explicados en «$cleanTitle».",
                        "Analizar los ejemplos prácticos que muestra el video.",
                        "Comprender el razonamiento paso a paso del autor.",
                        "Relacionar los conceptos del video con situaciones cotidianas."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Muy bien deducido! El contraste entre el error habitual y el método correcto es clave para fijar el aprendizaje."
                ),
                YoutubeExerciseItem(
                    id = "yt_fb_${ts}_4",
                    inductiveHint = "Observa y Deduce: En el cierre del video se integran las ideas principales en una conclusión accionable para el espectador.",
                    question = "4. ¿Cuál es la mejor forma de comprobar que has asimilado el mensaje central de «$cleanTitle»?",
                    options = listOf(
                        "Ser capaz de explicar la enseñanza del video con tus propias palabras y aplicarla a un caso real hoy mismo.",
                        "Recordar únicamente la duración del video sin sus ideas principales.",
                        "Ver el video de forma pasiva sin reflexionar sobre sus ejemplos.",
                        "Ignorar la conclusión práctica propuesta al final."
                    ),
                    correctIndex = 0,
                    reasoningExplanation = "¡Excelente! La verdadera comprensión del video se demuestra al sintetizar y aplicar sus principios."
                )
            ),
            feynmanChallenge = YoutubeFeynmanChallenge(
                promptQuestion = "Explica con tu propia voz cuál es la enseñanza principal del video «$cleanTitle» y cómo se aplica en la vida real.",
                guidingHint = "Menciona el tema central del video, el ejemplo o analogía más clara que viste y la conclusión práctica.",
                keyConcepts = keywords,
                modelSimpleAnswer = "El video sobre $cleanTitle nos enseña que al observar casos concretos podemos identificar los principios clave del tema y aplicarlos de forma práctica para obtener mejores resultados."
            ),
            isFromCloudAi = false
        )
    }
}
