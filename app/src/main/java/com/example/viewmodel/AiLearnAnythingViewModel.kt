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

private const val TAG = "AiLearnAnythingVM"

data class InductiveExerciseItem(
    val id: String,
    val conceptTitle: String,
    val inductiveTeachingBefore: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class FeynmanVoiceChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelSimpleAnswer: String
)

data class InductiveTopicLesson(
    val topic: String,
    val depthLevel: String,
    val tutorWelcome: String,
    val hookObservation: String,
    val generalInductiveLesson: String,
    val corePrinciples: List<String>,
    val exercises: List<InductiveExerciseItem>,
    val feynmanChallenge: FeynmanVoiceChallenge,
    val isFromCloudAi: Boolean = true
)

data class TopicChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class FeynmanEvaluationResult(
    val spokenText: String,
    val clarityScorePercent: Int,
    val matchedConcepts: List<Pair<String, Boolean>>,
    val aiFeedback: String
)

class AiLearnAnythingViewModel : ViewModel() {

    val suggestedTopics = listOf(
        "⚛️ ¿Cómo funciona la Física Cuántica?",
        "💰 Finanzas e Interés Compuesto",
        "🧠 Psicología de la Persuasión y Hábitos",
        "🤖 Cómo funciona la Inteligencia Artificial",
        "🏛️ Filosofía Estoica aplicada a la vida",
        "🧬 Cómo funciona el ADN y la Genética",
        "📈 Economía: Inflación y Oferta/Demanda",
        "🚀 Astronomía: Agujeros Negros y el Tiempo"
    )

    val depthLevels = listOf("Básico", "Intermedio", "Experto")

    val quickFollowUpPrompts = listOf(
        "💡 Explícamelo con una analogía cotidiana",
        "🛠️ ¿Cómo aplico esto en mi vida diaria?",
        "🧩 Ponme un caso práctico para deducir",
        "❓ ¿Cuál es el mito más común sobre este tema?"
    )

    private val _selectedDepth = MutableStateFlow("Intermedio")
    val selectedDepth: StateFlow<String> = _selectedDepth.asStateFlow()

    private val _topicQuery = MutableStateFlow("¿Cómo funciona la Física Cuántica?")
    val topicQuery: StateFlow<String> = _topicQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingMoreExercises = MutableStateFlow(false)
    val isGeneratingMoreExercises: StateFlow<Boolean> = _isGeneratingMoreExercises.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private val _currentLesson = MutableStateFlow(
        buildAdaptiveOfflineInductiveLesson("¿Cómo funciona la Física Cuántica?", "Intermedio", batchSeed = 0)
    )
    val currentLesson: StateFlow<InductiveTopicLesson> = _currentLesson.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<TopicChatMessage>>(
        listOf(
            TopicChatMessage(
                id = "welcome_0",
                isUser = false,
                text = "¡Hola! Soy tu Tutor de Aprendizaje Inductivo. Elige cualquier tema arriba o hazme una pregunta aquí: primero observaremos ejemplos reales para que tú mismo descubras la lógica y luego resolverás los ejercicios."
            )
        )
    )
    val chatMessages: StateFlow<List<TopicChatMessage>> = _chatMessages.asStateFlow()

    private val _feynmanResult = MutableStateFlow<FeynmanEvaluationResult?>(null)
    val feynmanResult: StateFlow<FeynmanEvaluationResult?> = _feynmanResult.asStateFlow()

    private var exerciseBatchCounter = 0

    // Schema JSON estructurado con Schema.obj según las guías de Firebase AI Logic
    private val inductiveLessonSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "topicTitle" to Schema.string("Título claro y atractivo del tema solicitado"),
                "tutorWelcome" to Schema.string("Saludo motivador del tutor invitando al pensamiento inductivo sobre el tema"),
                "hookObservation" to Schema.string("Fenómeno cotidiano, experimento mental o caso real concreto desde el que parte la observación inductiva"),
                "generalInductiveLesson" to Schema.string("Lección general inductiva (2 a 3 párrafos claros) que lleva al lector desde el ejemplo concreto hasta descubrir la ley o principio general del tema"),
                "corePrinciples" to Schema.array(
                    items = Schema.string("Principio o conclusión clave descubierta inductivamente"),
                    description = "3 principios fundamentales del tema"
                ),
                "exercises" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "conceptTitle" to Schema.string("Subtema o principio que evalúa este ejercicio"),
                            "inductiveTeachingBefore" to Schema.string("Enseñanza o guía inductiva PREVIA al ejercicio (3 a 4 oraciones): presenta una observación, analogía o premisas lógicas que permitan al usuario deducir por sí mismo cuál debe ser la respuesta correcta sin revelarla literalmente"),
                            "question" to Schema.string("Pregunta interactiva que el estudiante puede responder aplicando la deducción anterior"),
                            "options" to Schema.array(
                                items = Schema.string("Opción de respuesta"),
                                description = "Exactamente 4 opciones de respuesta"
                            ),
                            "correctIndex" to Schema.integer("Índice de la respuesta correcta entre 0 y 3"),
                            "explanation" to Schema.string("Explicación formativa que confirma cómo la pista inductiva llevaba a esta respuesta correcta")
                        )
                    ),
                    description = "Lista de 4 ejercicios interactivos con enseñanza inductiva previa sobre el tema"
                ),
                "feynmanChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Pregunta reto para que el usuario explique el concepto con su propia voz como si se lo enseñara a un amigo"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su explicación en voz alta"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Palabra o concepto clave corto del tema"),
                            description = "4 conceptos o palabras clave relacionadas con el tema"
                        ),
                        "modelSimpleAnswer" to Schema.string("Ejemplo de explicación sencilla y clara en 2 o 3 oraciones")
                    )
                )
            )
        )
    }

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = inductiveLessonSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = inductiveLessonSchema
            }
        )
    }

    private val textCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.65f
            }
        )
    }

    fun selectDepth(depth: String) {
        _selectedDepth.value = depth
    }

    fun updateTopicQuery(query: String) {
        _topicQuery.value = query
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

    fun generateInductiveLessonForTopic(customTopic: String? = null) {
        val rawTopic = (customTopic ?: _topicQuery.value).trim()
            .replace(Regex("^[⚛️💰🧠🤖🏛️🧬📈🚀💡🛠️🧩❓]+\\s*"), "")
            .trim()
        val targetTopic = rawTopic.ifBlank { "¿Cómo funciona la Física Cuántica?" }
        _topicQuery.value = targetTopic
        val depth = _selectedDepth.value
        exerciseBatchCounter = 0

        _isLoading.value = true
        _selectedAnswers.value = emptyMap()
        _feynmanResult.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildAdaptiveOfflineInductiveLesson(targetTopic, depth, exerciseBatchCounter)
                    _currentLesson.value = offline
                    resetChatForNewTopic(offline)
                    return@launch
                }

                val prompt = buildInductiveJsonPrompt(targetTopic, depth, batchNumber = 1)
                val cloudLesson = requestCloudInductiveLesson(prompt, targetTopic, depth)
                if (cloudLesson != null) {
                    _currentLesson.value = cloudLesson
                    resetChatForNewTopic(cloudLesson)
                } else {
                    val offline = buildAdaptiveOfflineInductiveLesson(targetTopic, depth, exerciseBatchCounter)
                    _currentLesson.value = offline
                    resetChatForNewTopic(offline)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando lección inductiva", e)
                    val offline = buildAdaptiveOfflineInductiveLesson(targetTopic, depth, exerciseBatchCounter)
                    _currentLesson.value = offline
                    resetChatForNewTopic(offline)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando lección inductiva, usando versión adaptada", e)
                val offline = buildAdaptiveOfflineInductiveLesson(targetTopic, depth, exerciseBatchCounter)
                _currentLesson.value = offline
                resetChatForNewTopic(offline)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreInductiveExercises() {
        if (_isGeneratingMoreExercises.value || _isLoading.value) return
        val current = _currentLesson.value
        _isGeneratingMoreExercises.value = true
        exerciseBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineNext = buildAdaptiveOfflineInductiveLesson(current.topic, current.depthLevel, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.exercises.joinToString(" | ") { it.question }
                val prompt = buildInductiveJsonPrompt(
                    targetTopic = current.topic,
                    depth = current.depthLevel,
                    batchNumber = exerciseBatchCounter + 1,
                    avoidQuestions = previousQuestions
                )

                val newLesson = requestCloudInductiveLesson(prompt, current.topic, current.depthLevel)
                if (newLesson != null && newLesson.exercises.isNotEmpty()) {
                    _currentLesson.value = current.copy(
                        exercises = newLesson.exercises
                    )
                    _selectedAnswers.value = emptyMap()
                } else {
                    val offlineNext = buildAdaptiveOfflineInductiveLesson(current.topic, current.depthLevel, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineNext = buildAdaptiveOfflineInductiveLesson(current.topic, current.depthLevel, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando más ejercicios inductivos", e)
                val offlineNext = buildAdaptiveOfflineInductiveLesson(current.topic, current.depthLevel, exerciseBatchCounter)
                _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                _selectedAnswers.value = emptyMap()
            } finally {
                _isGeneratingMoreExercises.value = false
            }
        }
    }

    fun sendTopicChatMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[💡🛠️🧩❓]+\\s*"), "")
            .trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val current = _currentLesson.value
        val userMsg = TopicChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderAiMsg = TopicChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Pensando inductivamente..."
        )

        _chatMessages.value = _chatMessages.value + userMsg + placeholderAiMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres un Mentor de Aprendizaje Inductivo y Socrático experto en "${current.topic}" (Nivel de profundidad: ${current.depthLevel}).
                    Tu objetivo es ayudar al estudiante a comprender "${current.topic}" usando el método inductivo:
                    1. Parte siempre de un ejemplo tangible, observación cotidiana o caso real.
                    2. Guía al estudiante para que descubra el principio o la causa por sí mismo.
                    3. Mantente 100% enfocado en "${current.topic}" sin desviar el tema hacia otras disciplinas no solicitadas.
                    4. Responde en español claro, estructurado y cercano (máximo 160 palabras).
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

                val finalResponse = GeminiClient.chatStream(
                    contents = historyContents,
                    systemPrompt = systemPrompt,
                    onChunk = { partialText ->
                        _chatMessages.value = _chatMessages.value.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partialText) else msg
                        }
                    }
                )

                if (finalResponse.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalResponse)
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = finalResponse) else msg
                    }
                } else {
                    val fallbackReply = buildOfflineChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallbackReply) else msg
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallbackReply = buildOfflineChatReply(current, cleanQuestion)
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallbackReply) else msg
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en chat del tema, usando respuesta inductiva local", e)
                val fallbackReply = buildOfflineChatReply(current, cleanQuestion)
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fallbackReply) else msg
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluateFeynmanVoiceExplanation(spokenTranscript: String) {
        val current = _currentLesson.value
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
        val wordCountBonus = (spokenTranscript.split(Regex("\\s+")).size * 3).coerceAtMost(35)
        val baseScore = if (conceptChecks.isNotEmpty()) {
            (((matchedCount.toFloat() / conceptChecks.size) * 65).toInt() + wordCountBonus).coerceIn(25, 100)
        } else {
            75
        }

        val instantFeedback = when {
            baseScore >= 85 -> "¡Excelente síntesis con el Método Feynman! Explicaste «${current.topic}» con tus propias palabras integrando las ideas clave de forma natural."
            baseScore >= 60 -> "¡Muy buena explicación! Captaste la esencia de «${current.topic}». Para que sea aún más completa, intenta conectar también los conceptos resaltados en ámbar."
            else -> "¡Buen primer intento! Escucha o lee la respuesta modelo sencilla y vuelve a explicarlo con un ejemplo cotidiano como si se lo contaras a un amigo."
        }

        _feynmanResult.value = FeynmanEvaluationResult(
            spokenText = spokenTranscript,
            clarityScorePercent = baseScore,
            matchedConcepts = conceptChecks,
            aiFeedback = instantFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingFeynman.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un mentor experto aplicando el Método Feynman sobre el tema "${current.topic}" (Nivel ${current.depthLevel}).
                    Reto planteado al estudiante: "${challenge.promptQuestion}"
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Explicación que el estudiante dio con su voz: "$spokenTranscript"

                    Evalúa en español (máximo 65 palabras) con tono alentador:
                    1. Qué parte de su razonamiento inductivo estuvo acertada y clara.
                    2. Un consejo breve o matiz para que su explicación sea todavía más memorable y precisa.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    textCoachModel.generateContent(prompt)
                }
                val aiText = response.text?.trim().orEmpty()
                if (aiText.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiText)
                    _feynmanResult.value = _feynmanResult.value?.copy(
                        aiFeedback = aiText
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando reto Feynman con Gemini", e)
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private fun resetChatForNewTopic(lesson: InductiveTopicLesson) {
        _chatMessages.value = listOf(
            TopicChatMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "Estamos explorando «${lesson.topic}» (Nivel ${lesson.depthLevel}). He preparado la lección inductiva y ${lesson.exercises.size} ejercicios donde cada pregunta incluye primero una enseñanza inductiva para que deduzcas la respuesta correcta. ¿Sobre qué parte quieres profundizar?"
            )
        )
    }

    private fun buildOfflineChatReply(lesson: InductiveTopicLesson, question: String): String {
        val principles = lesson.corePrinciples.joinToString(" ") { "• $it." }
        return "Para comprender «$question» dentro de **${lesson.topic}** mediante pensamiento inductivo, partamos de lo que observamos en la práctica:\n\n" +
            "${lesson.hookObservation}\n\n" +
            "De ahí deducimos estos principios clave:\n$principles\n\n" +
            "Prueba a aplicar esta lógica en los ejercicios interactivos: lee primero el recuadro «Enseñanza Inductiva Previa» antes de elegir tu respuesta."
    }

    private fun buildInductiveJsonPrompt(
        targetTopic: String,
        depth: String,
        batchNumber: Int,
        avoidQuestions: String = ""
    ): String {
        val avoidClause = if (avoidQuestions.isNotBlank()) {
            "\n- NO repitas ninguna de estas preguntas anteriores: $avoidQuestions"
        } else ""

        return """
            Eres un pedagogo experto en Aprendizaje Inductivo (de lo particular y observable a la regla general) y Método Socrático.
            El estudiante quiere aprender hoy EXACTAMENTE este tema: "$targetTopic" (Nivel de profundidad: "$depth", Serie #$batchNumber).

            REGLAS OBLIGATORIAS:
            1. FIDELIDAD 100% AL TEMA: Todo el contenido, la lección general y los 4 ejercicios deben tratar EXCLUSIVAMENTE sobre "$targetTopic". No mezcles otros temas ajenos.
            2. ENSEÑANZA INDUCTIVA ANTES DE CADA EJERCICIO ("inductiveTeachingBefore"):
               - Antes de cada pregunta interactiva, redacta una cápsula inductiva ("inductiveTeachingBefore") de 3 a 4 oraciones.
               - Esa cápsula debe mostrar un ejemplo concreto, un patrón observable, una analogía cotidiana o dos premisas conectadas que guíen la mente del usuario a un PENSAMIENTO INDUCTIVO sobre por qué la respuesta correcta tiene que ser esa, SIN decir literalmente "la respuesta es la opción X".
               - Así el usuario aprende razonando y deduce la respuesta correcta antes de contestar.$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "topicTitle": "$targetTopic",
              "tutorWelcome": "Saludo breve presentando cómo descubriremos $targetTopic paso a paso",
              "hookObservation": "Observación cotidiana o caso curioso real que despierta la intuición sobre $targetTopic",
              "generalInductiveLesson": "Explicación inductiva clara que parte del caso concreto y lleva al usuario a comprender los fundamentos de $targetTopic",
              "corePrinciples": [
                "Principio 1 descubierto inductivamente sobre $targetTopic",
                "Principio 2 descubierto inductivamente sobre $targetTopic",
                "Principio 3 descubierto inductivamente sobre $targetTopic"
              ],
              "exercises": [
                {
                  "conceptTitle": "Subtema o principio clave #1 de $targetTopic",
                  "inductiveTeachingBefore": "Observa este caso concreto: [ejemplo/patrón real]. Si notas cómo ocurre A y luego B, ¿qué regla podemos deducir?",
                  "question": "A partir de la enseñanza inductiva anterior, ¿qué ocurre o cuál es el principio correcto en esta situación de $targetTopic?",
                  "options": ["Opción 1", "Opción 2", "Opción 3", "Opción 4"],
                  "correctIndex": 0,
                  "explanation": "Explicación clara que confirma cómo la observación inductiva previa nos llevaba a deducir esta respuesta."
                }
              ],
              "feynmanChallenge": {
                "promptQuestion": "Reto en primera persona para que el usuario explique con su voz la idea central de $targetTopic",
                "guidingHint": "Pista para estructurar su explicación usando un ejemplo sencillo",
                "keyConcepts": ["Concepto 1", "Concepto 2", "Concepto 3", "Concepto 4"],
                "modelSimpleAnswer": "Explicación modelo clara y sencilla de $targetTopic en 2-3 oraciones"
              }
            }
        """.trimIndent()
    }

    private suspend fun requestCloudInductiveLesson(
        prompt: String,
        targetTopic: String,
        depth: String
    ): InductiveTopicLesson? {
        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(45_000L) {
                    model.generateContent(prompt)
                }
                val rawText = response.text?.trim().orEmpty()
                if (rawText.isNotBlank()) {
                    val parsed = parseInductiveJsonOrNull(rawText, targetTopic, depth)
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawText)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado inductivo", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado inductivo, probando respaldo", e)
            }
        }

        // Respaldo adicional por chat JSON libre
        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido sin bloques markdown sobre el tema solicitado."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseInductiveJsonOrNull(rawChatJson, targetTopic, depth)
                if (parsed != null && parsed.exercises.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para lección inductiva", e)
        }

        return null
    }

    private fun parseInductiveJsonOrNull(
        rawInput: String,
        fallbackTopic: String,
        depth: String
    ): InductiveTopicLesson? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val topicTitle = json.optString("topicTitle", fallbackTopic).ifBlank { fallbackTopic }
            val welcome = json.optString(
                "tutorWelcome",
                "¡Excelente tema! Vamos a descubrir los secretos de «$topicTitle» mediante el pensamiento inductivo: observando primero ejemplos claros para que tú mismo deduzcas cada respuesta."
            )
            val hookObs = json.optString("hookObservation").trim()
            val generalLesson = json.optString("generalInductiveLesson").trim()

            val principlesArray = json.optJSONArray("corePrinciples")
            val principles = mutableListOf<String>()
            if (principlesArray != null) {
                for (i in 0 until principlesArray.length()) {
                    val p = principlesArray.optString(i).trim()
                    if (p.isNotBlank()) principles.add(p)
                }
            }

            val exercisesArray = json.optJSONArray("exercises")
            val exercisesList = mutableListOf<InductiveExerciseItem>()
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
                    val inductiveTeaching = item.optString("inductiveTeachingBefore").trim()
                    if (opts.size >= 2 && question.isNotBlank()) {
                        val safeCorrect = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        exercisesList.add(
                            InductiveExerciseItem(
                                id = "ind_ex_${System.currentTimeMillis()}_$i",
                                conceptTitle = item.optString("conceptTitle", "Deducción #${i + 1}").ifBlank { "Deducción #${i + 1}" },
                                inductiveTeachingBefore = inductiveTeaching.ifBlank {
                                    "Observa cómo funciona este fenómeno en un caso concreto de $topicTitle y pregúntate qué patrón constante conecta la causa con el resultado."
                                },
                                question = question,
                                options = opts,
                                correctIndex = safeCorrect,
                                explanation = item.optString("explanation", "¡Deducción correcta!")
                            )
                        )
                    }
                }
            }

            if (exercisesList.isEmpty()) return null

            val adaptiveFallback = buildAdaptiveOfflineInductiveLesson(fallbackTopic, depth, exerciseBatchCounter)
            val feynmanObj = json.optJSONObject("feynmanChallenge")
            val feynmanChallenge = if (feynmanObj != null) {
                val conceptsJson = feynmanObj.optJSONArray("keyConcepts")
                val concepts = mutableListOf<String>()
                if (conceptsJson != null) {
                    for (k in 0 until conceptsJson.length()) {
                        val c = conceptsJson.optString(k).trim()
                        if (c.isNotBlank()) concepts.add(c)
                    }
                }
                FeynmanVoiceChallenge(
                    promptQuestion = feynmanObj.optString("promptQuestion").ifBlank { adaptiveFallback.feynmanChallenge.promptQuestion },
                    guidingHint = feynmanObj.optString("guidingHint").ifBlank { adaptiveFallback.feynmanChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { adaptiveFallback.feynmanChallenge.keyConcepts },
                    modelSimpleAnswer = feynmanObj.optString("modelSimpleAnswer").ifBlank { adaptiveFallback.feynmanChallenge.modelSimpleAnswer }
                )
            } else {
                adaptiveFallback.feynmanChallenge
            }

            InductiveTopicLesson(
                topic = topicTitle,
                depthLevel = depth,
                tutorWelcome = welcome,
                hookObservation = hookObs.ifBlank { adaptiveFallback.hookObservation },
                generalInductiveLesson = generalLesson.ifBlank { adaptiveFallback.generalInductiveLesson },
                corePrinciples = principles.ifEmpty { adaptiveFallback.corePrinciples },
                exercises = exercisesList,
                feynmanChallenge = feynmanChallenge,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de lección inductiva", e)
            null
        }
    }

    /**
     * Motor local de aprendizaje inductivo adaptado al tema solicitado para modo sin internet.
     */
    private fun buildAdaptiveOfflineInductiveLesson(
        topic: String,
        depth: String,
        batchSeed: Int
    ): InductiveTopicLesson {
        val cleanTopic = topic.trim().ifBlank { "¿Cómo funciona la Física Cuántica?" }
        val lower = cleanTopic.lowercase(Locale("es", "ES"))
        val ts = System.currentTimeMillis() + batchSeed

        return when {
            lower.contains("cuántica") || lower.contains("cuantica") || lower.contains("física") || lower.contains("fisica") || lower.contains("átomo") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Vamos a descubrir la Física Cuántica por inducción! En lugar de memorizar fórmulas, observaremos experimentos reales para que tú mismo deduzcas las leyes del mundo subatómico.",
                    hookObservation = "Imagina que lanzas canicas contra una pared con dos rendijas: detrás verás dos líneas marcadas. Pero cuando los físicos lanzaron electrones diminutos por esas mismas dos rendijas sin mirarlos, en la pantalla del fondo apareció un patrón de ondas entrelazadas, ¡como si cada electrón hubiera pasado por ambas rendijas a la vez!",
                    generalInductiveLesson = "Al observar el mundo cotidiano (pelotas, coches, planetas), cada objeto tiene una posición fija y una velocidad definida. Sin embargo, al bajar a la escala de los átomos y fotones, los experimentos revelan que la materia no se comporta solo como 'bolitas sólidas', sino también como ondas de posibilidad.\n\nSolo cuando un detector interactúa o mide la partícula, esa onda de múltiples posibilidades colapsa en una única ubicación concreta. De estas observaciones nacen los pilares cuánticos: la dualidad onda-partícula, la superposición de estados y la cuantización de la energía en paquetes discretos llamados 'cuantos'.",
                    corePrinciples = listOf(
                        "Dualidad Onda-Partícula: La luz y los electrones se propagan como ondas pero interactúan en puntos concretos como partículas.",
                        "Superposición Cuántica: Antes de ser medido, un sistema cuántico existe en una combinación de varios estados posibles simultáneamente.",
                        "Principio de Incertidumbre de Heisenberg: Cuanto con mayor precisión medimos la posición de una partícula subatómica, menos podemos conocer su momento (velocidad) exacto."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_1",
                            conceptTitle = "1. Deducción de la Superposición Cuántica",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Imagina una moneda girando rápidamente en el aire sobre una mesa. Mientras está girando, ¿es cara o es cruz? No es ninguna de las dos por separado: contiene ambas posibilidades activas al mismo tiempo. Solo cuando pones la mano encima y la detienes sobre la mesa (la mides), la moneda adopta un único resultado definitivo.",
                            question = "Siguiendo esa misma lógica de la moneda girando, ¿cómo describe la física cuántica el estado de un electrón ANTES de que un instrumento lo mida?",
                            options = listOf(
                                "Está en superposición cuántica: una combinación simultánea de múltiples estados posibles hasta que la medición lo define.",
                                "Está completamente quieto e inmóvil en el centro del núcleo atómico.",
                                "Viaja más rápido que la velocidad de la luz en línea recta sin cambiar nunca.",
                                "Pierde toda su carga eléctrica y desaparece del universo."
                            ),
                            correctIndex = 0,
                            explanation = "¡Deducción exacta! Al igual que la moneda girando representa ambas caras posibles hasta que tu mano la detiene, un sistema cuántico permanece en 'superposición de estados' hasta que interactúa con una medición."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_2",
                            conceptTitle = "2. Deducción de los 'Cuantos' de Energía",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Piensa en la diferencia entre subir por una rampa lisa y subir por una escalera de escalones. En una rampa puedes detenerte a cualquier altura intermedia (1.23 metros). Pero en una escalera solo puedes pisar en el escalón 1, en el escalón 2 o en el 3; nunca puedes quedarte flotando a mitad de camino entre dos escalones.",
                            question = "Cuando Max Planck y Albert Einstein observaron cómo los átomos absorben y emiten luz, descubrieron que la energía subatómica funciona como esa escalera y no como una rampa. ¿Qué conclusión se deduce de esto?",
                            options = listOf(
                                "La energía está 'cuantizada': se emite y absorbe en paquetes discretos o escalones mínimos llamados cuantos (o fotones).",
                                "La energía en los átomos es infinita y no depende de la frecuencia de la luz.",
                                "Los electrones pueden situarse a cualquier distancia arbitraria del núcleo sin restricción.",
                                "La luz no transporta ningún tipo de energía cuando choca con un metal."
                            ),
                            correctIndex = 0,
                            explanation = "¡Brillante razonamiento inductivo! De ahí viene la palabra 'Cuántica': cada escalón indivisible de energía es un 'cuanto' (y en el caso de la luz, un fotón)."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_3",
                            conceptTitle = "3. Deducción del Principio de Incertidumbre",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Imagina que estás en una habitación totalmente a oscuras y quieres saber dónde está un globo muy liviano. Para 'verlo', tienes que lanzarle una pelota de tenis y escuchar dónde rebota. En el instante en que tu pelota golpea el globo para revelarte su posición, el propio golpe empuja al globo y cambia su velocidad.",
                            question = "En el mundo subatómico, para 'ver' un electrón debemos iluminarlo con un fotón de luz que inevitablemente lo golpea y altera su movimiento. ¿Qué ley fundamental dedujo Werner Heisenberg de este hecho?",
                            options = listOf(
                                "El Principio de Incertidumbre: es imposible conocer simultáneamente y con precisión absoluta la posición y la velocidad de una partícula.",
                                "Que los electrones son demasiado grandes para caber dentro de un microscopio óptico.",
                                "Que la gravedad de la Tierra detiene a todos los fotones en la oscuridad.",
                                "Que si apagamos las luces los átomos dejan de moverse por completo."
                            ),
                            correctIndex = 0,
                            explanation = "¡Excelente! Igual que la pelota empuja al globo al tocarlo, el acto de medir la posición a escala cuántica altera el momento (velocidad), estableciendo el límite fundamental del Principio de Incertidumbre."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_4",
                            conceptTitle = "4. Deducción del Entrelazamiento Cuántico",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Supón que tienes un par de zapatos (uno izquierdo y otro derecho) y los guardas sin mirar en dos cajas idénticas. Envías una caja a Madrid y te llevas la otra a Tokio. En el mismo instante en que abres tu caja en Tokio y ves el zapato izquierdo, sabes de inmediato —sin esperar ningún mensaje— que la caja de Madrid contiene el derecho.",
                            question = "En física cuántica, dos partículas nacidas juntas pueden quedar conectadas de modo que medir el estado de una define instantáneamente el estado de la otra a kilómetros de distancia (aunque antes de abrirlas ninguna tenía un estado fijo). ¿Cómo se llama este fenómeno?",
                            options = listOf(
                                "Entrelazamiento cuántico.",
                                "Fusión termonuclear.",
                                "Refracción atmosférica.",
                                "Gravedad newtoniana."
                            ),
                            correctIndex = 0,
                            explanation = "¡Correcto! En el entrelazamiento cuántico, dos partículas comparten un mismo estado cuántico conjunto sin importar la distancia que las separe."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Explica con tu propia voz qué es la Superposición Cuántica usando una analogía sencilla (como la moneda girando) como si se lo enseñaras a un amigo.",
                        guidingHint = "Menciona qué pasa antes de medir la partícula (múltiples estados posibles) y qué ocurre en el momento de medirla.",
                        keyConcepts = listOf("Superposición", "Medición", "Onda", "Cuanto"),
                        modelSimpleAnswer = "En física cuántica, antes de medir una partícula como un electrón, esta no tiene un único lugar fijo, sino que está en superposición de varias posibilidades a la vez, igual que una moneda girando en el aire. Solo cuando la medimos colapsa en un resultado concreto."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("finanza") || lower.contains("interés") || lower.contains("interes") || lower.contains("inversión") || lower.contains("inversion") || lower.contains("dinero") || lower.contains("ahorro") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Descubramos la lógica de las Finanzas y el Interés Compuesto por inducción! Observaremos cómo crece el dinero paso a paso para que tú mismo deduzcas las reglas de los grandes inversores.",
                    hookObservation = "Observa una bola de nieve que rueda desde la cima de una montaña: en la primera vuelta apenas recoge unos gramos de nieve. Pero en la segunda vuelta, como la bola ya es más grande, su superficie recoge más nieve que en la primera. Tras 50 vueltas, cada giro añade más nieve que las primeras diez vueltas juntas.",
                    generalInductiveLesson = "Cuando ahorras dinero bajo el colchón o con interés simple, tus ganancias son siempre planas porque solo trabaja tu capital inicial. En cambio, cuando reinviertes las ganancias generadas cada año, al año siguiente ganas intereses no solo sobre el dinero que pusiste, sino también sobre los intereses de los años anteriores.\n\nDe esta observación nacen las tres leyes de la riqueza sostenible: el tiempo importa más que el monto inicial (efecto exponencial), la inflación erosiona el dinero quieto y la diversificación protege el capital frente a imprevistos.",
                    corePrinciples = listOf(
                        "Interés Compuesto: Los intereses reinvertidos generan nuevos intereses, creando una curva exponencial con el tiempo.",
                        "Valor Real vs. Nominal: Si la inflación sube un 5% y tu dinero rinde un 2%, estás perdiendo un 3% de poder adquisitivo real.",
                        "Regla del 72: Dividir 72 entre la tasa de rendimiento anual te da los años aproximados que tarda tu inversión en duplicarse."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_1",
                            conceptTitle = "1. Deducción del Efecto Bola de Nieve (Interés Compuesto)",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Observa a dos personas que invierten $1,000 al 10% anual. Ana retira cada año sus $100 de ganancia para gastarlos, así que el año 2 vuelve a empezar con $1,000 y vuelve a ganar $100. Bruno, en cambio, deja sus $100 dentro de la cuenta: el año 2 su 10% se calcula sobre $1,100 (gana $110), y el año 3 sobre $1,210 (gana $121).",
                            question = "A partir de lo que ocurre en la cuenta de Bruno cada año, ¿cuál es el motor que hace que el interés compuesto crezca de forma acelerada (exponencial) y no en línea recta?",
                            options = listOf(
                                "La reinversión de los intereses: las ganancias pasadas se suman al capital base y empiezan a generar sus propios intereses.",
                                "Que el banco duplica mágicamente la tasa de porcentaje todos los meses.",
                                "Retirar todas las ganancias cada mes para guardarlas en efectivo.",
                                "Evitar que el dinero permanezca invertido más de un año."
                            ),
                            correctIndex = 0,
                            explanation = "¡Deducción impecable! En la cuenta de Bruno los intereses se convierten en nuevos 'trabajadores' que generan más intereses en el siguiente ciclo."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_2",
                            conceptTitle = "2. Deducción de la Inflación y el Poder Adquisitivo",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Hace cinco años tenías un billete de $100 guardado en un cajón y con él podías comprar 20 cafés de $5. Hoy abres el cajón: el billete sigue diciendo '$100' exactamente igual, pero ahora cada café cuesta $10, por lo que solo puedes comprar 10 cafés.",
                            question = "Observando ese billete de $100 y la cantidad de cafés que compra hoy frente a hace cinco años, ¿qué conclusión financiera podemos deducir sobre dejar los ahorros inmóviles sin rendimiento?",
                            options = listOf(
                                "Aunque el valor nominal ($100) no cambia, la inflación reduce su poder adquisitivo real con el paso del tiempo.",
                                "Guardar efectivo en un cajón garantiza que el dinero compre más productos cada año.",
                                "La inflación solo afecta a las empresas y nunca al consumidor que ahorra en efectivo.",
                                "El valor real del dinero depende únicamente del color del billete."
                            ),
                            correctIndex = 0,
                            explanation = "¡Exacto! Al observar cuántos bienes reales compra el mismo billete, deducimos la diferencia entre dinero nominal (el número impreso) y poder adquisitivo real."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_3",
                            conceptTitle = "3. Deducción de la Regla del 72",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Los matemáticos financieros notaron un patrón muy curioso al calcular el interés compuesto: con una tasa del 7.2% anual, un capital se duplica en 10 años (72 ÷ 7.2 = 10). Con una tasa del 12% anual, se duplica en 6 años (72 ÷ 12 = 6).",
                            question = "Aplicando ese mismo patrón inductivo (72 dividido entre la tasa anual), ¿en cuántos años aproximadamente se duplicará una inversión que rinde el 8% anual compuesto?",
                            options = listOf(
                                "En aproximadamente 9 años (porque 72 ÷ 8 = 9).",
                                "En exactamente 80 años.",
                                "En 2 años sin importar la tasa.",
                                "Nunca puede duplicarse al 8% anual."
                            ),
                            correctIndex = 0,
                            explanation = "¡Cálculo inductivo perfecto! Al observar que 72 ÷ tasa = años para duplicar, dedujiste al instante que 72 ÷ 8 = 9 años."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_4",
                            conceptTitle = "4. Deducción de la Diversificación del Riesgo",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Un agricultor planta el 100% de su terreno únicamente con tomates. Si ese verano llega una plaga específica del tomate, pierde toda su cosecha del año. Su vecino planta 25% tomates, 25% maíz, 25% trigo y 25% manzanas: cuando llega la plaga del tomate, conserva intacto el 75% de su producción.",
                            question = "Trasladando la experiencia de estos dos agricultores a una cartera de inversiones financieras, ¿qué principio fundamental deducimos?",
                            options = listOf(
                                "Diversificar en distintos activos y sectores evita que la caída de una sola inversión arruine todo tu patrimonio.",
                                "Lo más seguro es invertir todo el ahorro de tu vida en una sola acción de moda.",
                                "Si divides tu inversión en varios activos es imposible obtener ganancias.",
                                "El riesgo desaparece si inviertes todo en el activo más volátil del mercado."
                            ),
                            correctIndex = 0,
                            explanation = "¡Muy bien deducido! La diversificación distribuye el riesgo no sistemático para proteger el capital global."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Explica con tu voz qué es el Interés Compuesto y por qué se parece a una bola de nieve, como si se lo enseñaras a alguien que empieza a ahorrar.",
                        guidingHint = "Compara qué pasa cuando retiras los intereses frente a cuando los reinviertes cada año.",
                        keyConcepts = listOf("Reinversión", "Intereses", "Tiempo", "Inflación"),
                        modelSimpleAnswer = "El interés compuesto ocurre cuando no retiras las ganancias de tu inversión, sino que las sumas al capital para que el próximo año esas ganancias también generen sus propios intereses, creciendo como una bola de nieve con el tiempo."
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                // Lección inductiva dinámica adaptada directamente al tema escrito por el usuario
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Excelente elección! Vamos a dominar «$cleanTopic» (Nivel $depth) a través del pensamiento inductivo: primero analizaremos observaciones y patrones concretos para que tú mismo deduzcas la respuesta correcta en cada ejercicio.",
                    hookObservation = "Si observas cómo aprenden los mayores expertos en «$cleanTopic», notarás algo fascinante: no empezaron memorizando definiciones abstractas, sino observando casos reales, comparando qué ocurría cuando cambiaban una variable y deduciendo la regla general a partir de la experiencia.",
                    generalInductiveLesson = "El pensamiento inductivo sobre «$cleanTopic» funciona en tres pasos naturales:\n1) Observación particular: miramos un ejemplo concreto y medible en la realidad.\n2) Identificación del patrón: detectamos qué causa se repite siempre antes de producir el efecto.\n3) Formulación del principio: comprendemos la ley general de «$cleanTopic» para poder predecir y resolver nuevos problemas con criterio propio.",
                    corePrinciples = listOf(
                        "De lo concreto a lo general: Todo principio sólido de «$cleanTopic» se comprende mejor partiendo de un caso observable.",
                        "Causa y efecto verificable: Entender por qué ocurre un fenómeno permite aplicarlo en situaciones nuevas sin memorizar a ciegas.",
                        "Síntesis activa (Método Feynman): Si puedes explicar «$cleanTopic» con un ejemplo sencillo en tus propias palabras, lo has dominado de verdad."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "gen_ind_${ts}_1",
                            conceptTitle = "1. Deducción de la Regla desde el Ejemplo en «$cleanTopic»",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Imagina que al estudiar «$cleanTopic» observas tres casos reales distintos: en el Caso A, en el Caso B y en el Caso C, cada vez que se aplica una preparación estructurada y se mide el resultado, el rendimiento mejora de forma constante; en cambio, cuando se improvisa sin método, el resultado falla.",
                            question = "Partiendo de esos tres casos particulares observados en «$cleanTopic», ¿qué conclusión inductiva podemos extraer?",
                            options = listOf(
                                "Podemos inducir una regla general: la aplicación sistemática del método en «$cleanTopic» es el factor causal que explica el éxito.",
                                "Que los casos observados no tienen ninguna relación con «$cleanTopic».",
                                "Que es mejor ignorar la evidencia empírica y decidir siempre al azar.",
                                "Que observar ejemplos reales impide comprender la teoría."
                            ),
                            correctIndex = 0,
                            explanation = "¡Exacto! El razonamiento inductivo consiste precisamente en observar casos particulares consistentes (A, B y C) para inferir el principio general que los gobierna."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ind_${ts}_2",
                            conceptTitle = "2. Deducción de Causa Raíz vs. Síntoma en «$cleanTopic»",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: Supón que en el tablero de un automóvil se enciende una luz roja de alerta de temperatura. Si pegas una cinta negra encima de la luz para no verla, la luz desaparece de tu vista, pero a los pocos kilómetros el motor se sobrecalienta porque la falta de refrigerante (la causa raíz) seguía ahí.",
                            question = "Aplicando esta analogía al resolver un problema complejo dentro de «$cleanTopic», ¿qué diferencia debes distinguir para lograr una solución duradera?",
                            options = listOf(
                                "Actuar sobre la causa raíz subyacente que origina el problema, en lugar de maquillar únicamente el síntoma visible.",
                                "Ocultar los indicadores superficiales para que nadie note el problema.",
                                "Cambiar todas las piezas al azar sin analizar dónde se originó el fallo.",
                                "Esperar a que el problema se resuelva solo sin intervenir en la causa."
                            ),
                            correctIndex = 0,
                            explanation = "¡Deducción brillante! La analogía de la luz del tablero te llevó directamente a distinguir entre síntoma superficial y causa raíz en «$cleanTopic»."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ind_${ts}_3",
                            conceptTitle = "3. Deducción del Aprendizaje por Contraste en «$cleanTopic»",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: En un laboratorio quieren saber qué ingrediente hace que una planta crezca el doble de rápido. Toman dos macetas con la misma tierra, la misma agua y la misma luz solar; la única diferencia es que a la Maceta 1 le añaden magnesio y a la Maceta 2 no. Al cabo de un mes, solo la Maceta 1 duplicó su tamaño.",
                            question = "Si quieres comprobar qué técnica o variable específica marca la diferencia real al aplicar «$cleanTopic», ¿cómo debes diseñar tu prueba según el caso de las dos macetas?",
                            options = listOf(
                                "Mantener constantes las demás condiciones y modificar una sola variable clave a la vez para observar su efecto real.",
                                "Cambiar diez variables al mismo tiempo sin anotar ninguna.",
                                "No comparar nunca con un grupo o situación de control.",
                                "Repetir siempre lo mismo sin medir los resultados obtenidos."
                            ),
                            correctIndex = 0,
                            explanation = "¡Muy bien deducido! Aislar una variable frente a un control constante es la base del método inductivo y experimental en cualquier disciplina."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ind_${ts}_4",
                            conceptTitle = "4. Deducción de la Transferencia Práctica en «$cleanTopic»",
                            inductiveTeachingBefore = "Enseñanza Inductiva Previa: El físico Richard Feynman observó que muchos estudiantes podían recitar de memoria una definición difícil con palabras técnicas, pero cuando un niño les preguntaba '¿qué significa eso en la vida real?', se quedaban en blanco porque habían memorizado sonidos sin comprender el mecanismo.",
                            question = "A partir de la observación de Feynman, ¿cuál es la prueba definitiva de que realmente has comprendido los fundamentos de «$cleanTopic»?",
                            options = listOf(
                                "Ser capaz de explicarlo con tus propias palabras sencillas y aplicarlo a un ejemplo cotidiano nuevo.",
                                "Repetir textualmente un párrafo técnico sin entender qué significa cada término.",
                                "Usar vocabulario complicado para que nadie pueda hacer preguntas.",
                                "Memorizar respuestas sin saber por qué son ciertas."
                            ),
                            correctIndex = 0,
                            explanation = "¡Excelente! Cuando traduces un principio abstracto de «$cleanTopic» a lenguaje claro y ejemplos propios, demuestras comprensión profunda."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Explica con tu propia voz la idea más importante que has descubierto hoy sobre «$cleanTopic» usando un ejemplo cotidiano.",
                        guidingHint = "Empieza con un ejemplo concreto ('Imagina que...') y luego di qué principio general se deduce de él.",
                        keyConcepts = listOf("Ejemplo", "Patrón", "Causa", "Conclusión"),
                        modelSimpleAnswer = "Para dominar $cleanTopic, primero observamos un caso real en la práctica, identificamos qué causa produce el resultado y a partir de ese patrón deducimos la regla general para aplicarla en nuestra vida."
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
