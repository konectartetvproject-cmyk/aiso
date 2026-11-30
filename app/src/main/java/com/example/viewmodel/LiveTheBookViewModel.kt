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
import com.google.firebase.ai.type.generationConfig
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "LiveTheBookViewModel"

data class BookPracticalScenario(
    val id: String,
    val scenarioTitle: String,
    val inductiveHint: String,
    val situationQuestion: String,
    val options: List<String>,
    val correctIndex: Int,
    val authorReasoning: String
)

data class BookFeynmanChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelSimpleExplanation: String
)

data class BookPracticalGuide(
    val title: String,
    val focusLevel: String,
    val corePremise: String,
    val keyPillars: List<String>,
    val scenarios: List<BookPracticalScenario>,
    val feynmanChallenge: BookFeynmanChallenge,
    val isFromCloudAi: Boolean = true
)

data class BookChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class BookFeynmanEvaluation(
    val spokenText: String,
    val clarityScorePercent: Int,
    val matchedConcepts: List<Pair<String, Boolean>>,
    val missingConceptsNote: String,
    val aiFeedback: String
)

class LiveTheBookViewModel : ViewModel() {

    val focusLevels = listOf(
        "Práctico (Día a día)",
        "Profesional (Negocios/Liderazgo)",
        "Profundo (Filosófico)"
    )

    val suggestedBooks = listOf(
        "⚡ Hábitos Atómicos (James Clear)",
        "🤝 Cómo ganar amigos e influir sobre las personas (Dale Carnegie)",
        "⚔️ El Arte de la Guerra (Sun Tzu)",
        "🧠 El Hombre en Busca de Sentido (Viktor Frankl)",
        "🏛️ Retórica (Aristóteles)",
        "📈 Las 21 Leyes Irrefutables del Liderazgo (John C. Maxwell)"
    )

    val quickMentorQuestions = listOf(
        "🚀 ¿Cómo aplico este libro hoy mismo en 5 minutos?",
        "⚠️ ¿Cuál es el error más común al intentar aplicar este libro?",
        "💼 Dame un ejemplo práctico en el trabajo o liderazgo",
        "🧠 ¿Cuál es la frase o principio más transformador del autor?"
    )

    private val _selectedFocus = MutableStateFlow("Práctico (Día a día)")
    val selectedFocus: StateFlow<String> = _selectedFocus.asStateFlow()

    private val _bookQuery = MutableStateFlow("Hábitos Atómicos (James Clear)")
    val bookQuery: StateFlow<String> = _bookQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingMoreScenarios = MutableStateFlow(false)
    val isGeneratingMoreScenarios: StateFlow<Boolean> = _isGeneratingMoreScenarios.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private val _currentBookGuide = MutableStateFlow(
        buildAdaptiveOfflineBookGuide(
            bookInput = "Hábitos Atómicos (James Clear)",
            focusLevel = "Práctico (Día a día)",
            batchSeed = 0
        )
    )
    val currentBookGuide: StateFlow<BookPracticalGuide> = _currentBookGuide.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _bookChatMessages = MutableStateFlow<List<BookChatMessage>>(
        listOf(
            BookChatMessage(
                id = "book_welcome_0",
                isUser = false,
                text = "¡Bienvenido a «Vive el Libro»! Soy tu Mentor Literario IA. Elige cualquier libro arriba y transformaremos su filosofía en situaciones reales para que deduzcas cómo actuaría el autor en tu día a día."
            )
        )
    )
    val bookChatMessages: StateFlow<List<BookChatMessage>> = _bookChatMessages.asStateFlow()

    private val _feynmanEvaluation = MutableStateFlow<BookFeynmanEvaluation?>(null)
    val feynmanEvaluation: StateFlow<BookFeynmanEvaluation?> = _feynmanEvaluation.asStateFlow()

    private var scenarioBatchCounter = 0

    private val liveTheBookSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Título oficial y autor del libro analizado"),
                "corePremise" to Schema.string("Lección inductiva que explica la tesis central del libro partiendo de una analogía cotidiana clara y memorable"),
                "keyPillars" to Schema.array(
                    items = Schema.string("Principio o pilar fundamental del libro explicado de forma accionable"),
                    description = "Lista de exactamente 3 principios fundamentales del libro"
                ),
                "scenarios" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "scenarioTitle" to Schema.string("Título breve de la situación práctica o dilema cotidiano/laboral"),
                            "inductiveHint" to Schema.string("Cápsula previa ('💡 Pista del Autor: Observa y Deduce') con una observación psicológica o práctica del libro que guíe al usuario a deducir la respuesta sin regalarla literalmente"),
                            "situationQuestion" to Schema.string("Problema cotidiano, personal o laboral concreto en el que el usuario debe decidir cómo actuar"),
                            "options" to Schema.array(
                                items = Schema.string("Forma posible de reaccionar ante la situación"),
                                description = "Exactamente 4 formas de reaccionar"
                            ),
                            "correctIndex" to Schema.integer("Índice entre 0 y 3 de la opción que mejor aplica la filosofía del libro"),
                            "authorReasoning" to Schema.string("Explicación detallada conectada directamente con los conceptos, leyes o capítulos del libro")
                        )
                    ),
                    description = "Lista de 4 situaciones reales donde el usuario debe aplicar la filosofía del libro"
                ),
                "feynmanChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Reto de voz para que el usuario explique con sus palabras la enseñanza principal del libro y cómo la aplicaría hoy"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su explicación oral"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Concepto o término clave del libro"),
                            description = "4 conceptos clave del libro"
                        ),
                        "modelSimpleExplanation" to Schema.string("Explicación modelo clara, sencilla y práctica en 3 oraciones")
                    )
                )
            )
        )
    }

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.65f
                responseMimeType = "application/json"
                responseSchema = liveTheBookSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.65f
                responseMimeType = "application/json"
                responseSchema = liveTheBookSchema
            }
        )
    }

    private val mentorTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.65f
            }
        )
    }

    fun selectFocus(focus: String) {
        _selectedFocus.value = focus
    }

    fun updateBookQuery(query: String) {
        _bookQuery.value = query
    }

    fun selectScenarioAnswer(scenarioId: String, optionIndex: Int) {
        if (_selectedAnswers.value.containsKey(scenarioId)) return
        _selectedAnswers.value = _selectedAnswers.value + (scenarioId to optionIndex)
    }

    fun resetScenarios() {
        _selectedAnswers.value = emptyMap()
    }

    fun clearFeynmanEvaluation() {
        _feynmanEvaluation.value = null
    }

    fun generateBookTraining(customBook: String? = null) {
        val rawBook = (customBook ?: _bookQuery.value).trim()
            .replace(Regex("^[⚡🤝⚔️🧠🏛️📈🚀⚠️💼]+\\s*"), "")
            .trim()
        val targetBook = rawBook.ifBlank { "Hábitos Atómicos (James Clear)" }
        _bookQuery.value = targetBook
        val focus = _selectedFocus.value
        scenarioBatchCounter = 0

        _isLoading.value = true
        _selectedAnswers.value = emptyMap()
        _feynmanEvaluation.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildAdaptiveOfflineBookGuide(targetBook, focus, scenarioBatchCounter)
                    _currentBookGuide.value = offline
                    resetBookChat(offline)
                    return@launch
                }

                val prompt = buildLiveTheBookPrompt(
                    targetBook = targetBook,
                    focusLevel = focus,
                    batchNumber = 1
                )
                val cloudGuide = requestCloudBookGuide(prompt, targetBook, focus)
                if (cloudGuide != null) {
                    _currentBookGuide.value = cloudGuide
                    resetBookChat(cloudGuide)
                } else {
                    val offline = buildAdaptiveOfflineBookGuide(targetBook, focus, scenarioBatchCounter)
                    _currentBookGuide.value = offline
                    resetBookChat(offline)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando entrenamiento del libro", e)
                    val offline = buildAdaptiveOfflineBookGuide(targetBook, focus, scenarioBatchCounter)
                    _currentBookGuide.value = offline
                    resetBookChat(offline)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando entrenamiento del libro, usando guía adaptada", e)
                val offline = buildAdaptiveOfflineBookGuide(targetBook, focus, scenarioBatchCounter)
                _currentBookGuide.value = offline
                resetBookChat(offline)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreBookScenarios() {
        if (_isGeneratingMoreScenarios.value || _isLoading.value) return
        val current = _currentBookGuide.value
        _isGeneratingMoreScenarios.value = true
        scenarioBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineMore = buildAdaptiveOfflineBookGuide(
                        bookInput = current.title,
                        focusLevel = current.focusLevel,
                        batchSeed = scenarioBatchCounter
                    )
                    _currentBookGuide.value = current.copy(scenarios = offlineMore.scenarios)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.scenarios.joinToString(" | ") { it.situationQuestion }
                val prompt = buildLiveTheBookPrompt(
                    targetBook = current.title,
                    focusLevel = current.focusLevel,
                    batchNumber = scenarioBatchCounter + 1,
                    avoidScenarios = previousQuestions
                )

                val newGuide = requestCloudBookGuide(prompt, current.title, current.focusLevel)
                if (newGuide != null && newGuide.scenarios.isNotEmpty()) {
                    _currentBookGuide.value = current.copy(
                        scenarios = newGuide.scenarios
                    )
                    _selectedAnswers.value = emptyMap()
                } else {
                    val offlineMore = buildAdaptiveOfflineBookGuide(
                        bookInput = current.title,
                        focusLevel = current.focusLevel,
                        batchSeed = scenarioBatchCounter
                    )
                    _currentBookGuide.value = current.copy(scenarios = offlineMore.scenarios)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineMore = buildAdaptiveOfflineBookGuide(
                        bookInput = current.title,
                        focusLevel = current.focusLevel,
                        batchSeed = scenarioBatchCounter
                    )
                    _currentBookGuide.value = current.copy(scenarios = offlineMore.scenarios)
                    _selectedAnswers.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando más situaciones del libro", e)
                val offlineMore = buildAdaptiveOfflineBookGuide(
                    bookInput = current.title,
                    focusLevel = current.focusLevel,
                    batchSeed = scenarioBatchCounter
                )
                _currentBookGuide.value = current.copy(scenarios = offlineMore.scenarios)
                _selectedAnswers.value = emptyMap()
            } finally {
                _isGeneratingMoreScenarios.value = false
            }
        }
    }

    fun sendBookMentorMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[🚀⚠️💼🧠]+\\s*"), "")
            .trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val current = _currentBookGuide.value
        val userMsg = BookChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderMsg = BookChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Consultando las páginas y principios del autor..."
        )

        _bookChatMessages.value = _bookChatMessages.value + userMsg + placeholderMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres un Mentor Experto en el libro "${current.title}" (Enfoque seleccionado: ${current.focusLevel}).
                    Tesis central de la obra: ${current.corePremise}
                    Pilares fundamentales: ${current.keyPillars.joinToString(" | ")}

                    REGLAS DEL MENTOR DEL LIBRO:
                    1. Responde basándote fielmente en la filosofía, conceptos, ejemplos y vocabulario del autor de "${current.title}".
                    2. Guía al usuario de forma inductiva y práctica: muéstrale cómo aplicar la enseñanza en situaciones reales.
                    3. Responde en español claro, inspirador y estructurado (máximo 160 palabras).
                """.trimIndent()

                val historyContents = _bookChatMessages.value
                    .dropLast(1)
                    .takeLast(6)
                    .map { msg ->
                        Content(
                            role = if (msg.isUser) "user" else "model",
                            parts = listOf(Part(text = msg.text))
                        )
                    }

                val finalResponse = GeminiClient.chatStream(
                    contents = historyContents,
                    systemPrompt = systemPrompt,
                    onChunk = { partialText ->
                        _bookChatMessages.value = _bookChatMessages.value.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partialText) else msg
                        }
                    }
                )

                if (finalResponse.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalResponse)
                    _bookChatMessages.value = _bookChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = finalResponse) else msg
                    }
                } else {
                    val fallback = buildOfflineMentorReply(current, cleanQuestion)
                    _bookChatMessages.value = _bookChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineMentorReply(current, cleanQuestion)
                    _bookChatMessages.value = _bookChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en Chat del Libro, usando respuesta local del mentor", e)
                val fallback = buildOfflineMentorReply(current, cleanQuestion)
                _bookChatMessages.value = _bookChatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluateBookFeynmanSpeech(spokenTranscript: String) {
        val current = _currentBookGuide.value
        val challenge = current.feynmanChallenge
        val normalizedSpoken = spokenTranscript.lowercase(Locale("es", "ES"))

        val conceptChecks = challenge.keyConcepts.map { concept ->
            val words = concept.lowercase(Locale("es", "ES"))
                .split(Regex("\\s+"))
                .filter { it.length >= 4 }
            val matched = if (words.isEmpty()) {
                normalizedSpoken.contains(concept.lowercase(Locale("es", "ES")))
            } else {
                words.any { w -> normalizedSpoken.contains(w.take(4)) }
            }
            concept to matched
        }

        val matchedCount = conceptChecks.count { it.second }
        val missingConcepts = conceptChecks.filter { !it.second }.map { it.first }
        val wordCountBonus = (spokenTranscript.split(Regex("\\s+")).size * 3).coerceAtMost(35)
        val baseScore = if (conceptChecks.isNotEmpty()) {
            (((matchedCount.toFloat() / conceptChecks.size) * 65).toInt() + wordCountBonus).coerceIn(30, 100)
        } else {
            75
        }

        val missingNote = if (missingConcepts.isEmpty()) {
            "¡Integraste todos los conceptos clave de «${current.title}»!"
        } else {
            "Conceptos del autor para reforzar en tu explicación: ${missingConcepts.joinToString(", ")}."
        }

        val initialFeedback = when {
            baseScore >= 85 -> "¡Dominio sobresaliente con el Método Feynman! Interiorizaste la filosofía de «${current.title}» y la conectaste con una aplicación real."
            baseScore >= 60 -> "¡Muy buena síntesis! Captaste la idea central del autor; añade los conceptos pendientes para que tu explicación sea aún más contundente."
            else -> "¡Buen primer intento! Escucha o lee la explicación modelo y vuelve a intentarlo contando un ejemplo concreto de cómo aplicarás hoy el libro."
        }

        _feynmanEvaluation.value = BookFeynmanEvaluation(
            spokenText = spokenTranscript,
            clarityScorePercent = baseScore,
            matchedConcepts = conceptChecks,
            missingConceptsNote = missingNote,
            aiFeedback = initialFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingFeynman.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un mentor literario evaluando el Reto Feynman por voz del usuario sobre el libro "${current.title}" (Enfoque: ${current.focusLevel}).
                    Tesis del libro: "${current.corePremise}"
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Transcripción de lo que explicó el usuario con su voz: "$spokenTranscript"

                    Evalúa en español (máximo 70 palabras) con tono alentador y práctico:
                    1. Claridad de su explicación y qué ideas del autor transmitió con acierto.
                    2. Qué matiz del libro o acción concreta puede sumar para aplicarlo hoy mismo con mayor impacto.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    mentorTextModel.generateContent(prompt)
                }
                val aiText = response.text?.trim().orEmpty()
                if (aiText.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiText)
                    _feynmanEvaluation.value = _feynmanEvaluation.value?.copy(
                        aiFeedback = aiText
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando Reto Feynman del libro con Gemini", e)
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private fun resetBookChat(guide: BookPracticalGuide) {
        _bookChatMessages.value = listOf(
            BookChatMessage(
                id = "book_welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "📖 Estamos viviendo «${guide.title}» en enfoque **${guide.focusLevel}**. He preparado la esencia inductiva del autor y ${guide.scenarios.size} situaciones reales en la pestaña «🎯 Aplícalo». ¿Qué situación personal o profesional quieres resolver con la filosofía de este libro?"
            )
        )
    }

    private fun buildOfflineMentorReply(guide: BookPracticalGuide, question: String): String {
        val pillars = guide.keyPillars.joinToString("\n") { "• $it" }
        return "Aplicando la filosofía de **${guide.title}** a tu consulta («$question»):\n\n" +
            "**Premisa del autor:**\n${guide.corePremise}\n\n" +
            "**Los 3 pilares para actuar hoy:**\n$pillars\n\n" +
            "Pon a prueba este criterio en la pestaña «🎯 Aplícalo»: lee primero la «💡 Pista del Autor» antes de elegir tu reacción."
    }

    private fun buildLiveTheBookPrompt(
        targetBook: String,
        focusLevel: String,
        batchNumber: Int,
        avoidScenarios: String = ""
    ): String {
        val avoidClause = if (avoidScenarios.isNotBlank()) {
            "\n- Es una nueva tanda de práctica (Serie #$batchNumber). NO repitas ninguna de estas situaciones anteriores: $avoidScenarios"
        } else ""

        return """
            Eres un experto en literatura práctica, psicología del aprendizaje inductivo y filosofía aplicada.
            El usuario quiere VIVIR y APLICAR hoy el libro: "$targetBook"
            Enfoque elegido: "$focusLevel" (Serie #$batchNumber).

            INSTRUCCIONES PEDAGÓGICAS OBLIGATORIAS:
            1. FIDELIDAD AL AUTOR: Todo el contenido debe reflejar con precisión las tesis, conceptos, vocabulario y filosofía real de "$targetBook".
            2. ANALOGÍA INDUCTIVA ("corePremise"): Explica la tesis central del libro partiendo de una analogía cotidiana vivencial para que el lector intuya por qué funciona la filosofía del autor.
            3. PISTA INDUCTIVA ANTES DE CADA SITUACIÓN ("inductiveHint"):
               - En cada una de las 4 situaciones reales ("scenarios"), redacta primero una cápsula "💡 Pista del Autor: Observa y Deduce".
               - Esta pista debe presentar una observación psicológica, táctica o cotidiana tomada del libro que lleve al usuario a un pensamiento inductivo para deducir cuál es la reacción correcta SIN revelarla explícitamente.$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "title": "Título completo y Autor del libro",
              "corePremise": "Lección inductiva con una analogía cotidiana que explica la tesis central del libro",
              "keyPillars": [
                "Pilar fundamental 1 del libro",
                "Pilar fundamental 2 del libro",
                "Pilar fundamental 3 del libro"
              ],
              "scenarios": [
                {
                  "scenarioTitle": "Situación 1: Título breve del caso real",
                  "inductiveHint": "💡 Pista del Autor (Observa y Deduce): Observación psicológica o principio práctico del libro para deducir cómo actuar.",
                  "situationQuestion": "Problema cotidiano, laboral o de liderazgo concreto: ¿Cómo reaccionas según este libro?",
                  "options": [
                    "Reacción A",
                    "Reacción B",
                    "Reacción C",
                    "Reacción D"
                  ],
                  "correctIndex": 0,
                  "authorReasoning": "Explicación detallada conectada con las ideas y principios del autor."
                }
              ],
              "feynmanChallenge": {
                "promptQuestion": "Explica con tus palabras la enseñanza principal de este libro y cómo la aplicarías hoy en una situación real.",
                "guidingHint": "Resume la analogía central del autor y menciona una acción concreta que harás hoy.",
                "keyConcepts": ["Concepto 1", "Concepto 2", "Concepto 3", "Concepto 4"],
                "modelSimpleExplanation": "Explicación modelo de 3 oraciones clara, práctica y fiel al libro."
              }
            }
        """.trimIndent()
    }

    private suspend fun requestCloudBookGuide(
        prompt: String,
        targetBook: String,
        focusLevel: String
    ): BookPracticalGuide? {
        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(50_000L) {
                    model.generateContent(prompt)
                }
                val rawJson = response.text?.trim().orEmpty()
                if (rawJson.isNotBlank()) {
                    val parsed = parseBookGuideJsonOrNull(rawJson, targetBook, focusLevel)
                    if (parsed != null && parsed.scenarios.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawJson)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado de Vive el Libro", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado de Vive el Libro, probando respaldo", e)
            }
        }

        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido sobre el libro solicitado."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseBookGuideJsonOrNull(rawChatJson, targetBook, focusLevel)
                if (parsed != null && parsed.scenarios.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para Vive el Libro", e)
        }

        return null
    }

    private fun parseBookGuideJsonOrNull(
        rawInput: String,
        fallbackBook: String,
        focusLevel: String
    ): BookPracticalGuide? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val title = json.optString("title", fallbackBook).ifBlank { fallbackBook }
            val corePremise = json.optString("corePremise").trim()

            val pillarsJson = json.optJSONArray("keyPillars")
            val pillars = mutableListOf<String>()
            if (pillarsJson != null) {
                for (i in 0 until pillarsJson.length()) {
                    val p = pillarsJson.optString(i).trim()
                    if (p.isNotBlank()) pillars.add(p)
                }
            }

            val scenariosJson = json.optJSONArray("scenarios")
            val scenarios = mutableListOf<BookPracticalScenario>()
            if (scenariosJson != null) {
                for (i in 0 until scenariosJson.length()) {
                    val item = scenariosJson.optJSONObject(i) ?: continue
                    val optsJson = item.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optsJson != null) {
                        for (j in 0 until optsJson.length()) {
                            val opt = optsJson.optString(j).trim()
                            if (opt.isNotBlank()) opts.add(opt)
                        }
                    }
                    val question = item.optString("situationQuestion").trim()
                    val hint = item.optString("inductiveHint").trim()
                    if (opts.size >= 2 && question.isNotBlank()) {
                        val correctIdx = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        scenarios.add(
                            BookPracticalScenario(
                                id = "book_sc_${System.currentTimeMillis()}_$i",
                                scenarioTitle = item.optString("scenarioTitle", "Situación Real #${i + 1}").ifBlank { "Situación Real #${i + 1}" },
                                inductiveHint = hint.ifBlank {
                                    "💡 Pista del Autor (Observa y Deduce): Observa qué acción construye un sistema sostenible a largo plazo en lugar de depender solo de fuerza de voluntad momentánea."
                                },
                                situationQuestion = question,
                                options = opts,
                                correctIndex = correctIdx,
                                authorReasoning = item.optString(
                                    "authorReasoning",
                                    "Esta elección aplica directamente el principio central del autor."
                                )
                            )
                        )
                    }
                }
            }

            if (scenarios.isEmpty()) return null

            val adaptiveFallback = buildAdaptiveOfflineBookGuide(fallbackBook, focusLevel, scenarioBatchCounter)
            val feynmanObj = json.optJSONObject("feynmanChallenge")
            val feynmanChallenge = if (feynmanObj != null) {
                val conceptsArray = feynmanObj.optJSONArray("keyConcepts")
                val concepts = mutableListOf<String>()
                if (conceptsArray != null) {
                    for (k in 0 until conceptsArray.length()) {
                        val c = conceptsArray.optString(k).trim()
                        if (c.isNotBlank()) concepts.add(c)
                    }
                }
                BookFeynmanChallenge(
                    promptQuestion = feynmanObj.optString("promptQuestion").ifBlank { adaptiveFallback.feynmanChallenge.promptQuestion },
                    guidingHint = feynmanObj.optString("guidingHint").ifBlank { adaptiveFallback.feynmanChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { adaptiveFallback.feynmanChallenge.keyConcepts },
                    modelSimpleExplanation = feynmanObj.optString("modelSimpleExplanation").ifBlank { adaptiveFallback.feynmanChallenge.modelSimpleExplanation }
                )
            } else {
                adaptiveFallback.feynmanChallenge
            }

            BookPracticalGuide(
                title = title,
                focusLevel = focusLevel,
                corePremise = corePremise.ifBlank { adaptiveFallback.corePremise },
                keyPillars = pillars.ifEmpty { adaptiveFallback.keyPillars },
                scenarios = scenarios,
                feynmanChallenge = feynmanChallenge,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de Vive el Libro", e)
            null
        }
    }

    /**
     * Biblioteca adaptativa local de alta fidelidad para los 6 libros sugeridos y cualquier título ingresado.
     */
    private fun buildAdaptiveOfflineBookGuide(
        bookInput: String,
        focusLevel: String,
        batchSeed: Int
    ): BookPracticalGuide {
        val cleanBook = bookInput.trim().ifBlank { "Hábitos Atómicos (James Clear)" }
        val lower = cleanBook.lowercase(Locale("es", "ES"))
        val ts = System.currentTimeMillis() + batchSeed

        return when {
            lower.contains("hábitos atómicos") || lower.contains("habitos atomicos") || lower.contains("james clear") -> {
                BookPracticalGuide(
                    title = "⚡ Hábitos Atómicos — James Clear",
                    focusLevel = focusLevel,
                    corePremise = "Imagina un cubo de hielo sobre una mesa en una habitación fría a -5 °C. Subes la temperatura a -4 °C, luego a -3 °C, -2 °C y -1 °C: aparentemente no pasa nada. Pero al llegar a 0 °C, un solo grado adicional derrite el hielo por completo.\n\n" +
                        "James Clear demuestra que los grandes resultados no nacen de cambios radicales de un día, sino del 'interés compuesto de la automejora': mejorar un 1% cada día (37 veces mejor al final del año). No te elevas al nivel de tus metas; caes al nivel de tus sistemas.",
                    keyPillars = listOf(
                        "Sistemas sobre Metas: Las metas definen la dirección, pero los sistemas diarios (diseño de ambiente y señales) son los que garantizan el progreso real.",
                        "Cambio Basado en la Identidad: En lugar de decir 'quiero correr una maratón', actúa desde 'soy una persona que no falla a su entrenamiento diario'; cada pequeña acción es un voto a favor de tu nueva identidad.",
                        "Las 4 Leyes del Cambio de Conducta: Para crear un buen hábito hazlo Obvio, Atractivo, Sencillo (Regla de los 2 Minutos) y Satisfactorio; para eliminar uno malo, invierte las 4 leyes."
                    ),
                    scenarios = listOf(
                        BookPracticalScenario(
                            id = "ah_${ts}_1",
                            scenarioTitle = "Situación 1: El Abandono en la Segunda Semana",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Cuando una acción nueva requiere demasiada energía de arranque, el cerebro la pospone cuando estás cansado. James Clear observa que antes de optimizar un hábito, primero debes estandarizar el acto de 'presentarte' reduciendo el inicio a menos de 120 segundos.",
                            situationQuestion = "Quieres adquirir el hábito de leer 40 páginas diarias de libros técnicos o entrenar 1 hora, pero tras tres días intensos llegas agotado del trabajo y estás a punto de no hacer nada. ¿Qué haces según Hábitos Atómicos?",
                            options = listOf(
                                "Aplicar la 'Regla de los 2 Minutos' y la norma de 'nunca fallar dos veces': leer solo 1 página o ponerte las zapatillas y hacer 2 minutos hoy para mantener viva la identidad del hábito.",
                                "Castigarte prometiendo que el domingo leerás 300 páginas seguidas para compensar.",
                                "Abandonar el hábito porque ya perdiste la racha perfecta.",
                                "Esperar a tener una semana libre de vacaciones para empezar de cero con motivación."
                            ),
                            correctIndex = 0,
                            authorReasoning = "¡Exacto! Para James Clear, un hábito debe establecerse antes de poder mejorarse. La Regla de los 2 Minutos vence la fricción inicial y preserva tu identidad ('soy lector / soy deportista') incluso en tus días más difíciles."
                        ),
                        BookPracticalScenario(
                            id = "ah_${ts}_2",
                            scenarioTitle = "Situación 2: La Trampa de la Fuerza de Voluntad",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Las personas con mayor autocontrol no son las que resisten tentaciones heroicamente todo el día, sino las que estructuran su entorno físico para no tener que usar fuerza de voluntad.",
                            situationQuestion = "Cada noche quieres practicar tu discurso o estudiar, pero terminas pasando 90 minutos deslizando redes sociales en el teléfono junto a tu cama. ¿Cuál es la intervención más efectiva?",
                            options = listOf(
                                "Rediseñar tu ambiente (1.ª Ley invertida: Hacerlo Invisible / Difícil): dejar el teléfono cargando en otra habitación a las 9:00 p. m. y dejar el libro o guion abierto sobre la almohada.",
                                "Confiar únicamente en que mañana tendrás más fuerza de voluntad con el teléfono en la mano.",
                                "Sentir culpa cada noche sin cambiar la disposición física de tu habitación.",
                                "Comprar una aplicación más en el mismo teléfono esperando no abrir las redes."
                            ),
                            correctIndex = 0,
                            authorReasoning = "James Clear enseña que 'el ambiente es la mano invisible que moldea el comportamiento humano'. Al hacer invisible la señal del mal hábito y obvia la señal del buen hábito, el flujo natural juega a tu favor."
                        ),
                        BookPracticalScenario(
                            id = "ah_${ts}_3",
                            scenarioTitle = "Situación 3: La Meseta del Potencial Latente",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Recuerda la analogía del cubo de hielo o del bambú que extiende raíces bajo tierra antes de brotar. El trabajo no se desperdicia; se está almacenando hasta cruzar el umbral crítico.",
                            situationQuestion = "Llevas 21 días practicando oratoria y mejorando tu alimentación, pero aún no ves un cambio espectacular externo y sientes que estás en el 'Valle de la Desilusión'. ¿Cómo interpretas este momento?",
                            options = listOf(
                                "Comprender que estás en la 'Meseta del Potencial Latente': el progreso compuesto es exponencial y silencioso al principio; debes enfocarte en amar el sistema diario mientras el hielo llega a 0 °C.",
                                "Cambiar de método cada cuatro días buscando un truco mágico instantáneo.",
                                "Concluir que no tienes talento natural y dejar de practicar.",
                                "Obsesionarte solo con el resultado final ignorando el proceso diario."
                            ),
                            correctIndex = 0,
                            authorReasoning = "El Valle de la Desilusión ocurre porque esperamos que el progreso sea lineal, cuando en realidad los hábitos funcionan por acumulación compuesta. Persistir en el sistema permite cruzar el umbral donde los resultados se vuelven visibles."
                        ),
                        BookPracticalScenario(
                            id = "ah_${ts}_4",
                            scenarioTitle = "Situación 4: Anclar un Hábito Nuevo en unaAgenda Ocupada",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Tu cerebro ya tiene autopistas neuronales sólidas para cosas que haces sin pensar todos los días (preparar café, cepillarte los dientes, sentarte en tu escritorio). Conectar un hábito nuevo a uno ya existente crea una señal infalible.",
                            situationQuestion = "Quieres practicar 3 minutos de respiración diafragmática y dicción todos los días, pero siempre se te olvida a mitad de la jornada. ¿Qué técnica del libro aplicas?",
                            options = listOf(
                                "Usar la 'Acumulación de Hábitos' (Habit Stacking): 'Después de servirme mi taza de café cada mañana [hábito actual], haré 3 minutos de respiración y dicción [hábito nuevo]'.",
                                "Decir vagamente 'voy a practicar en algún momento cuando tenga tiempo libre'.",
                                "Esperar a sentir nervios antes de una conferencia anual para recordar respirar.",
                                "Depender solo de la memoria sin fijar hora, lugar ni hábito ancla."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La Acumulación de Hábitos aprovecha el impulso de una rutina automática que ya realizas a diario, eliminando la ambigüedad de cuándo y dónde actuar."
                        )
                    ),
                    feynmanChallenge = BookFeynmanChallenge(
                        promptQuestion = "Explica con tus palabras la enseñanza principal de «Hábitos Atómicos» y cómo aplicarás hoy mismo una mejora del 1% en tu vida.",
                        guidingHint = "Menciona por qué los sistemas importan más que las metas, cómo cada hábito construye tu identidad y la Regla de los 2 Minutos.",
                        keyConcepts = listOf("Sistemas", "Identidad", "Ambiente", "Compuesto"),
                        modelSimpleExplanation = "Hábitos Atómicos enseña que el éxito no viene de un cambio brusco, sino de mejorar un 1% cada día mediante sistemas bien diseñados. En lugar de depender de la fuerza de voluntad, diseñamos nuestro ambiente para que los buenos hábitos sean obvios y sencillos con la Regla de los 2 Minutos, votando cada día por la identidad de la persona en la que queremos convertirnos."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("ganar amigos") || lower.contains("dale carnegie") || lower.contains("influir") -> {
                BookPracticalGuide(
                    title = "🤝 Cómo ganar amigos e influir sobre las personas — Dale Carnegie",
                    focusLevel = focusLevel,
                    corePremise = "Imagina que vas a pescar: a ti te encantan las fresas con crema, pero a los peces les gustan las lombrices. Cuando lanzas el anzuelo al agua, ¿qué pones en él? Pones lo que le gusta al pez, no lo que te gusta a ti.\n\n" +
                        "Dale Carnegie revela que el anhelo más profundo de la naturaleza humana es 'el deseo de ser importante y apreciado'. Quien logra ver el mundo desde el punto de vista del otro y despierta en los demás un deseo entusiasta, tiene el mundo consigo.",
                    keyPillars = listOf(
                        "No critiques, no condenes ni te quejes: La crítica directa activa de inmediato el orgullo defensivo; la comprensión y el elogio sincero abren la mente.",
                        "Interésate sincera y genuinamente por los demás: Recuerda su nombre, escucha activamente y habla en términos de lo que a la otra persona le apasiona e importa.",
                        "Haz que la otra persona sienta que la idea es suya y permítele salvar su prestigio: Nunca digas 'estás equivocado'; guía con preguntas para que el otro descubra la conclusión por sí mismo."
                    ),
                    scenarios = listOf(
                        BookPracticalScenario(
                            id = "dc_${ts}_1",
                            scenarioTitle = "Situación 1: Corregir un Error Crítico en Público",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Cuando señalas el error de alguien frente a otros diciendo 'eso está mal', hieres su orgullo y esa persona dedicará toda su energía mental a defenderse en vez de mejorar.",
                            situationQuestion = "Un colaborador de tu equipo comete una imprecisión en un informe durante una reunión. Necesitas que corrija el dato y mantenga su compromiso al máximo. ¿Cómo actúas según Dale Carnegie?",
                            options = listOf(
                                "Empezar con un elogio sincero a su esfuerzo, llamar la atención sobre el punto indirectamente o mencionar un error propio similar en el pasado, y hacerle preguntas para que él mismo proponga el ajuste salvando su prestigio.",
                                "Exponer su error frente a todos para darle una lección de autoridad.",
                                "Decirle 'estás totalmente equivocado' y quitarle la palabra.",
                                "Ignorar el dato erróneo y quejarte de él a sus espaldas."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Carnegie destaca que 'salvar el prestigio de una persona' es crucial: al reconocer primero su valor y guiar la corrección con tacto, transformas la resistencia en gratitud y cooperación."
                        ),
                        BookPracticalScenario(
                            id = "dc_${ts}_2",
                            scenarioTitle = "Situación 2: Convencer a un Cliente o Socio Indeciso",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Recuerda la analogía del pescador. A nadie le interesa cuánto quieres tú vender o ganar; a cada persona le interesa resolver su propio problema.",
                            situationQuestion = "Estás presentando una propuesta y notas que tu interlocutor está frío mientras tú hablas de los logros de tu empresa. ¿Qué giro aplicas de inmediato?",
                            options = listOf(
                                "Dejar de hablar de ti, hacer preguntas genuinas sobre cuál es su mayor dolor o meta actual y mostrar cómo la propuesta resuelve exactamente lo que él desea lograr.",
                                "Hablar más fuerte y enumerar veinte premios más de tu currículum.",
                                "Presionarlo diciendo que si no firma hoy está cometiendo un grave error.",
                                "Discutir cada objeción tratando de ganarle el debate verbal."
                            ),
                            correctIndex = 0,
                            authorReasoning = "El único medio en la Tierra para influir sobre otra persona es hablar acerca de lo que ella quiere y demostrarle cómo conseguirlo, despertando en ella un deseo entusiasta."
                        ),
                        BookPracticalScenario(
                            id = "dc_${ts}_3",
                            scenarioTitle = "Situación 3: Desactivar una Discusión Acalorada",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): 'La única forma de salir ganando en una discusión es evitándola'. Si ganas una discusión humillando al otro, pierdes su buena voluntad para siempre.",
                            situationQuestion = "En una negociación alguien lanza una objeción hostil buscando provocar un choque de egos. ¿Cuál es la jugada maestra de Carnegie?",
                            options = listOf(
                                "Escuchar con calma hasta que termine, mostrar respeto por su sentimiento ('Entiendo perfectamente por qué lo ve así; si yo estuviera en su lugar sentiría lo mismo') y buscar primero los puntos en los que sí coinciden (el método del 'Sí, sí').",
                                "Interrumpirlo a la mitad para demostrarle con datos que no sabe nada.",
                                "Subir el tono de voz para imponer respeto por intimidación.",
                                "Retirarte dando un portazo."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Conseguir que la otra persona diga 'Sí, sí' desde el principio (acordando en el objetivo común) relaja su sistema defensivo y abre la puerta a una solución razonada."
                        ),
                        BookPracticalScenario(
                            id = "dc_${ts}_4",
                            scenarioTitle = "Situación 4: Inspirar un Cambio de Actitud en un Miembro del Equipo",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Si le pones a alguien una etiqueta negativa, se resignará a ella; pero si le atribuyes una buena reputación que mantener, hará esfuerzos extraordinarios por no defraudarte.",
                            situationQuestion = "Un integrante talentoso ha bajado su puntualidad y atención al detalle últimamente. ¿Cómo lo abordas en privado?",
                            options = listOf(
                                "Atribuirle una gran reputación que mantener: recordarle su historial de excelencia, expresarle tu confianza genuina en su capacidad y hacer que el estándar alto parezca fácil de retomar.",
                                "Decirle que es un irresponsable y que nunca cambiará.",
                                "Amenazarlo frente a sus compañeros sin escuchar qué le ocurre.",
                                "Hacer tú todo su trabajo en silencio acumulando resentimiento."
                            ),
                            correctIndex = 0,
                            authorReasoning = "'Atribuye a la otra persona una buena reputación para que se interese en mantenerla'. El aprecio sincero y la confianza movilizan lo mejor del carácter humano."
                        )
                    ),
                    feynmanChallenge = BookFeynmanChallenge(
                        promptQuestion = "Explica con tus palabras la filosofía central de Dale Carnegie y cómo la usarías hoy en una conversación difícil.",
                        guidingHint = "Menciona el deseo humano de sentirse apreciado, por qué evitar la crítica destructiva y cómo ponerte en el lugar del otro.",
                        keyConcepts = listOf("Aprecio", "Empatía", "Escucha", "Prestigio"),
                        modelSimpleExplanation = "El libro de Dale Carnegie enseña que la verdadera influencia nace de comprender el deseo profundo de cada ser humano de sentirse valorado y comprendido. En lugar de criticar o imponer ideas para ganar discusiones, logramos cooperación genuina cuando escuchamos con interés sincero, hablamos desde las necesidades del otro y cuidamos siempre su dignidad y prestigio."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("arte de la guerra") || lower.contains("sun tzu") -> {
                BookPracticalGuide(
                    title = "⚔️ El Arte de la Guerra — Sun Tzu",
                    focusLevel = focusLevel,
                    corePremise = "Observa cómo corre el agua por una montaña: nunca choca de frente contra la roca más dura para desgastarse; rodea los obstáculos sólidos, fluye por las grietas vacías y adapta su forma al terreno hasta dominar el valle.\n\n" +
                        "Sun Tzu enseña que la suprema excelencia estratégica no consiste en ganar cien batallas destruyendo todo a tu paso, sino en vencer y alcanzar tu objetivo sin necesidad de desgaste frontal, mediante el conocimiento profundo del terreno, de ti mismo y de la psicología del adversario.",
                    keyPillars = listOf(
                        "La Suprema Excelencia es Vencer sin Luchar: Las batallas frontales de desgaste agotan tus recursos; el estratega gana primero creando una posición ventajosa antes de entrar en acción.",
                        "Conócete a ti mismo y conoce a tu contraparte: 'Si conoces al adversario y te conoces a ti mismo, no debes temer el resultado de cien desafíos'.",
                        "Ataca el Vacío y Evita lo Lleno: Como el agua, no compitas donde el rival es más fuerte y atrincherado; concentra tu fuerza donde hay una necesidad desatendida o un punto débil."
                    ),
                    scenarios = listOf(
                        BookPracticalScenario(
                            id = "st_${ts}_1",
                            scenarioTitle = "Situación 1: Competir contra un Gigante Establecido",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Recuerda la ley del agua en Sun Tzu: 'Evita lo que es fuerte y golpea lo que es débil'. Chocar de frente en el terreno donde el gigante tiene diez veces más presupuesto es agotamiento seguro.",
                            situationQuestion = "Estás lanzando un proyecto, servicio o discurso frente a un competidor mucho más grande y tradicional. ¿Cuál es la estrategia de Sun Tzu?",
                            options = listOf(
                                "Evitar la guerra frontal de precios y concentrar toda tu agilidad e innovación en el 'vacío' que el gigante descuida: atención personalizada, velocidad de respuesta y un nicho específico desatendido.",
                                "Gastar todos tus ahorros imitando exactamente la misma campaña masiva del gigante.",
                                "Entrar en una disputa pública agresiva que unifique al competidor en tu contra.",
                                "Rendirse antes de analizar las debilidades del mercado."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Sun Tzu afirma: 'Sé extremadamente sutil y fluido como el agua; concentra tu fuerza contra el punto vacío del adversario'. La asimetría y la velocidad superan al volumen rígido."
                        ),
                        BookPracticalScenario(
                            id = "st_${ts}_2",
                            scenarioTitle = "Situación 2: Una Negociación Tensa donde Quieren Provocarte",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Cuando un adversario intenta irritarte o apresurarte, busca que pierdas la claridad mental y salgas de tu posición ventajosa. El general sereno nunca pelea en el momento ni en el terreno elegido por el rival.",
                            situationQuestion = "En un debate o negociación profesional, tu contraparte lanza un comentario provocador para que reacciones con ira e improvises. ¿Qué haces?",
                            options = listOf(
                                "Mantener serenidad absoluta, no morder el anzuelo emocional y llevar la conversación de vuelta a tu terreno preparado de datos, propuestas y tiempos estratégicos.",
                                "Perder la calma y responder al ataque personal olvidando tu objetivo principal.",
                                "Aceptar un acuerdo desfavorable solo para terminar rápido la tensión.",
                                "Revelar todas tus cartas y límites financieros por impulso."
                            ),
                            correctIndex = 0,
                            authorReasoning = "'El buen estratega hace que el adversario acuda a su terreno y nunca se deja arrastrar al terreno del otro'. La disciplina emocional protege tu ventaja táctica."
                        ),
                        BookPracticalScenario(
                            id = "st_${ts}_3",
                            scenarioTitle = "Situación 3: Cerrar un Acuerdo sin Crear Resentimiento Futuro",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Si acorralas a alguien sin dejarle ninguna salida digna, luchará desesperadamente hasta el final. Sun Tzu aconseja: 'Construye siempre un puente de plata para que tu adversario pueda retirarse o ceder con honor'.",
                            situationQuestion = "Tienes todas las pruebas y la ventaja en una negociación para dejar en evidencia a la otra parte, pero necesitas seguir trabajando con ellos todo el año. ¿Cómo cierras el trato?",
                            options = listOf(
                                "Tender un 'puente de oro/plata': asegurar tu objetivo estratégico ofreciendo una salida honorable y beneficios mutuos que conviertan al antiguo rival en un aliado cooperativo.",
                                "Humillar públicamente a la otra parte para demostrar superioridad total.",
                                "Exigir condiciones imposibles que obliguen al otro a sabotear el acuerdo después.",
                                "Renunciar a tus propios objetivos pese a tener la ventaja."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Para Sun Tzu, capturar el terreno intacto y sumar fuerzas es muy superior a destruirlas. Dejar una salida digna evita resistencias desesperadas y asegura una paz duradera."
                        ),
                        BookPracticalScenario(
                            id = "st_${ts}_4",
                            scenarioTitle = "Situación 4: Preparación antes de Subir al Escenario o Reunión Clave",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): 'Los guerreros victoriosos ganan primero y luego van a la batalla; los derrotados van primero a la batalla y allí intentan descubrir cómo ganar'.",
                            situationQuestion = "Mañana tienes la presentación más importante del año ante un comité exigente. ¿Cómo aplicas este principio?",
                            options = listOf(
                                "Realizar inteligencia previa completa: investigar qué objeciones e intereses tiene cada miembro del comité, ensayar tus respuestas clave y asegurar tus aliados antes de que empiece la reunión.",
                                "Confiar al 100% en la improvisación del momento sin conocer a la audiencia.",
                                "Usar la misma presentación genérica sin adaptarla al terreno ni a los decisores.",
                                "Enfocarte solo en el diseño visual de las diapositivas ignorando las preguntas difíciles."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La victoria en Sun Tzu se calcula en el templo (la preparación y la inteligencia previa) antes de que comience el encuentro."
                        )
                    ),
                    feynmanChallenge = BookFeynmanChallenge(
                        promptQuestion = "Explica con tus palabras la filosofía de «El Arte de la Guerra» de Sun Tzu y cómo se aplica hoy al liderazgo, la negociación o la vida diaria.",
                        guidingHint = "Menciona qué significa 'vencer sin luchar', la analogía del agua y la importancia de conocerte a ti mismo y al entorno.",
                        keyConcepts = listOf("Preparación", "Agua", "Terreno", "Serenidad"),
                        modelSimpleExplanation = "El Arte de la Guerra no enseña a buscar conflictos, sino a resolver desafíos con el mínimo desgaste mediante inteligencia y preparación previa. Al igual que el agua que evita las rocas duras y fluye por los espacios abiertos, quien se conoce a sí mismo, comprende el terreno y mantiene la serenidad emocional logra sus objetivos sin choques innecesarios."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("busca de sentido") || lower.contains("viktor frankl") -> {
                BookPracticalGuide(
                    title = "🧠 El Hombre en Busca de Sentido — Viktor Frankl",
                    focusLevel = focusLevel,
                    corePremise = "Entre un estímulo externo (una crisis, una pérdida, una injusticia) y tu respuesta, existe un pequeño espacio invisible. En ese espacio reside tu libertad interior para elegir tu actitud.\n\n" +
                        "Como psiquiatra sobreviviente de los campos de concentración y fundador de la Logoterapia, Viktor Frankl descubrió que la fuerza más poderosa del ser humano no es el placer ni el poder, sino la 'voluntad de sentido': como dijo Nietzsche, 'quien tiene un porqué para vivir puede soportar casi cualquier cómo'.",
                    keyPillars = listOf(
                        "La Última de las Libertades Humanas: Las circunstancias externas pueden quitarte todo salvo una cosa: la libertad de elegir tu actitud interior ante cualquier situación.",
                        "La Voluntad de Sentido (Un 'Porqué'): El ser humano florece cuando su vida apunta a un propósito que lo trasciende: una obra que crear, una persona a quien amar o una actitud valiente ante el sufrimiento inevitable.",
                        "La Pregunta Invertida de la Vida: Deja de preguntarte '¿qué espero yo de la vida?' y pregúntate '¿qué espera la vida de mí en este momento concreto?'."
                    ),
                    scenarios = listOf(
                        BookPracticalScenario(
                            id = "vf_${ts}_1",
                            scenarioTitle = "Situación 1: Una Crisis Inesperada Fuera de tu Control",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Cuando no podemos cambiar una situación externa dolorosa o injusta, nos enfrentamos al desafío de cambiarnos a nosotros mismos eligiendo qué significado y dignidad le daremos a nuestra respuesta.",
                            situationQuestion = "Un proyecto al que dedicaste meses se cancela por causas externas fuera de tu control y sientes frustración e impotencia. ¿Cómo aplicas la visión de Viktor Frankl?",
                            options = listOf(
                                "Ejercer tu libertad interior en el espacio entre estímulo y respuesta: aceptar lo que no puedes controlar y decidir qué aprendizaje, carácter y propósito construirás a partir de este revés.",
                                "Culpar al destino y renunciar a volver a intentar cualquier meta importante.",
                                "Quedarte atrapado en el resentimiento pasivo esperando que el pasado cambie.",
                                "Negar la realidad fingiendo que nada ocurrió."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Para Frankl, lo que define al ser humano no son las condiciones que padece, sino la decisión interior que toma frente a ellas."
                        ),
                        BookPracticalScenario(
                            id = "vf_${ts}_2",
                            scenarioTitle = "Situación 2: El 'Vacío Existencial' en la Rutina Diaria",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): La felicidad no se puede perseguir directamente como un trofeo; la felicidad es la consecuencia natural ('el efecto secundario') de dedicarte a una causa o servicio mayor que tú mismo.",
                            situationQuestion = "Tienes estabilidad material pero sientes apatía o falta de motivación ('vacío existencial') al empezar la semana. ¿Qué camino propone la Logoterapia?",
                            options = listOf(
                                "Conectar tu trabajo diario con un 'porqué' trascendente: identificar a quién ayudas, qué problema real resuelves con tu esfuerzo y asumir responsabilidad concreta por una misión valiosa.",
                                "Buscar solo distracciones superficiales inmediatas para olvidar el aburrimiento.",
                                "Obsesionarte con preguntarte cada hora si eres feliz o no.",
                                "Aislarte de tus responsabilidades y vínculos humanos."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Frankl explica que el éxito y la felicidad llegan precisamente cuando dejamos de perseguirlos con ansiedad y nos entregamos con sentido a una tarea o a las personas que nos necesitan."
                        ),
                        BookPracticalScenario(
                            id = "vf_${ts}_3",
                            scenarioTitle = "Situación 3: La Intención Paradójica ante el Miedo Escénico",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Frankl descubrió que la 'hiperintención' y el miedo anticipatorio ('¡qué horror si me pongo nervioso o me tiembla la voz!') producen exactamente aquello que temes. Pero el sentido del humor y desear paradójicamente lo que temes rompe el círculo vicioso de la ansiedad.",
                            situationQuestion = "Antes de hablar en público sientes temor a que se note que estás nervioso o que sudes. ¿Cómo aplicas la técnica de la 'Intención Paradójica' de Viktor Frankl?",
                            options = listOf(
                                "Desactivar la ansiedad con humor e intención paradójica: decirte con una sonrisa 'hoy voy a demostrarles lo bien que puedo hablar incluso si me tiembla un poco la mano', quitándole dramatismo al síntoma.",
                                "Huir del escenario cinco minutos antes de tu turno.",
                                "Concentrar el 100% de tu mente en vigilar tu pulso cardíaco.",
                                "Prometerte no volver a hablar en público jamás."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La Intención Paradójica es una de las aportaciones clínicas más brillantes de Frankl: al mirar tu miedo con humor y quitarle la presión de evitarlo, la ansiedad anticipatoria se desvanece."
                        ),
                        BookPracticalScenario(
                            id = "vf_${ts}_4",
                            scenarioTitle = "Situación 4: Visualizar el Futuro en Tiempos Difíciles",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): En los momentos más oscuros del campo, Frankl sobrevivió imaginándose a sí mismo en el futuro dentro de un salón iluminado dando una conferencia sobre la psicología de lo que había superado.",
                            situationQuestion = "Estás atravesando una etapa de alta presión laboral o académica que parece interminable. ¿Qué ejercicio mental de Frankl te da resiliencia inmediata?",
                            options = listOf(
                                "Proyectarte hacia una meta futura concreta con sentido: verte a ti mismo más adelante enseñando o compartiendo con otros cómo superaste esta etapa y qué sabiduría obtuviste de ella.",
                                "Pensar que la dificultad actual durará para siempre sin salida posible.",
                                "Compararte negativamente con quienes no tienen problemas hoy.",
                                "Abandonar tus metas de largo plazo."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La fe en un futuro con propósito ('quien tiene un porqué encuentra el cómo') sostiene la fortaleza psicológica e inmunológica del ser humano bajo presión extrema."
                        )
                    ),
                    feynmanChallenge = BookFeynmanChallenge(
                        promptQuestion = "Explica con tus palabras la enseñanza central de «El Hombre en Busca de Sentido» de Viktor Frankl y cómo puedes aplicarla hoy ante un obstáculo.",
                        guidingHint = "Menciona la libertad de elegir tu actitud entre el estímulo y la respuesta, y la frase de que quien tiene un 'porqué' supera cualquier 'cómo'.",
                        keyConcepts = listOf("Sentido", "Actitud", "Libertad", "Porqué"),
                        modelSimpleExplanation = "Viktor Frankl nos enseña que aunque no siempre podemos elegir nuestras circunstancias externas, siempre conservamos la libertad interior de elegir nuestra actitud frente a ellas. Cuando conectamos nuestra vida con un 'porqué' o propósito que trasciende nuestro propio ego, encontramos la fortaleza para transformar cualquier dificultad en crecimiento y sentido."
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                BookPracticalGuide(
                    title = "📖 $cleanBook",
                    focusLevel = focusLevel,
                    corePremise = "Imagina que leer un gran libro sin aplicarlo es como comprar un mapa detallado de una cordillera pero nunca dar el primer paso fuera de casa: la sabiduría solo se vuelve tuya cuando pasa de la memoria a tus decisiones bajo presión.\n\n" +
                        "La tesis central de «$cleanBook» nos invita a transformar nuestra manera de pensar y actuar mediante principios universales: primero comprender la causa profunda del comportamiento humano, luego alinear nuestro carácter y estrategia con ese principio, y finalmente ejecutar acciones coherentes todos los días.",
                    keyPillars = listOf(
                        "Claridad de Principios antes que Reacción Impulsiva: Quien comprende las leyes fundamentales expuestas en «$cleanBook» actúa con estrategia en lugar de reaccionar por impulso emocional.",
                        "Coherencia entre Carácter, Palabra y Acción (Ethos, Pathos y Logos): La verdadera influencia y el liderazgo nacen cuando tu ejemplo personal respalda tus argumentos y conecta con las emociones reales de los demás.",
                        "Práctica Deliberada y Mejora Continua: Los conceptos del autor solo producen resultados extraordinarios cuando se convierten en hábitos de decisión aplicados a problemas cotidianos."
                    ),
                    scenarios = listOf(
                        BookPracticalScenario(
                            id = "bk_${ts}_1",
                            scenarioTitle = "Situación 1: De la Teoría a la Primera Decisión Real",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): En «$cleanBook», el autor muestra que la diferencia entre el éxito y el estancamiento no está en saber qué es lo correcto, sino en vencer la inercia en el momento incómodo de decidir.",
                            situationQuestion = "Hoy enfrentas una situación en tu trabajo o estudio donde lo más cómodo es postergar o reaccionar como siempre, pero sabes que aplicar el principio central de «$cleanBook» cambiaría el resultado. ¿Qué haces?",
                            options = listOf(
                                "Detenerte 5 segundos para observar el problema desde la perspectiva del autor, definir una acción concreta alineada con los pilares del libro y ejecutarla hoy mismo aunque sea en pequeña escala.",
                                "Esperar a terminar de releer el libro tres veces más antes de tomar cualquier acción.",
                                "Reaccionar por impulso emocional olvidando el principio aprendido.",
                                "Culpar al entorno diciendo que la teoría no funciona en la vida real."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La filosofía de «$cleanBook» cobra vida a través de la acción deliberada: aplicar un principio hoy en una decisión concreta genera evidencia real y fortalece tu criterio."
                        ),
                        BookPracticalScenario(
                            id = "bk_${ts}_2",
                            scenarioTitle = "Situación 2: Comunicar y Persuadir bajo Presión",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Para mover a otros a la acción no basta con tener la razón lógica (Logos); necesitas proyectar credibilidad ética (Ethos) y conectar con lo que mueve el corazón de tu audiencia (Pathos).",
                            situationQuestion = "Necesitas convencer a un equipo escéptico de adoptar una nueva idea o dirección estratégica inspirada en «$cleanBook». ¿Cómo estructuras tu mensaje?",
                            options = listOf(
                                "Integrar credibilidad personal y ejemplo propio, conectar primero con la necesidad y emoción real del equipo y presentar luego el argumento lógico con un primer paso claro.",
                                "Imponer la orden por autoridad sin explicar el propósito ni escuchar dudas.",
                                "Presentar solo una lista fría de datos técnicos sin conexión humana.",
                                "Evitar presentar la idea por temor a las críticas."
                            ),
                            correctIndex = 0,
                            authorReasoning = "Tanto en la Retórica clásica como en el liderazgo moderno, la persuasión duradera une la confianza en el líder con la empatía hacia el receptor y la claridad del argumento."
                        ),
                        BookPracticalScenario(
                            id = "bk_${ts}_3",
                            scenarioTitle = "Situación 3: Superar la Resistencia o un Resultado Adverso",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): Ningún maestro ni líder se forja en ausencia de obstáculos; cada resistencia externa es el gimnasio donde se pone a prueba la solidez de tus principios.",
                            situationQuestion = "Intentas aplicar una enseñanza de «$cleanBook» por primera vez, pero encuentras resistencia de otra persona o el resultado inicial no es perfecto. ¿Cuál es la respuesta del maestro?",
                            options = listOf(
                                "Analizar con objetividad qué variable ajustar sin abandonar el principio central, manteniendo la constancia y aprendiendo del feedback real.",
                                "Abandonar el principio al primer obstáculo y volver a los viejos hábitos.",
                                "Enfadarte con los demás porque no cambiaron instantáneamente.",
                                "Concluir que el aprendizaje personal no sirve de nada."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La maestría práctica requiere iteración: mantener firme el principio rector mientras ajustas con inteligencia táctica tu forma de aplicarlo."
                        ),
                        BookPracticalScenario(
                            id = "bk_${ts}_4",
                            scenarioTitle = "Situación 4: Consolidar la Enseñanza en tu Identidad Diaria",
                            inductiveHint = "💡 Pista del Autor (Observa y Deduce): La mejor manera de dominar profundamente un libro es vivirlo y enseñarlo a otros con tu propio ejemplo.",
                            situationQuestion = "¿Qué hábito semanal aseguras para que las ideas de «$cleanBook» no se olviden en una semana?",
                            options = listOf(
                                "Elegir una situación real cada mañana donde aplicarás un pilar del libro y revisar por la noche qué aprendiste de esa experiencia práctica.",
                                "Guardar el libro en la estantería sin volver a pensar en sus ideas.",
                                "Memorizar citas textuales solo para repetirlas sin aplicarlas.",
                                "Acumular decenas de libros nuevos sin practicar ninguno."
                            ),
                            correctIndex = 0,
                            authorReasoning = "La reflexión diaria combinada con acción concreta convierte las ideas del autor en parte permanente de tu carácter y liderazgo."
                        )
                    ),
                    feynmanChallenge = BookFeynmanChallenge(
                        promptQuestion = "Explica con tus palabras la enseñanza principal de «$cleanBook» y cómo la aplicarías hoy mismo en una situación real.",
                        guidingHint = "Resume la idea central del autor con un ejemplo sencillo y menciona una decisión concreta que tomarás hoy.",
                        keyConcepts = listOf("Principio", "Acción", "Carácter", "Estrategia"),
                        modelSimpleExplanation = "La enseñanza central de «$cleanBook» consiste en comprender los principios que rigen nuestras decisiones y relaciones para actuar con propósito en vez de por inercia. Aplicarlo hoy significa elegir una situación real de nuestro día, observarla con la perspectiva del autor y ejecutar una acción coherente que fortalezca nuestro carácter y resultados."
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
