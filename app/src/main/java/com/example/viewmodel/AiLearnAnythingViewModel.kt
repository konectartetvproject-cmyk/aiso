package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AiQuotaManager
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.Part
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

/**
 * Ejercicio inductivo interactivo:
 * 1) Primero presenta una cápsula de enseñanza inductiva (observación de caso concreto,
 *    patrón o analogía guiada) que lleva al usuario a razonar y deducir el principio.
 * 2) Luego plantea la pregunta de opción múltiple para verificar la deducción.
 * 3) Al elegir cualquier opción, muestra la explicación paso a paso de inmediato.
 */
data class InductiveExerciseItem(
    val id: String,
    val conceptTitle: String,
    val inductiveTeachingBefore: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

/**
 * Reto AISO (Voz o Texto) basado en la metodología de claridad AISO:
 * Concepto claro -> Ejemplo o Historia concreta -> Aplicación práctica.
 */
data class FeynmanVoiceChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelSimpleAnswer: String
)

/**
 * Lección completa de un tema generada por IA con pedagogía inductiva y ejercicios listos.
 */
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

    companion object {
        private const val TAG = "AiLearnAnythingVM"
    }

    val suggestedTopics: List<String> = listOf(
        "¿Cómo funciona la Física Cuántica?",
        "Finanzas: Interés Compuesto e Inversiones",
        "Psicología de la Persuasión y Hábitos",
        "Inteligencia Artificial y Redes Neuronales",
        "Filosofía Estoica aplicada a la vida diaria",
        "Biología: Cómo funciona el ADN y la Genética",
        "Historia: Cómo funcionan la Inflación y la Economía",
        "Astronomía: Agujeros Negros y Espacio-Tiempo"
    )

    val depthLevels: List<String> = listOf(
        "Desde Cero (Intuitivo)",
        "Intermedio (Práctico)",
        "Avanzado (Profundo)"
    )

    private val _topicInput = MutableStateFlow(suggestedTopics.first())
    val topicInput: StateFlow<String> = _topicInput.asStateFlow()

    private val _selectedDepth = MutableStateFlow(depthLevels.first())
    val selectedDepth: StateFlow<String> = _selectedDepth.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingExercises = MutableStateFlow(false)
    val isGeneratingExercises: StateFlow<Boolean> = _isGeneratingExercises.asStateFlow()

    private val _loadingStageText = MutableStateFlow("")
    val loadingStageText: StateFlow<String> = _loadingStageText.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _currentLesson = MutableStateFlow(
        buildAdaptiveOfflineInductiveLesson(
            topic = suggestedTopics.first(),
            depth = depthLevels.first(),
            batchSeed = 1
        )
    )
    val currentLesson: StateFlow<InductiveTopicLesson> = _currentLesson.asStateFlow()

    // Mapa exerciseId -> índice de opción elegida por el usuario
    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    // Chat interactivo sobre el tema actual
    private val _chatMessages = MutableStateFlow<List<TopicChatMessage>>(
        listOf(
            TopicChatMessage(
                id = "welcome_init",
                isUser = false,
                text = _currentLesson.value.tutorWelcome
            )
        )
    )
    val chatMessages: StateFlow<List<TopicChatMessage>> = _chatMessages.asStateFlow()

    private val _chatInput = MutableStateFlow("")
    val chatInput: StateFlow<String> = _chatInput.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    // Evaluación de voz o texto del Reto AISO
    private val _feynmanResult = MutableStateFlow<FeynmanEvaluationResult?>(null)
    val feynmanResult: StateFlow<FeynmanEvaluationResult?> = _feynmanResult.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var exerciseBatchCounter: Int = 1

    // Caché en memoria para cambios de tema en 0 ms
    private val topicCache = mutableMapOf<String, InductiveTopicLesson>()

    private val inductiveLessonSchema: Schema by lazy {
        Schema.obj(
            mapOf(
                "topicTitle" to Schema.string("Título claro del tema solicitado por el usuario"),
                "tutorWelcome" to Schema.string("Bienvenida breve y motivadora del tutor IA sobre este tema específico"),
                "hookObservation" to Schema.string("Observación concreta de la vida real o experimento curioso para iniciar el razonamiento inductivo"),
                "generalInductiveLesson" to Schema.string("Lección general inductiva de 2 párrafos: parte de ejemplos concretos observables y guía al usuario hasta deducir la regla o principio general del tema"),
                "corePrinciples" to Schema.array(
                    Schema.string("Principio o conclusión clave del tema descubierta por inducción")
                ),
                "exercises" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "conceptTitle" to Schema.string("Nombre breve del subconcepto que se va a deducir en este ejercicio"),
                            "inductiveTeachingBefore" to Schema.string("CÁPSULA DE ENSEÑANZA INDUCTIVA PREVIA (3-4 oraciones): Presenta un caso concreto, patrón observable o analogía paso a paso que le enseñe al usuario a DEDUCIR la respuesta correcta por sí mismo antes de leer las opciones."),
                            "question" to Schema.string("Pregunta clara conectada directamente con la enseñanza inductiva previa"),
                            "options" to Schema.array(Schema.string("Opción de respuesta (exactamente 4 opciones)")),
                            "correctIndex" to Schema.integer("Índice de la respuesta correcta de 0 a 3"),
                            "explanation" to Schema.string("Explicación paso a paso que confirma el razonamiento inductivo detrás de la respuesta correcta")
                        )
                    )
                ),
                "feynmanChallenge" to Schema.obj(
                    mapOf(
                        "promptQuestion" to Schema.string("Pregunta reto del Método AISO para que el usuario explique el tema con claridad, ejemplo y aplicación"),
                        "guidingHint" to Schema.string("Pista práctica para estructurar su explicación: 1) Idea central, 2) Ejemplo concreto, 3) Aplicación"),
                        "keyConcepts" to Schema.array(Schema.string("4 conceptos clave que debería mencionar")),
                        "modelSimpleAnswer" to Schema.string("Ejemplo de explicación clara, con analogía y aplicación según el Método AISO en 3 oraciones")
                    )
                )
            )
        )
    }

    // Usamos el modelo rápido lite como primario para baja latencia, y flash como respaldo profundo
    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = inductiveLessonSchema
                temperature = 0.35f
                maxOutputTokens = 2400
            }
        )
    }

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = inductiveLessonSchema
                temperature = 0.4f
                maxOutputTokens = 2800
            }
        )
    }

    init {
        // Pre-cargamos en caché los 8 paquetes de temas sugeridos para respuesta instantánea en 0 ms
        suggestedTopics.forEachIndexed { index, topic ->
            val pack = buildAdaptiveOfflineInductiveLesson(
                topic = topic,
                depth = depthLevels.first(),
                batchSeed = index + 1
            )
            topicCache[cacheKey(topic, depthLevels.first())] = pack
        }
    }

    private fun cacheKey(topic: String, depth: String): String =
        "${topic.trim().lowercase(Locale("es", "ES"))}::${depth.trim()}"

    fun updateTopicInput(value: String) {
        _topicInput.value = value
    }

    fun selectSuggestedTopic(topic: String) {
        _topicInput.value = topic
        val depth = _selectedDepth.value
        val key = cacheKey(topic, depth)
        val cachedOrPack = topicCache[key] ?: buildAdaptiveOfflineInductiveLesson(topic, depth, 1).also {
            topicCache[key] = it
        }
        // Carga instantánea en 0 ms con paquete completo de ejercicios listos
        activeGenerationJob?.cancel()
        _isLoading.value = false
        _isGeneratingExercises.value = false
        _loadingStageText.value = ""
        _statusBannerMessage.value = null
        _currentLesson.value = cachedOrPack
        _selectedAnswers.value = emptyMap()
        _feynmanResult.value = null
        _chatMessages.value = listOf(
            TopicChatMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = cachedOrPack.tutorWelcome
            )
        )
    }

    fun selectDepthLevel(depth: String) {
        if (_selectedDepth.value == depth) return
        _selectedDepth.value = depth
        val currentTopic = _topicInput.value.trim().ifBlank { _currentLesson.value.topic }
        val key = cacheKey(currentTopic, depth)
        val cached = topicCache[key]
        if (cached != null) {
            _currentLesson.value = cached
            _selectedAnswers.value = emptyMap()
            _feynmanResult.value = null
        } else if (suggestedTopics.any { it.equals(currentTopic, ignoreCase = true) }) {
            val pack = buildAdaptiveOfflineInductiveLesson(currentTopic, depth, 1)
            topicCache[key] = pack
            _currentLesson.value = pack
            _selectedAnswers.value = emptyMap()
            _feynmanResult.value = null
        } else {
            generateTopicSession(customTopic = currentTopic, customDepth = depth)
        }
    }

    fun updateChatInput(value: String) {
        _chatInput.value = value
    }

    fun selectExerciseOption(exerciseId: String, optionIndex: Int) {
        _selectedAnswers.value = _selectedAnswers.value.toMutableMap().apply {
            put(exerciseId, optionIndex)
        }
    }

    fun resetExercisesState() {
        _selectedAnswers.value = emptyMap()
    }

    /**
     * Genera la lección inductiva general + 4 ejercicios con enseñanza inductiva previa + Reto AISO.
     * Garantiza que NUNCA quede vacía la pestaña de Ejercicios: muestra de inmediato un paquete
     * adaptativo del tema en 0 ms mientras AISO IA genera la versión personalizada de alta velocidad.
     */
    fun generateTopicSession(
        customTopic: String = _topicInput.value,
        customDepth: String = _selectedDepth.value
    ) {
        val targetTopic = customTopic.trim().ifBlank { suggestedTopics.first() }
        _topicInput.value = targetTopic
        _selectedDepth.value = customDepth
        exerciseBatchCounter = 1

        val key = cacheKey(targetTopic, customDepth)

        // 1. Pre-poblamos en 0 ms un paquete completo con 4 ejercicios para que la UI jamás esté vacía
        val instantPack = topicCache[key] ?: buildAdaptiveOfflineInductiveLesson(
            topic = targetTopic,
            depth = customDepth,
            batchSeed = exerciseBatchCounter
        )
        _currentLesson.value = instantPack
        _selectedAnswers.value = emptyMap()
        _feynmanResult.value = null
        _chatMessages.value = listOf(
            TopicChatMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = instantPack.tutorWelcome
            )
        )

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isLoading.value = true
            _statusBannerMessage.value = null
            _loadingStageText.value = "AISO IA está personalizando lección y ejercicios de «$targetTopic»..."

            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    _statusBannerMessage.value = "Modo rápido local activo: cuota diaria alcanzada. Puedes practicar todos los ejercicios sin límite."
                    return@launch
                }

                val prompt = buildInductiveTopicPrompt(
                    targetTopic = targetTopic,
                    depth = customDepth,
                    batchNumber = exerciseBatchCounter,
                    avoidQuestions = ""
                )

                val generated = requestCloudInductiveLesson(prompt, targetTopic, customDepth)
                if (generated != null) {
                    topicCache[key] = generated
                    _currentLesson.value = generated
                    _selectedAnswers.value = emptyMap()
                    _feynmanResult.value = null
                    _chatMessages.value = listOf(
                        TopicChatMessage(
                            id = "welcome_${System.currentTimeMillis()}",
                            isUser = false,
                            text = generated.tutorWelcome
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generando sesión inductiva para $targetTopic", e)
            } finally {
                _isLoading.value = false
                _loadingStageText.value = ""
            }
        }
    }

    /**
     * Genera una nueva tanda de 4 ejercicios inductivos adicionales sobre el MISMO tema actual.
     */
    fun generateMoreInductiveExercises() {
        val current = _currentLesson.value
        val targetTopic = _topicInput.value.trim().ifBlank { current.topic }
        val depth = _selectedDepth.value
        exerciseBatchCounter += 1

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isGeneratingExercises.value = true
            _statusBannerMessage.value = null
            _loadingStageText.value = "Generando 4 nuevos ejercicios sobre «$targetTopic» (Serie #$exerciseBatchCounter)..."

            try {
                val previousQuestions = current.exercises.joinToString(" | ") { it.question }
                val prompt = buildInductiveTopicPrompt(
                    targetTopic = targetTopic,
                    depth = depth,
                    batchNumber = exerciseBatchCounter,
                    avoidQuestions = previousQuestions
                )

                val generated = if (AiQuotaManager.canMakeRequest()) {
                    requestCloudInductiveLesson(prompt, targetTopic, depth)
                } else null

                if (generated != null && generated.exercises.isNotEmpty()) {
                    _currentLesson.value = current.copy(
                        topic = generated.topic,
                        depthLevel = depth,
                        hookObservation = generated.hookObservation.ifBlank { current.hookObservation },
                        generalInductiveLesson = generated.generalInductiveLesson.ifBlank { current.generalInductiveLesson },
                        corePrinciples = generated.corePrinciples.ifEmpty { current.corePrinciples },
                        exercises = generated.exercises,
                        feynmanChallenge = generated.feynmanChallenge,
                        isFromCloudAi = true
                    )
                    _selectedAnswers.value = emptyMap()
                } else {
                    val rotatedOffline = buildAdaptiveOfflineInductiveLesson(
                        topic = targetTopic,
                        depth = depth,
                        batchSeed = exerciseBatchCounter
                    )
                    _currentLesson.value = current.copy(
                        exercises = rotatedOffline.exercises,
                        isFromCloudAi = false
                    )
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error al generar nuevos ejercicios inductivos", e)
            } finally {
                _isGeneratingExercises.value = false
                _loadingStageText.value = ""
            }
        }
    }

    /**
     * Envía una pregunta o pide una pista inductiva al Tutor IA sobre el tema actual.
     */
    fun sendTopicQuestion(userQuestion: String = _chatInput.value) {
        val cleanQuestion = userQuestion.trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        _chatInput.value = ""
        val currentTopic = _currentLesson.value.topic
        val depth = _selectedDepth.value

        val userMsg = TopicChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        _chatMessages.value = _chatMessages.value + userMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres AISO IA, un Tutor de Aprendizaje Inductivo y Claridad Oratoria experto en "$currentTopic" (Nivel: $depth).
                    REGLAS PEDAGÓGICAS:
                    1. Responde siempre en español claro, estructurado y directo (máximo 120 palabras).
                    2. Usa el método inductivo y el Método AISO: empieza con un ejemplo concreto o analogía real antes de enunciar la regla general.
                    3. Termina con una pregunta breve de reflexión para comprobar que el estudiante comprendió la idea.
                """.trimIndent()

                val recentHistory = _chatMessages.value.takeLast(6).map { msg ->
                    Content(
                        role = if (msg.isUser) "user" else "model",
                        parts = listOf(Part(text = msg.text))
                    )
                }

                val aiReply = GeminiClient.chat(
                    contents = recentHistory,
                    systemPrompt = systemPrompt
                ).trim()

                val finalReply = if (aiReply.isNotBlank()) {
                    aiReply
                } else {
                    "Observemos un caso concreto de «$currentTopic»: ${
                        _currentLesson.value.corePrinciples.firstOrNull()
                            ?: _currentLesson.value.generalInductiveLesson
                    }\n\nSi aplicamos este patrón a tu pregunta («$cleanQuestion»), ¿cómo lo explicarías con un ejemplo cotidiano?"
                }

                _chatMessages.value = _chatMessages.value + TopicChatMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    isUser = false,
                    text = finalReply
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error en chat inductivo del tema", e)
                val fallbackText = "Pensemos inductivamente sobre «$currentTopic»: ${_currentLesson.value.hookObservation} A partir de esta observación, el principio clave es: ${
                    _currentLesson.value.corePrinciples.firstOrNull().orEmpty()
                }"
                _chatMessages.value = _chatMessages.value + TopicChatMessage(
                    id = "ai_err_${System.currentTimeMillis()}",
                    isUser = false,
                    text = fallbackText
                )
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    /**
     * Evalúa con AISO IA la explicación del usuario (hablada con micrófono o escrita por texto)
     * en el Reto AISO, midiendo Claridad, Ejemplos/Historias y Estructura AISO.
     */
    fun evaluateFeynmanVoiceExplanation(spokenTranscript: String) {
        val cleanSpoken = spokenTranscript.trim()
        if (cleanSpoken.isBlank()) return

        val lesson = _currentLesson.value
        val challenge = lesson.feynmanChallenge
        val lowerSpoken = cleanSpoken.lowercase(Locale("es", "ES"))

        val conceptPairs = challenge.keyConcepts.map { concept ->
            val words = concept.lowercase(Locale("es", "ES"))
                .split(" ", ",", ".")
                .filter { it.length >= 4 }
            val isMatch = words.isEmpty() || words.any { w -> lowerSpoken.contains(w) }
            concept to isMatch
        }
        val matched = conceptPairs.filter { it.second }.map { it.first }
        val missing = conceptPairs.filterNot { it.second }.map { it.first }

        val hasExampleMarker = listOf("ejemplo", "como", "imagina", "igual que", "caso", "cuando", "historia").any {
            lowerSpoken.contains(it)
        }
        val ratio = if (challenge.keyConcepts.isNotEmpty()) {
            matched.size.toFloat() / challenge.keyConcepts.size.toFloat()
        } else 0.75f
        val lengthScore = (cleanSpoken.split(Regex("\\s+")).size.coerceAtMost(35) / 35f) * 20f
        val exampleBonus = if (hasExampleMarker) 15 else 5
        val score = ((ratio * 65f) + lengthScore + exampleBonus).toInt().coerceIn(38, 100)

        // Mostramos resultado preliminar instantáneo mientras la IA redacta su feedback AISO personalizado
        val instantFeedback = buildString {
            append("• Claridad del Concepto: ")
            if (matched.isNotEmpty()) {
                append("Conectaste con acierto ${matched.joinToString(", ")}. ")
            } else {
                append("Explicaste la idea con tus propias palabras. ")
            }
            append("\n• Ejemplo o Analogía AISO: ")
            if (hasExampleMarker) {
                append("¡Excelente uso de ejemplos o comparaciones concretas para aterrizar la idea! ")
            } else {
                append("Para subir tu impacto AISO, añade una comparación («Es como cuando...»). ")
            }
            if (missing.isNotEmpty()) {
                append("\n• Prioridad de mejora: Integra también ${missing.joinToString(", ")} para cerrar la aplicación práctica.")
            } else {
                append("\n• Estructura AISO completada con sobresaliente.")
            }
        }

        _feynmanResult.value = FeynmanEvaluationResult(
            spokenText = cleanSpoken,
            clarityScorePercent = score,
            matchedConcepts = conceptPairs,
            aiFeedback = instantFeedback
        )

        viewModelScope.launch {
            _isEvaluatingFeynman.value = true
            try {
                val prompt = """
                    El estudiante está practicando el RETO AISO sobre el tema "${lesson.topic}".
                    Pregunta del Reto AISO: "${challenge.promptQuestion}"
                    Explicación del estudiante: "$cleanSpoken"
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}

                    Evalúa en español con el Método AISO en 3 puntos breves (máximo 85 palabras en total):
                    1. Claridad del concepto (¿Se entiende sin tecnicismos confusos?).
                    2. Uso de ejemplos o analogías concretas.
                    3. Una prioridad práctica para que su explicación sea aún más memorable.
                """.trimIndent()

                val aiFeedback = GeminiClient.chat(
                    contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt))))
                ).trim()
                if (aiFeedback.isNotBlank()) {
                    _feynmanResult.value = _feynmanResult.value?.copy(
                        aiFeedback = aiFeedback
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Conservamos el feedback instantáneo ya mostrado
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private fun buildInductiveTopicPrompt(
        targetTopic: String,
        depth: String,
        batchNumber: Int,
        avoidQuestions: String
    ): String {
        val avoidClause = if (avoidQuestions.isNotBlank()) {
            "\n- NO repitas ninguna de estas preguntas anteriores: $avoidQuestions"
        } else ""

        return """
            Eres AISO IA, un pedagogo experto en Aprendizaje Inductivo (de lo particular y observable a la regla general) y Claridad Comunicativa.
            El estudiante quiere aprender hoy EXACTAMENTE este tema: "$targetTopic" (Nivel de profundidad: "$depth", Serie #$batchNumber).

            REGLAS OBLIGATORIAS:
            1. FIDELIDAD 100% AL TEMA: Todo el contenido, la lección general y los 4 ejercicios deben tratar EXCLUSIVAMENTE sobre "$targetTopic".
            2. ENSEÑANZA INDUCTIVA ANTES DE CADA EJERCICIO ("inductiveTeachingBefore"):
               - Antes de cada pregunta interactiva, redacta una cápsula inductiva ("inductiveTeachingBefore") de 3 oraciones claras.
               - Esa cápsula debe mostrar un ejemplo concreto, un patrón observable o una analogía cotidiana que guíe la mente del usuario a DEDUCIR por qué la respuesta correcta tiene que ser esa, SIN decir literalmente "la respuesta es la opción X".
            3. EXPLICACIÓN PASO A PASO ("explanation"):
               - Explica paso a paso por qué la opción correcta se deduce del caso previo.$avoidClause

            Devuelve un objeto JSON válido con 4 ejercicios completos y el reto AISO ("feynmanChallenge").
        """.trimIndent()
    }

    private suspend fun requestCloudInductiveLesson(
        prompt: String,
        targetTopic: String,
        depth: String
    ): InductiveTopicLesson? {
        // Primero usamos liteStructuredModel por su velocidad superior, luego structuredModel como respaldo
        val models = listOf(liteStructuredModel, structuredModel)
        for (model in models) {
            try {
                val response = withTimeout(22_000L) {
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
                "¡Excelente tema! Vamos a dominar «$topicTitle» con aprendizaje inductivo y ejercicios paso a paso."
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
                                explanation = item.optString("explanation", "¡Deducción correcta! El patrón previo demuestra paso a paso por qué esta es la conclusión lógica.")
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
     * Paquetes de ejercicios y lecciones listos al instante (0 ms) para los temas sugeridos
     * y generador adaptativo inmediato para cualquier tema nuevo escrito por el usuario.
     */
    private fun buildAdaptiveOfflineInductiveLesson(
        topic: String,
        depth: String,
        batchSeed: Int
    ): InductiveTopicLesson {
        val cleanTopic = topic.trim().ifBlank { "¿Cómo funciona la Física Cuántica?" }
        val lower = cleanTopic.lowercase(Locale("es", "ES"))
        val ts = 1000L + batchSeed

        return when {
            lower.contains("cuántica") || lower.contains("cuantica") || lower.contains("física") || lower.contains("fisica") || lower.contains("átomo") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Física Cuántica listo! Observa cada experimento concreto y deduce las leyes del mundo subatómico paso a paso.",
                    hookObservation = "Imagina que lanzas canicas contra una pared con dos rendijas: detrás verás dos líneas marcadas. Pero cuando los físicos lanzaron electrones diminutos por esas mismas dos rendijas sin observarlos, en la pantalla del fondo apareció un patrón de ondas entrelazadas, ¡como si cada electrón hubiera pasado por ambas rendijas a la vez!",
                    generalInductiveLesson = "Al observar el mundo cotidiano (pelotas, coches, planetas), cada objeto tiene una posición fija y una velocidad definida. Sin embargo, al bajar a la escala de los átomos y fotones, los experimentos revelan que la materia se comporta simultáneamente como partícula y como onda de probabilidad.\n\nSolo cuando un detector interactúa o mide la partícula, esa onda de múltiples posibilidades colapsa en una única ubicación concreta. De estas observaciones nacen la dualidad onda-partícula, la superposición cuántica y la cuantización de la energía.",
                    corePrinciples = listOf(
                        "Dualidad Onda-Partícula: La luz y los electrones se propagan como ondas pero interactúan en puntos concretos como partículas.",
                        "Superposición Cuántica: Antes de ser medido, un sistema cuántico existe en una combinación de varios estados posibles simultáneamente.",
                        "Principio de Incertidumbre de Heisenberg: Cuanto con mayor precisión medimos la posición de una partícula subatómica, menos podemos conocer su velocidad exacta."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_1",
                            conceptTitle = "1. Superposición Cuántica",
                            inductiveTeachingBefore = "Imagina una moneda girando rápidamente en el aire sobre una mesa. Mientras gira, no es solo cara ni solo cruz: contiene ambas posibilidades activas al mismo tiempo. Solo cuando pones la mano encima y la detienes (la mides), la moneda adopta un único resultado definitivo.",
                            question = "Siguiendo esa misma lógica de la moneda girando, ¿en qué estado se encuentra un electrón ANTES de que un detector lo mida?",
                            options = listOf(
                                "En superposición cuántica: una combinación simultánea de múltiples estados posibles hasta que la medición lo define.",
                                "Completamente inmóvil en el centro del núcleo atómico.",
                                "Viajando más rápido que la luz en línea recta sin cambiar nunca.",
                                "Sin carga eléctrica ni energía."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Mientras la moneda gira, coexisten cara y cruz.\nPaso 2: Al detenerla con la mano, forzamos un único estado.\nConclusión: Un electrón no medido está en 'superposición de estados' hasta que interactúa con el instrumento de medición."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_2",
                            conceptTitle = "2. Cuantos de Energía",
                            inductiveTeachingBefore = "Piensa en la diferencia entre subir por una rampa lisa y subir por una escalera. En una rampa puedes detenerte a cualquier altura intermedia (1.23 m). Pero en una escalera solo puedes pisar el escalón 1, el 2 o el 3; nunca puedes quedarte flotando a mitad de camino entre dos escalones.",
                            question = "Cuando Planck y Einstein observaron cómo los átomos absorben y emiten luz, vieron que la energía subatómica funciona como esa escalera. ¿Qué se deduce de esto?",
                            options = listOf(
                                "La energía está 'cuantizada': se absorbe y emite en paquetes discretos o escalones mínimos llamados cuantos (fotones).",
                                "La energía en los átomos es continua e infinita en cualquier punto intermedio.",
                                "Los electrones no necesitan energía para saltar de órbita.",
                                "La luz solo existe dentro del vacío absoluto."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Una escalera solo permite alturas discretas (escalones enteros).\nPaso 2: Los electrones en un átomo solo saltan entre órbitas absorbiendo o soltando paquetes exactos de energía.\nConclusión: De ahí nace la palabra 'Cuántica': energía dividida en cuantos o paquetes indivisibles."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_3",
                            conceptTitle = "3. Efecto del Observador",
                            inductiveTeachingBefore = "Imagina que estás en una habitación totalmente a oscuras y quieres saber dónde está un globo flotando. Si para 'detectarlo' le lanzas una pelota de tenis y escuchas el rebote, sabrás dónde estaba el globo, pero el propio golpe de tu pelota habrá desviado el globo.",
                            question = "Para 'ver' un electrón debemos iluminarlo con un fotón de luz, que lo golpea igual que la pelota al globo. ¿Qué principio cuántico explica este fenómeno?",
                            options = listOf(
                                "El Principio de Incertidumbre: medir una partícula subatómica altera su estado, impidiendo conocer posición y velocidad exactas a la vez.",
                                "La Ley de Gravitación Universal de los planetas.",
                                "La conservación de la masa en reacciones químicas.",
                                "Que los instrumentos ópticos no usan energía."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Para detectar algo diminuto hay que interactuar con ello (lanzarle un fotón).\nPaso 2: Ese impacto altera inevitablemente su velocidad o trayectoria.\nConclusión: El Principio de Incertidumbre de Heisenberg demuestra que no podemos medir posición y momento exactos simultáneamente."
                        ),
                        InductiveExerciseItem(
                            id = "qp_ex_${ts}_4",
                            conceptTitle = "4. Entrelazamiento Cuántico",
                            inductiveTeachingBefore = "Supón que tienes un par de zapatos (izquierdo y derecho) y guardas cada uno en una caja cerrada idéntica. Si llevas una caja a Madrid y otra a Tokio, en el instante en que abres tu caja en Madrid y ves el zapato izquierdo, sabes inmediatamente que la caja de Tokio tiene el derecho.",
                            question = "Cuando dos partículas cuánticas nacen acopladas y se separan a gran distancia, medir el estado de una define al instante el estado de la otra. ¿Cómo se llama este fenómeno?",
                            options = listOf(
                                "Entrelazamiento cuántico: una correlación cuántica instantánea entre partículas que comparten un mismo estado de origen.",
                                "Fusión termonuclear de núcleos pesados.",
                                "Refracción atmosférica de la luz solar.",
                                "Gravedad clásica newtoniana."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Dos partículas entrelazadas comparten un único estado cuántico conjunto.\nPaso 2: Al medir la primera, el estado del par queda definido sin importar la distancia.\nConclusión: Este vínculo es el Entrelazamiento Cuántico, base de la computación y criptografía cuántica."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito cómo funciona la Física Cuántica y qué es la superposición para que cualquier persona lo entienda en 30 segundos.",
                        guidingHint = "Estructura AISO: 1) Idea clara (a escala atómica la materia actúa como onda de posibilidades), 2) Ejemplo concreto (la moneda girando o la escalera de energía), 3) Aplicación real.",
                        keyConcepts = listOf("Superposición", "Onda y partícula", "Cuantos de energía", "Medición"),
                        modelSimpleAnswer = "En la física cuántica, las partículas diminutas como los electrones no están en un solo sitio fijo, sino en varias posibilidades a la vez, igual que una moneda girando en el aire. Además, su energía sube y baja por escalones exactos llamados cuantos. Solo cuando las medimos, esa moneda se detiene en un resultado concreto."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("finanza") || lower.contains("interés") || lower.contains("interes") || lower.contains("inversi") || lower.contains("inflación") || lower.contains("econom") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Finanzas e Interés Compuesto listo! Observa cómo crece el dinero paso a paso para deducir las reglas de la riqueza sostenible.",
                    hookObservation = "Observa a dos amigos: Ana ahorra $100 al mes debajo del colchón durante 20 años y junta $24,000. Bruno invierte esos mismos $100 al mes al 10% anual reinvirtiendo las ganancias y termina con más de $75,000. ¡Aportaron exactamente el mismo esfuerzo mensual, pero Bruno triplicó el resultado!",
                    generalInductiveLesson = "En el ahorro lineal solo suma tu esfuerzo directo. En cambio, cuando tus ganancias se quedan dentro de la inversión, el próximo año esas ganancias también producen nuevas ganancias.\n\nAl igual que una bola de nieve que rueda por una ladera y en cada vuelta recoge más nieve porque su superficie ya es más grande, el interés compuesto acelera exponencialmente con el tiempo.",
                    corePrinciples = listOf(
                        "Efecto Bola de Nieve (Interés Compuesto): Reinvertir los rendimientos hace que los intereses generen nuevos intereses de forma exponencial.",
                        "El Tiempo supera al Capital Inicial: Empezar temprano multiplica más el patrimonio que aportar grandes sumas tarde.",
                        "Protección contra la Inflación: El dinero inmóvil pierde poder adquisitivo; invertir por encima de la inflación protege y multiplica tu valor real."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_1",
                            conceptTitle = "1. Interés Simple vs. Compuesto",
                            inductiveTeachingBefore = "Imagina que tienes un manzano. En el Método A, cada año recoges todas las manzanas y te las comes: siempre tendrás solo 1 árbol. En el Método B, plantas las semillas de las manzanas que dio el árbol: al cabo de unos años tendrás un huerto entero produciendo miles de manzanas.",
                            question = "En finanzas, ¿qué representa plantar las semillas de tus manzanas para que produzcan nuevos árboles?",
                            options = listOf(
                                "El Interés Compuesto: reinvertir los intereses ganados para que generen nuevos intereses sobre una base cada vez mayor.",
                                "El Interés Simple: retirar todas las ganancias cada mes para que el capital nunca crezca.",
                                "La depreciación monetaria por exceso de gasto.",
                                "El endeudamiento con tarjetas de crédito."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Si consumes todo el fruto (interés simple), tu capital base nunca aumenta.\nPaso 2: Si reinviertes el fruto (interés compuesto), las ganancias pasan a producir nuevas ganancias.\nConclusión: Esa reinversión continua crea la curva exponencial del interés compuesto."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_2",
                            conceptTitle = "2. El Factor Tiempo en la Inversión",
                            inductiveTeachingBefore = "Observa una hoja de papel que doblas por la mitad repetidamente: en los primeros 3 dobleces apenas mide unos milímetros, pero en los últimos dobleces su grosor se duplica sobre una base gigantesca.",
                            question = "Si la mayor multiplicación del interés compuesto ocurre en los últimos años de la curva, ¿cuál es la decisión financiera más inteligente?",
                            options = listOf(
                                "Empezar a invertir lo antes posible, aunque sea con cantidades pequeñas, para darle más años de multiplicación a la curva.",
                                "Esperar a tener 55 años para empezar a ahorrar todo de golpe.",
                                "Retirar la inversión cada año para reiniciar la cuenta desde cero.",
                                "Guardar el efectivo sin rendimiento durante décadas."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Cada año adicional duplica o multiplica sobre todo lo acumulado antes.\nPaso 2: Perder los primeros 10 años elimina las duplicaciones más grandes del final.\nConclusión: En el interés compuesto, el tiempo en el mercado es el multiplicador más poderoso."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_3",
                            conceptTitle = "3. El Efecto Silencioso de la Inflación",
                            inductiveTeachingBefore = "Hace 10 años, con $10 podías comprar 10 cafés de $1. Hoy tienes exactamente el mismo billete de $10, pero cada café cuesta $2, así que solo puedes comprar 5 cafés. El número impreso en tu billete no cambió, pero lo que puedes comprar cayó a la mitad.",
                            question = "¿Qué regla económica deducimos de este ejemplo de los cafés?",
                            options = listOf(
                                "La inflación reduce el poder adquisitivo del dinero estancado; para no empobrecer, tu rendimiento debe superar la inflación.",
                                "Guardar billetes bajo el colchón aumenta su poder de compra con los años.",
                                "El valor nominal de un billete es idéntico a su poder adquisitivo real siempre.",
                                "La inflación solo afecta a quienes invierten en activos productivos."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El valor nominal ($10) sigue igual, pero los precios subieron.\nPaso 2: Tu valor real (cuántos bienes compras) disminuyó.\nConclusión: Invertir en activos que superen la inflación es indispensable para conservar y crecer tu poder adquisitivo."
                        ),
                        InductiveExerciseItem(
                            id = "fin_ex_${ts}_4",
                            conceptTitle = "4. Regla de la Diversificación",
                            inductiveTeachingBefore = "Si un agricultor planta únicamente tomates y ese verano llega una plaga específica del tomate, pierde el 100% de su cosecha. Si divide su tierra entre tomates, trigo, olivos y maíz, aunque falle uno, los demás sostienen su ingreso.",
                            question = "Aplicando la observación del agricultor a tu portafolio de inversión, ¿por qué diversificar reduce el riesgo sin frenar el crecimiento?",
                            options = listOf(
                                "Porque al distribuir el capital en distintos activos y sectores no correlacionados, la caída de uno se compensa con la estabilidad o subida de otros.",
                                "Porque garantiza que ningún activo del mundo baje jamás de precio.",
                                "Porque obliga a poner todo el dinero en una sola acción volátil.",
                                "Porque elimina la necesidad de reinvertir dividendos."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Concentrar todo en un solo activo expone el 100% del capital a un único fallo.\nPaso 2: Repartir en activos distintos protege la base que necesita el interés compuesto para seguir creciendo.\nConclusión: La diversificación protege el capital contra eventos imprevistos."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito qué es el Interés Compuesto y por qué empezar joven importa más que empezar con mucho dinero.",
                        guidingHint = "Estructura AISO: 1) Concepto claro (ganar intereses sobre los intereses), 2) Ejemplo concreto (la bola de nieve o sembrar las semillas de las manzanas), 3) Aplicación práctica.",
                        keyConcepts = listOf("Reinvertir ganancias", "Bola de nieve", "Tiempo", "Crecimiento exponencial"),
                        modelSimpleAnswer = "El interés compuesto ocurre cuando no gastas las ganancias de tu inversión, sino que las reinviertes para que también generen nuevas ganancias. Es como una bola de nieve rodando por una montaña: cuanto más tiempo rueda, más grande es su tamaño en cada vuelta. Por eso, empezar pronto con poco dinero supera a empezar tarde con mucho."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("psicolog") || lower.contains("persuasi") || lower.contains("hábito") || lower.contains("habito") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Psicología de la Persuasión y Hábitos listo! Observa cómo reacciona el cerebro humano en situaciones reales y deduce las leyes del comportamiento.",
                    hookObservation = "En un experimento en un supermercado, cuando pusieron una mesa con 24 sabores de mermelada, el 60% de la gente se detuvo a mirar pero solo el 3% compró. Cuando redujeron la mesa a solo 6 sabores claros, ¡el 30% compró! Diez veces más ventas al simplificar la decisión.",
                    generalInductiveLesson = "El cerebro humano toma el 95% de sus decisiones buscando ahorrar energía mental. Cuando una decisión o un nuevo hábito requiere demasiada fricción o demasiadas opciones, la mente pospone la acción.\n\nPor el contrario, cuando reducimos la fricción (hacerlo fácil y obvio) y activamos disparadores psicológicos como la reciprocidad, la prueba social y las micro-recompensas inmediatas, el comportamiento cambia sin agotamiento de la fuerza de voluntad.",
                    corePrinciples = listOf(
                        "Bucle del Hábito (Señal → Rutina → Recompensa): Todo hábito perdura cuando tiene un disparador visible, un paso sencillo y una satisfacción inmediata.",
                        "Ley de la Menor Fricción: Reducir los pasos para una buena conducta multiplica su cumplimiento más que la motivación momentánea.",
                        "Principios de Persuasión (Reciprocidad y Prueba Social): Las personas confían y actúan cuando reciben valor primero y ven ejemplos claros de otros."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "psy_ex_${ts}_1",
                            conceptTitle = "1. Diseño del Entorno y Fricción",
                            inductiveTeachingBefore = "Un músico quería practicar guitarra 1 hora al día, pero la guardaba dentro de un estuche cerrado en el armario del fondo y casi nunca practicaba. Cuando compró un soporte y dejó la guitarra visible al lado de su sillón, empezó a tocar todos los días sin esfuerzo.",
                            question = "¿Qué principio psicológico del cambio de hábitos se deduce del caso de la guitarra?",
                            options = listOf(
                                "El diseño del entorno supera a la fuerza de voluntad: hacer visible la señal y eliminar la fricción dispara la acción automática.",
                                "Que solo las personas con talento innato pueden formar hábitos.",
                                "Que para crear un hábito hay que esconder las herramientas bajo llave.",
                                "Que la motivación emocional dura igual las 24 horas del día."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Sacar la guitarra del armario requería 4 pasos incómodos (alta fricción).\nPaso 2: Dejarla a la vista convirtió el entorno en una señal directa de 1 segundo (baja fricción).\nConclusión: Diseñar el entorno para que lo bueno sea fácil y lo malo difícil garantiza la constancia."
                        ),
                        InductiveExerciseItem(
                            id = "psy_ex_${ts}_2",
                            conceptTitle = "2. Principio de Reciprocidad",
                            inductiveTeachingBefore = "En un restaurante, cuando el camarero entregaba la cuenta sin nada más, la propina era normal. Cuando entregaba la cuenta junto con un caramelo de menta de cortesía, la propina subía un 14%. Y si dejaba dos mentas diciendo 'especialmente para ustedes', subía un 23%.",
                            question = "¿Por qué un detalle genuino y previo transforma la respuesta de las personas en la comunicación persuasiva?",
                            options = listOf(
                                "Por el Principio de Reciprocidad: el ser humano siente un impulso psicológico natural a corresponder a quien le aporta valor primero.",
                                "Porque el azúcar del caramelo obliga físicamente a firmar cheques más altos.",
                                "Porque la persuasión consiste en exigir favores sin dar nada antes.",
                                "Porque las personas prefieren que las presionen con amenazas."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El camarero dio un gesto personalizado e inesperado primero.\nPaso 2: El cliente sintió aprecio y el deseo natural de corresponder.\nConclusión: En oratoria y persuasión, aportar valor genuino primero abre la receptividad del interlocutor."
                        ),
                        InductiveExerciseItem(
                            id = "psy_ex_${ts}_3",
                            conceptTitle = "3. La Regla de los 2 Minutos",
                            inductiveTeachingBefore = "Empujar un coche apagado cuesta muchísimo en el primer metro mientras está totalmente quieto. Pero una vez que las ruedas ya están girando, mantenerlo en movimiento requiere menos de la mitad de fuerza.",
                            question = "Si lo más difícil para el cerebro es vencer la inercia inicial, ¿cómo debemos diseñar el inicio de un hábito complejo (como leer o entrenar)?",
                            options = listOf(
                                "Reducir el arranque a una acción de 2 minutos ('leer 1 página' o 'ponerse las zapatillas') para vencer la inercia sin resistencia mental.",
                                "Exigirse 4 horas seguidas desde el primer día o no hacer nada.",
                                "Esperar a sentir ganas perfectas antes de empezar.",
                                "Castigarse si no se logra la perfección absoluta en la primera semana."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Una meta gigante ('correr 10 km') activa la resistencia del cerebro.\nPaso 2: Una micro-meta de 2 minutos ('atarme las zapatillas y salir a la puerta') vence la inercia estática.\nConclusión: Domina el arte de empezar en pequeño antes de optimizar el volumen."
                        ),
                        InductiveExerciseItem(
                            id = "psy_ex_${ts}_4",
                            conceptTitle = "4. Prueba Social y Claridad",
                            inductiveTeachingBefore = "En un hotel pusieron un cartel que decía: 'Ayude al medio ambiente reutilizando su toalla' y el 35% lo hizo. Luego cambiaron el cartel por: 'El 75% de los huéspedes que se alojaron en esta habitación reutilizaron su toalla' y el cumplimiento subió de inmediato al 50%.",
                            question = "¿Qué mecanismo mental hizo que el segundo mensaje fuera mucho más persuasivo?",
                            options = listOf(
                                "La Prueba Social específica: en situaciones de duda, las personas guían su conducta observando lo que hace la mayoría de su propio grupo.",
                                "El uso de palabras técnicas incomprensibles.",
                                "Ocultar los datos reales a los huéspedes.",
                                "Obligar mediante multas económicas."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El primer cartel daba una orden abstracta.\nPaso 2: El segundo cartel mostró una norma social concreta de personas en esa misma habitación.\nConclusión: Mostrar casos reales y prueba social cercana multiplica el poder persuasivo de tu mensaje."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito cómo construir un hábito duradero y persuadir con eficacia sin depender solo de la fuerza de voluntad.",
                        guidingHint = "Estructura AISO: 1) Concepto (reducir la fricción y dar valor primero), 2) Ejemplo concreto (la guitarra visible o la regla de los 2 minutos), 3) Aplicación práctica hoy.",
                        keyConcepts = listOf("Entorno sin fricción", "Regla de 2 minutos", "Reciprocidad", "Recompensa"),
                        modelSimpleAnswer = "Para crear un hábito no basta con tener fuerza de voluntad; hay que diseñar el entorno para que empezar tome menos de dos minutos, como dejar la guitarra fuera del estuche a la vista. Y para persuadir a otros, aplica la reciprocidad y la prueba social: aporta valor genuino primero y muestra ejemplos reales."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("inteligencia artificial") || lower.contains("redes neuronales") || lower.contains("machine learning") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Inteligencia Artificial y Redes Neuronales listo! Descubre cómo aprende una máquina a partir de ejemplos, exactamente igual que el aprendizaje inductivo.",
                    hookObservation = "A un niño pequeño no le enseñas qué es un perro dándole una fórmula matemática con la longitud en milímetros de las orejas. Le muestras 50 perros distintos en el parque y su cerebro detecta por sí solo los patrones comunes hasta que reconoce cualquier perro nuevo al instante.",
                    generalInductiveLesson = "Durante décadas, la programación tradicional consistía en escribir reglas fijas ('Si pasa A, haz B'). Pero para reconocer rostros, traducir idiomas o redactar textos, las reglas fijas no bastan.\n\nEl Aprendizaje Automático (Machine Learning) y las Redes Neuronales imitan al niño en el parque: analizan millones de ejemplos, ajustan conexiones numéricas llamadas 'pesos' cuando se equivocan y aprenden a predecir o generar patrones nuevos con precisión.",
                    corePrinciples = listOf(
                        "Aprendizaje por Ejemplos (Inducción Computacional): La IA no memoriza reglas manuales, sino que extrae patrones estadísticos de miles de datos.",
                        "Redes Neuronales y Pesos: Capas de nodos matemáticos ajustan la importancia ('peso') de cada pista para mejorar su predicción tras cada intento.",
                        "Modelos de Lenguaje (Transformers): Aprenden a predecir y conectar el contexto de las palabras analizando qué términos suelen ir relacionados."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "ai_ex_${ts}_1",
                            conceptTitle = "1. Programación Clásica vs. Machine Learning",
                            inductiveTeachingBefore = "Para hacer una calculadora de impuestos basta con programar una regla fija: 'Multiplica el precio por 0.16'. Pero si intentas escribir reglas fijas para reconocer una foto de un gato escrito a mano, fallarás porque hay millones de posturas, luces y razas diferentes.",
                            question = "¿Cómo resuelve el Machine Learning (Aprendizaje Automático) el reconocimiento de imágenes donde las reglas manuales fallan?",
                            options = listOf(
                                "Entrenando al algoritmo con miles de fotos de ejemplo para que descubra por sí mismo los patrones visuales que definen a un gato.",
                                "Contratando a una persona para que revise cada foto manualmente dentro del teléfono.",
                                "Eliminando todos los colores de las fotografías.",
                                "Prohibiendo que la cámara tome fotos con ángulos distintos."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Las reglas manuales rígidas no cubren la variedad infinita del mundo real.\nPaso 2: Al mostrar miles de ejemplos etiquetados, el modelo induce las características comunes (bordes, formas, texturas).\nConclusión: El Machine Learning aprende de los datos en vez de reglas escritas a mano."
                        ),
                        InductiveExerciseItem(
                            id = "ai_ex_${ts}_2",
                            conceptTitle = "2. Cómo Aprende una Red Neuronal (Ajuste de Pesos)",
                            inductiveTeachingBefore = "Imagina que estás aprendiendo a lanzar tiros libres de baloncesto. En el primer tiro lanzas muy fuerte y el balón rebota lejos. Tu cerebro observa el error ('me pasé de fuerza') y en el siguiente tiro reduce la fuerza un poco hasta que encestas.",
                            question = "En una red neuronal artificial, ¿qué ocurre durante el entrenamiento cada vez que la red hace una predicción y comete un error?",
                            options = listOf(
                                "Calcula la diferencia entre su respuesta y la correcta (función de pérdida) y ajusta ligeramente sus pesos internos para equivocarse menos en el siguiente intento.",
                                "Borra todo su disco duro y apaga el procesador.",
                                "Deja los pesos exactamente iguales sin importar si acertó o falló.",
                                "Cambia el idioma del sistema operativo."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: La red intenta predecir y mide qué tan lejos quedó del resultado real (error o pérdida).\nPaso 2: Mediante retropropagación, ajusta sus conexiones internas ('pesos') como el jugador que corrige su fuerza.\nConclusión: Tras miles de ajustes, la red alcanza alta precisión."
                        ),
                        InductiveExerciseItem(
                            id = "ai_ex_${ts}_3",
                            conceptTitle = "3. La Calidad de los Datos (Sesgo y Generalización)",
                            inductiveTeachingBefore = "Si un estudiante de botánica estudia únicamente fotos de manzanas rojas durante un año, cuando le muestres una manzana verde dirá que no es una manzana, porque sus ejemplos de entrenamiento estaban incompletos.",
                            question = "¿Qué le ocurre a un modelo de Inteligencia Artificial si lo entrenamos con datos poco variados o sesgados?",
                            options = listOf(
                                "Sufre de sesgo o sobreajuste: falla al enfrentarse a casos reales diversos que no estaban representados en sus datos de entrenamiento.",
                                "Se vuelve infalible mágicamente sin importar los datos que reciba.",
                                "Aumenta la velocidad de la batería del dispositivo.",
                                "Aprende todos los idiomas del mundo sin haberlos visto."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El modelo solo conoce el mundo a través de los ejemplos con los que fue entrenado.\nPaso 2: Si los ejemplos están sesgados (solo manzanas rojas), su regla inducida será incompleta.\nConclusión: Datos diversos y de calidad son la base de una IA justa y precisa."
                        ),
                        InductiveExerciseItem(
                            id = "ai_ex_${ts}_4",
                            conceptTitle = "4. Modelos Generativos y Atención al Contexto",
                            inductiveTeachingBefore = "Lee estas dos frases: 'Me senté en el banco del parque' y 'Deposité dinero en el banco'. La palabra 'banco' se escribe idéntico, pero tú sabes qué significa en cada frase porque miras las palabras vecinas ('parque' vs. 'dinero').",
                            question = "Las arquitecturas modernas de IA (Transformers) usan un mecanismo llamado 'Atención'. ¿Para qué les sirve?",
                            options = listOf(
                                "Para relacionar cada palabra con todo el contexto de la frase y comprender su significado exacto antes de generar la respuesta.",
                                "Para contar únicamente cuántas letras vocales tiene un texto sin leer el sentido.",
                                "Para traducir palabra por palabra de forma aislada ignorando la oración.",
                                "Para apagar la pantalla cuando el usuario no escribe."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Una palabra aislada ('banco') es ambigua.\nPaso 2: El mecanismo de Atención conecta las palabras relevantes entre sí dentro del párrafo.\nConclusión: Gracias a esa atención contextual, los modelos de lenguaje comprenden matices y redactan con coherencia."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito cómo aprende una Inteligencia Artificial y en qué se diferencia de un programa tradicional.",
                        guidingHint = "Estructura AISO: 1) Concepto (aprender de ejemplos en lugar de reglas fijas), 2) Ejemplo concreto (el niño reconociendo perros o el jugador ajustando su tiro libre), 3) Aplicación.",
                        keyConcepts = listOf("Patrones de ejemplos", "Ajuste de pesos", "Redes neuronales", "Contexto"),
                        modelSimpleAnswer = "Un programa clásico solo sigue reglas fijas escritas por un humano, mientras que la Inteligencia Artificial aprende observando miles de ejemplos, como un niño que aprende a reconocer perros en el parque. Con cada intento, su red neuronal corrige sus errores igual que un deportista afinando su puntería."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("estoic") || lower.contains("filosof") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Filosofía Estoica listo! Observa situaciones cotidianas de estrés y deduce las reglas de serenidad de Marco Aurelio, Séneca y Epicteto.",
                    hookObservation = "Dos viajeros pierden el mismo vuelo por una tormenta de nieve. El primero grita en el mostrador, se sube la presión arterial y arruina su día; el avión sigue sin despegar. El segundo acepta que el clima no depende de él, abre su libro, reprograma su boleto con calma y aprovecha la tarde. El evento externo fue idéntico; la experiencia interior fue opuesta.",
                    generalInductiveLesson = "Los filósofos estoicos observaron que el sufrimiento emocional rara vez proviene del hecho externo en sí, sino de intentar controlar lo que no depende de nosotros y de nuestros juicios impulsivos sobre lo que ocurre.\n\nAl separar con precisión quirúrgica lo que está bajo nuestro control (nuestras decisiones, palabras y actitud) de lo que no lo está (el clima, el pasado, la opinión ajena), recuperamos toda nuestra energía para actuar con serenidad y eficacia.",
                    corePrinciples = listOf(
                        "Dicotomía del Control (Epicteto): Enfoca el 100% de tu energía en tus acciones y actitud; suelta la ansiedad por lo que escapa a tu voluntad.",
                        "El Juicio crea la Perturbación (Marco Aurelio): No nos alteran las cosas que pasan, sino la interpretación catastrófica que hacemos de ellas.",
                        "Amor Fati y Obstáculo como Camino: Transforma cada dificultad inevitable en combustible para entrenar tu carácter y habilidad."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "sto_ex_${ts}_1",
                            conceptTitle = "1. La Dicotomía del Control",
                            inductiveTeachingBefore = "Piensa en un arquero olímpico: él puede entrenar todos los días, cuidar su arco, respirar con calma y apuntar con máxima precisión. Pero una vez que la flecha sale disparada del arco, una ráfaga de viento repentina puede mover el blanco.",
                            question = "Según la metáfora estoica del arquero, ¿dónde debe poner su autoestima y su atención una persona sabia?",
                            options = listOf(
                                "En la excelencia de su preparación y en cómo lanza la flecha (lo que controla), aceptando con serenidad las ráfagas externas.",
                                "En angustiarse por el viento y enfurecerse si el clima cambia.",
                                "En dejar de entrenar porque el viento no se puede controlar.",
                                "En culpar a los demás cuando algo sale imprevisto."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El arquero domina su preparación y su disparo, pero no el viento.\nPaso 2: Sufrir por el viento desperdicia energía y empeora el próximo tiro.\nConclusión: La Dicotomía del Control nos enseña a dar el máximo en nuestras acciones y mantener paz mental ante el resultado externo."
                        ),
                        InductiveExerciseItem(
                            id = "sto_ex_${ts}_2",
                            conceptTitle = "2. El Espacio entre Estímulo y Respuesta",
                            inductiveTeachingBefore = "Si alguien te lanza una bolsa de basura a los pies en la calle, tú no abres la bolsa ni te guardas la basura en los bolsillos: simplemente la dejas en el suelo y sigues caminando.",
                            question = "Cuando alguien lanza un comentario injusto o agresivo en una reunión, ¿qué deduce Epicteto usando esa misma lógica?",
                            options = listOf(
                                "Que la ofensa solo te daña si tu mente decide 'recogerla' y validarla; puedes elegir responder con calma racional en vez de reaccionar con ira.",
                                "Que estás obligado a perder el control y gritar más fuerte.",
                                "Que las opiniones ajenas determinan tu valor como persona.",
                                "Que nunca debes hablar en público para evitar críticas."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El comentario externo es como la bolsa que cae al suelo.\nPaso 2: Tu juicio interior decide si lo conviertes en ira o si mantienes tu centro.\nConclusión: Entre el estímulo y tu respuesta existe tu libertad de elegir con templanza."
                        ),
                        InductiveExerciseItem(
                            id = "sto_ex_${ts}_3",
                            conceptTitle = "3. Premeditatio Malorum (Visualización Preventiva)",
                            inductiveTeachingBefore = "Los capitanes de barco hacen simulacros de tormenta cuando el mar está tranquilo y soleado. Así, si meses después llega una tormenta real en alta mar, la tripulación no entra en pánico porque ya sabe exactamente qué maniobra ejecutar.",
                            question = "Los estoicos practicaban imaginar con serenidad posibles contratiempos antes de una presentación o proyecto importante. ¿Cuál es el beneficio de este ejercicio?",
                            options = listOf(
                                "Quitarle el factor sorpresa al imprevisto, reducir la ansiedad y tener planes de respuesta serenos listos de antemano.",
                                "Volverse pesimista y abandonar todos los proyectos antes de empezar.",
                                "Atraer mala suerte por pensar en soluciones técnicas.",
                                "Ignorar los riesgos reales y confiar solo en la improvisación."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El pánico nace de enfrentarse a un fallo para el que no nos preparamos.\nPaso 2: Ensayar mentalmente la solución en calma desactiva el miedo escénico.\nConclusión: La visualización preventiva fortalece tu seguridad en el escenario y en la vida."
                        ),
                        InductiveExerciseItem(
                            id = "sto_ex_${ts}_4",
                            conceptTitle = "4. El Obstáculo es el Camino",
                            inductiveTeachingBefore = "Observa una hoguera pequeña: si sopla un viento débil se apaga, pero cuando la hoguera es fuerte, el viento que intenta apagarla en realidad aviva las llamas y usa cualquier rama que caiga encima como nueva leña para arder más alto.",
                            question = "Marco Aurelio usó esta observación del fuego en sus 'Meditaciones'. ¿Cómo aplica un líder u orador este principio ante una dificultad?",
                            options = listOf(
                                "Usa el propio problema o pregunta difícil como materia prima para demostrar empatía, claridad y carácter.",
                                "Se rinde inmediatamente al primer contratiempo técnico.",
                                "Esconde los problemas y finge que no existen.",
                                "Espera a que el mundo entero no tenga ningún obstáculo para actuar."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El fuego fuerte transforma lo que cae encima en combustible y luz.\nPaso 2: Un obstáculo en tu camino te obliga a desarrollar una virtud (paciencia, creatividad, firmeza).\nConclusión: Lo que estorba la acción impulsa la acción; el obstáculo se convierte en el camino."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito cómo funciona la Dicotomía del Control estoica y cómo usarla para no perder la calma ante un imprevisto.",
                        guidingHint = "Estructura AISO: 1) Concepto (dividir lo que depende de ti de lo que no), 2) Ejemplo concreto (el arquero y el viento o el vuelo retrasado), 3) Aplicación hoy.",
                        keyConcepts = listOf("Lo que controlo", "Actitud y decisión", "Soltar lo externo", "Serenidad"),
                        modelSimpleAnswer = "El estoicismo enseña a dividir todo en dos cajas: lo que depende de nosotros, como nuestra preparación y actitud, y lo que no depende de nosotros, como el clima o la reacción ajena. Igual que un arquero que apunta con excelencia pero no se angustia por el viento, cuando enfocamos nuestra energía solo en lo que sí controlamos, ganamos paz y eficacia."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("adn") || lower.contains("genética") || lower.contains("genetica") || lower.contains("biolog") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de ADN y Genética listo! Observa cómo se transmite la información de la vida paso a paso.",
                    hookObservation = "Con solo 4 letras químicas (A, T, C, G), una sola célula microscópica guarda el manual completo para construir un árbol gigante, un delfín o un ser humano con 37 billones de células coordinadas.",
                    generalInductiveLesson = "Piensa en el ADN como la biblioteca central de planos de una ciudad. Cada libro de esa biblioteca tiene recetas específicas llamadas 'genes'.\n\nPara no dañar el plano original guardado en el núcleo de la célula, la célula saca una fotocopia temporal llamada ARN mensajero, que viaja a las fábricas celulares (ribosomas) para ensamblar las proteínas que forman tus músculos, ojos y defensas.",
                    corePrinciples = listOf(
                        "Código de 4 Bases (A-T y C-G): La doble hélice del ADN almacena instrucciones combinando pares complementarios exactos.",
                        "De Gen a Proteína (ADN → ARN → Proteína): Un gen es la receta para fabricar una proteína específica que cumple una función vital.",
                        "Herencia y Variación: Heredamos la mitad del ADN de cada progenitor, y pequeñas variaciones crean la diversidad biológica."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "dna_ex_${ts}_1",
                            conceptTitle = "1. El Alfabeto del ADN y Pares Complementarios",
                            inductiveTeachingBefore = "Imagina una cremallera donde cada diente del lado izquierdo solo encaja con una pareja exacta del lado derecho: la pieza 'A' siempre se une con la 'T', y la pieza 'C' siempre se une con la 'G'. Gracias a eso, si tienes solo la mitad izquierda de la cremallera, puedes reconstruir la mitad derecha sin equivocarte.",
                            question = "Si una hebra del ADN tiene la secuencia A - T - C - G, ¿por qué la célula puede duplicar su ADN con tanta exactitud antes de dividirse?",
                            options = listOf(
                                "Porque cada base solo encaja con su complementaria (A con T, C con G), sirviendo cada hebra como molde exacto para copiar la otra.",
                                "Porque las bases se unen al azar sin ningún orden químico.",
                                "Porque las células no copian su ADN al reproducirse.",
                                "Porque el ADN solo tiene una letra repetida."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: A solo empareja con T, y C solo con G.\nPaso 2: Al abrirse la doble hélice como una cremallera, cada lado dicta exactamente qué pieza va enfrente.\nConclusión: Esa complementariedad permite replicar el código genético con altísima fidelidad."
                        ),
                        InductiveExerciseItem(
                            id = "dna_ex_${ts}_2",
                            conceptTitle = "2. El Rol del ARN Mensajero",
                            inductiveTeachingBefore = "En un restaurante famoso, el libro original con las recetas secretas del abuelo está guardado bajo llave en una caja fuerte para que no se manche de salsa en la cocina. Cuando un cocinero necesita preparar un plato, copia una sola receta en una nota de papel y la lleva a la estufa.",
                            question = "En la célula, el ADN es el libro original en el núcleo y la cocina es el ribosoma. ¿Qué papel cumple la 'nota de papel' que lleva la receta?",
                            options = listOf(
                                "Es el ARN mensajero (ARNm): transcribe la instrucción de un gen del ADN y la lleva al ribosoma para fabricar la proteína.",
                                "Es una grasa que destruye el núcleo celular.",
                                "Es el oxígeno que entra por los pulmones.",
                                "Es un hueso microscópico dentro de la sangre."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El ADN original debe permanecer protegido dentro del núcleo.\nPaso 2: La célula transcribe el gen necesario en una copia portátil (ARN mensajero).\nConclusión: El ARNm lleva el mensaje hasta el ribosoma para ensamblar la proteína."
                        ),
                        InductiveExerciseItem(
                            id = "dna_ex_${ts}_3",
                            conceptTitle = "3. ¿Qué es realmente un Gen?",
                            inductiveTeachingBefore = "Si el ADN completo es un manual de 20,000 páginas para construir una casa, el capítulo de la página 45 explica exclusivamente cómo fabricar los ladrillos de las paredes, y el de la página 90 explica cómo fabricar el cristal de las ventanas.",
                            question = "Siguiendo esta analogía del manual de construcción, ¿qué es un 'gen' dentro de la larga cadena del ADN?",
                            options = listOf(
                                "Un segmento específico de ADN que contiene la instrucción exacta para fabricar una proteína o función concreta del organismo.",
                                "Una célula entera que flota fuera del cuerpo.",
                                "Un virus externo que entra por la piel.",
                                "El nombre de todos los órganos del sistema digestivo."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El ADN completo es toda la cadena del genoma.\nPaso 2: Cada tramo con una receta funcional específica (por ejemplo, producir insulina o colágeno) es un gen.\nConclusión: Los genes son las unidades funcionales de información hereditaria."
                        ),
                        InductiveExerciseItem(
                            id = "dna_ex_${ts}_4",
                            conceptTitle = "4. Epigenética: Interruptores del ADN",
                            inductiveTeachingBefore = "Una neurona de tu cerebro y una célula de tu piel tienen exactamente el mismo libro de ADN con las mismas 20,000 recetas. Sin embargo, la neurona transmite impulsos eléctricos y la piel te protege del sol, porque cada una solo 'enciende' las páginas que necesita para su trabajo.",
                            question = "¿Cómo logra el cuerpo que células con el mismo ADN cumplan funciones tan distintas y respondan a hábitos como el ejercicio o la nutrición?",
                            options = listOf(
                                "Mediante la expresión génica y la epigenética: mecanismos que activan o silencian ciertos genes como interruptores sin cambiar las letras del ADN.",
                                "Cambiando por completo las letras del ADN cada mañana.",
                                "Eliminando el ADN de las células de la piel.",
                                "Haciendo que solo el cerebro tenga genes."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Todas las células comparten el mismo código base.\nPaso 2: Marcas químicas (epigenética) actúan como interruptores de luz que encienden unos genes y apagan otros.\nConclusión: Por eso el estilo de vida influye en cómo se expresa nuestra genética."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito qué es el ADN, qué es un gen y cómo la célula usa el ARN para fabricar proteínas.",
                        guidingHint = "Estructura AISO: 1) Concepto (manual de instrucciones de la vida), 2) Ejemplo concreto (el libro de recetas en la caja fuerte y la nota de papel del cocinero), 3) Aplicación.",
                        keyConcepts = listOf("Manual de recetas", "Gen", "ARN mensajero", "Proteínas"),
                        modelSimpleAnswer = "El ADN es la biblioteca maestra con las instrucciones para construir y mantener nuestro cuerpo. Cada receta individual dentro de ese libro es un gen. Para no dañar el libro original en el núcleo, la célula copia la receta en una nota llamada ARN mensajero y la envía a fabricar las proteínas que forman nuestros tejidos."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("astronom") || lower.contains("agujero") || lower.contains("espacio") || lower.contains("universo") -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Paquete de Astronomía y Agujeros Negros listo! Observa cómo se curvan el espacio y el tiempo en el cosmos.",
                    hookObservation = "Si estiras una sábana elástica y colocas una bola de boliche muy pesada en el centro, la sábana se hunde formando un embudo. Si ahora lanzas una canica cerca, la canica gira alrededor de ese hundimiento. Einstein descubrió que la gravedad no es una cuerda invisible, ¡sino la curvatura del propio tejido del espacio-tiempo!",
                    generalInductiveLesson = "Cuanto más masa se concentra en un volumen más pequeño, más profundo es ese embudo en el espacio-tiempo y mayor velocidad se necesita para escapar de él.\n\nCuando una estrella gigante colapsa al final de su vida y concentra toda su masa en un punto diminuto, curva el espacio-tiempo tan profundamente que ni siquiera la luz (lo más rápido del universo) tiene velocidad suficiente para salir. A esa región la llamamos Agujero Negro.",
                    corePrinciples = listOf(
                        "Gravedad como Curvatura del Espacio-Tiempo: La masa y la energía curvan el tejido espacial y dilatan el paso del tiempo.",
                        "Velocidad de Escape y Horizonte de Sucesos: Un agujero negro se forma cuando la velocidad necesaria para escapar supera la velocidad de la luz.",
                        "Dilatación Temporal Gravitatoria: Cuanto más cerca estás de un campo gravitatorio extremo, más lento transcurre el tiempo respecto a un observador lejano."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "ast_ex_${ts}_1",
                            conceptTitle = "1. Velocidad de Escape y Nacimiento del Agujero Negro",
                            inductiveTeachingBefore = "En la Tierra, si lanzas una piedra hacia arriba cae de vuelta, pero si lanzas un cohete a más de 11 km por segundo (velocidad de escape terrestre), vence la gravedad y sale al espacio. Si comprimieras toda la masa de la Tierra al tamaño de una canica, su gravedad en la superficie sería tan intensa que para escapar necesitarías superar los 300,000 km/s (la velocidad de la luz).",
                            question = "Dado que nada en el universo puede viajar más rápido que la luz, ¿qué ocurre cuando una estrella colapsa hasta que su velocidad de escape supera a la luz?",
                            options = listOf(
                                "Se convierte en un agujero negro: ni siquiera los rayos de luz pueden escapar de su atracción gravitatoria, por lo que se ve oscuro.",
                                "Se convierte en un planeta de hielo frío sin gravedad.",
                                "Empieza a emitir más luz azul que todas las galaxias juntas desde su interior.",
                                "Pierde toda su masa y desaparece sin dejar gravedad."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: A mayor densidad de masa en menor radio, mayor velocidad de escape.\nPaso 2: Cuando esa velocidad supera los 300,000 km/s, la luz queda atrapada.\nConclusión: Esa concentración extrema de masa crea un agujero negro."
                        ),
                        InductiveExerciseItem(
                            id = "ast_ex_${ts}_2",
                            conceptTitle = "2. El Horizonte de Sucesos",
                            inductiveTeachingBefore = "Imagina un río que fluye hacia una gran catarata. A 2 kilómetros de la caída el agua va despacio y un nadador puede remar río arriba y volver a la orilla. Pero a 10 metros del borde la corriente ya es más rápida de lo que cualquier nadador puede remar: una vez que cruza esa línea, es imposible regresar.",
                            question = "En un agujero negro, ¿cómo llaman los astrofísicos a esa frontera de no retorno alrededor del centro?",
                            options = listOf(
                                "El Horizonte de Sucesos: el límite esférico a partir del cual ni la materia ni la luz pueden volver a salir hacia el exterior.",
                                "La atmósfera estratosférica del planeta.",
                                "El cinturón de asteroides de Júpiter.",
                                "La corona solar externa."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Antes de la frontera, la luz o una nave rápida aún pueden escapar.\nPaso 2: Al cruzar la línea donde la gravedad exige más que la velocidad de la luz, ningún suceso interior puede escapar.\nConclusión: Esa frontera es el Horizonte de Sucesos."
                        ),
                        InductiveExerciseItem(
                            id = "ast_ex_${ts}_3",
                            conceptTitle = "3. Cómo Detectamos algo que No Emite Luz",
                            inductiveTeachingBefore = "En un día de otoño no puedes ver el viento porque el aire es transparente. Sin embargo, sabes con total certeza dónde hay un remolino de viento porque ves las hojas de los árboles girando a gran velocidad a su alrededor.",
                            question = "Si un agujero negro no deja escapar luz de su interior, ¿cómo logran los astrónomos detectarlos y fotografiar su sombra?",
                            options = listOf(
                                "Observando cómo su enorme gravedad hace orbitar estrellas vecinas y calienta el disco de gas brillante (disco de acreción) que gira a su alrededor.",
                                "Iluminándolos con una linterna desde la Tierra.",
                                "Porque los agujeros negros no tienen gravedad fuera de su centro.",
                                "Solo mediante suposiciones sin ninguna observación telescópica."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Aunque el centro sea invisible como el viento, su gravedad actúa sobre el entorno.\nPaso 2: El gas que cae gira tan rápido que brilla intensamente antes de cruzar el horizonte.\nConclusión: Así detectamos agujeros negros por las órbitas estelares y su disco de acreción."
                        ),
                        InductiveExerciseItem(
                            id = "ast_ex_${ts}_4",
                            conceptTitle = "4. Dilatación del Tiempo cerca de Gravedad Extrema",
                            inductiveTeachingBefore = "Los satélites GPS que orbitan lejos de la superficie terrestre experimentan un poco menos de gravedad que nosotros en el suelo, y sus relojes atómicos adelantan 38 microsegundos cada día respecto a los relojes en la Tierra; si los ingenieros no corrigieran esa diferencia de la Relatividad de Einstein, el GPS de tu móvil fallaría por kilómetros.",
                            question = "Si ya en la Tierra la gravedad hace que los relojes vayan un poco más despacio que en órbita, ¿qué ocurre con el tiempo para un astronauta que se acerca al borde de un agujero negro?",
                            options = listOf(
                                "El tiempo del astronauta transcurre muchísimo más lento en comparación con un observador que lo mira desde lejos (dilatación temporal gravitatoria).",
                                "El tiempo desaparece en todo el universo al mismo tiempo.",
                                "Sus relojes van infinitamente más rápido que lejos de la gravedad.",
                                "La gravedad no tiene ninguna relación con el tiempo."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Los satélites GPS comprueban a diario que a mayor gravedad, más lento corre el reloj.\nPaso 2: Cerca de un agujero negro la curvatura gravitatoria es extrema.\nConclusión: Una hora cerca del horizonte de sucesos puede equivaler a años para quien espera lejos."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito qué es un Agujero Negro, qué es el Horizonte de Sucesos y por qué curva el tiempo.",
                        guidingHint = "Estructura AISO: 1) Concepto (masa extrema que curva el espacio-tiempo), 2) Ejemplo concreto (la bola de boliche en la sábana elástica o la corriente antes de la catarata), 3) Aplicación.",
                        keyConcepts = listOf("Curvatura espacio-tiempo", "Velocidad de la luz", "Horizonte de sucesos", "Dilatación del tiempo"),
                        modelSimpleAnswer = "Un agujero negro nace cuando muchísima masa se concentra en un espacio pequeño, hundiendo el tejido del espacio-tiempo como una bola de boliche pesada sobre una sábana elástica. Su gravedad es tan intensa que al cruzar una frontera llamada horizonte de sucesos, como la corriente justo antes de una catarata, ni siquiera la luz puede escapar y el tiempo transcurre mucho más despacio."
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                InductiveTopicLesson(
                    topic = cleanTopic,
                    depthLevel = depth,
                    tutorWelcome = "¡Vamos a dominar «$cleanTopic» con aprendizaje inductivo! Observa cada caso concreto primero y deduce la respuesta paso a paso.",
                    hookObservation = "Para comprender de verdad «$cleanTopic», no empecemos memorizando definiciones abstractas. Observa cómo en la práctica todo fenómeno de «$cleanTopic» sigue un patrón de causa, mecanismo y efecto observable.",
                    generalInductiveLesson = "Cuando analizamos casos reales de «$cleanTopic», descubrimos que detrás de los detalles superficiales siempre operan tres pilares: qué causa inicia el proceso, qué mecanismo transforma los elementos y qué resultado predecible se obtiene.\n\nAl entrenar tu mente para observar primero el ejemplo particular y luego extraer la regla general, dominas «$cleanTopic» de forma profunda y eres capaz de explicarlo con claridad usando el Método AISO.",
                    corePrinciples = listOf(
                        "Observación de Casos Reales: Todo principio de $cleanTopic se comprende mejor partiendo de un ejemplo concreto y medible.",
                        "Conexión Causa-Mecanismo-Efecto: Identificar por qué ocurre un cambio en $cleanTopic permite predecir resultados en nuevos escenarios.",
                        "Claridad AISO: Si puedes explicar $cleanTopic con un ejemplo cotidiano y una aplicación práctica, lo has dominado de verdad."
                    ),
                    exercises = listOf(
                        InductiveExerciseItem(
                            id = "gen_ex_${ts}_1",
                            conceptTitle = "1. De la Observación Particular a la Regla de $cleanTopic",
                            inductiveTeachingBefore = "Imagina que ves tres casos distintos de «$cleanTopic» y en los tres notas que siempre que se aplica la causa A bajo las condiciones correctas, se produce el resultado B. En lugar de memorizar un párrafo de memoria, tu mente acaba de descubrir un patrón constante.",
                            question = "¿Cuál es la ventaja del razonamiento inductivo al estudiar «$cleanTopic»?",
                            options = listOf(
                                "Partir de ejemplos y casos reales observables para deducir por comprensión propia la ley o principio general de $cleanTopic.",
                                "Memorizar palabras técnicas sin entender qué significan en la realidad.",
                                "Ignorar los ejemplos prácticos y repetir textos sin analizarlos.",
                                "Suponer conclusiones sin observar ningún caso previo."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Observar varios casos concretos revela el patrón común.\nPaso 2: De ese patrón se induce la regla general.\nConclusión: Así comprendes la lógica interna de «$cleanTopic» y nunca la olvidas."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ex_${ts}_2",
                            conceptTitle = "2. Identificación de Causa y Efecto en $cleanTopic",
                            inductiveTeachingBefore = "Piensa en un reloj mecánico: si solo miras cómo se mueven las agujas por fuera, parece magia; pero cuando abres la tapa y ves qué engranaje empuja al siguiente, entiendes cómo ajustar la hora en cualquier reloj.",
                            question = "Al analizar un problema práctico de «$cleanTopic», ¿qué nos permite resolver situaciones nuevas con rapidez?",
                            options = listOf(
                                "Comprender el mecanismo causal interno (qué factor impulsa a cuál) en lugar de copiar solo la apariencia superficial.",
                                "Copiar una única respuesta fija aunque cambien todas las condiciones.",
                                "Evitar hacernos preguntas sobre cómo funciona el proceso.",
                                "Cambiar variables al azar sin observar el resultado."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Ver solo la superficie te limita a un único caso.\nPaso 2: Entender el mecanismo interno (los engranajes de «$cleanTopic») te da criterio propio.\nConclusión: Quien comprende la causa domina cualquier variación del problema."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ex_${ts}_3",
                            conceptTitle = "3. Claridad con Analogías (Método AISO)",
                            inductiveTeachingBefore = "Cuando un experto intenta explicar un concepto nuevo usando 10 tecnicismos desconocidos, el oyente se desconecta. Pero cuando conecta el concepto nuevo de «$cleanTopic» con algo que el oyente ya vive todos los días ('Es como cuando...'), la comprensión es instantánea.",
                            question = "Según el Método AISO, ¿cuál es el puente más rápido para conectar una idea técnica de «$cleanTopic» con la mente de otra persona?",
                            options = listOf(
                                "Una analogía o ejemplo concreto que vincule el principio abstracto con una experiencia cotidiana familiar.",
                                "Usar la mayor cantidad posible de jerga complicada.",
                                "Hablar sin pausas ni estructura durante diez minutos.",
                                "Omitir cualquier ejemplo de la vida real."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: El cerebro comprende lo nuevo apoyándose en lo que ya conoce.\nPaso 2: La analogía traduce la abstracción en una imagen mental clara.\nConclusión: Un buen ejemplo concreto vale más que diez definiciones teóricas."
                        ),
                        InductiveExerciseItem(
                            id = "gen_ex_${ts}_4",
                            conceptTitle = "4. Verificación Práctica del Conocimiento",
                            inductiveTeachingBefore = "Puedes leer diez libros sobre cómo nadar o cómo hablar en público, pero solo descubres qué parte entendiste bien y qué parte necesitas reforzar cuando entras al agua o explicas el tema en voz alta con tus propias palabras.",
                            question = "¿Cómo comprobamos en el Reto AISO que realmente hemos dominado «$cleanTopic»?",
                            options = listOf(
                                "Explicando su idea central, un ejemplo concreto y su aplicación práctica con nuestras propias palabras de forma sencilla.",
                                "Leyendo en silencio el título una sola vez sin practicar.",
                                "Repitiendo definiciones de memoria sin saber dar un ejemplo.",
                                "Evitando responder preguntas prácticas sobre el tema."
                            ),
                            correctIndex = 0,
                            explanation = "Paso 1: Explicar con tus propias palabras revela de inmediato si hay huecos de comprensión.\nPaso 2: Dar un ejemplo y una aplicación demuestra dominio real.\nConclusión: Ese es el corazón del Reto AISO."
                        )
                    ),
                    feynmanChallenge = FeynmanVoiceChallenge(
                        promptQuestion = "Reto AISO: Explica con tu voz o por escrito la idea central de «$cleanTopic» usando un ejemplo cotidiano y una aplicación práctica.",
                        guidingHint = "Estructura AISO: 1) Concepto en 1 frase clara, 2) Ejemplo concreto («Es como cuando...»), 3) Para qué sirve en la práctica.",
                        keyConcepts = listOf("Idea central", "Ejemplo concreto", "Causa y efecto", "Aplicación práctica"),
                        modelSimpleAnswer = "La clave de $cleanTopic consiste en comprender cómo se conectan sus causas con sus resultados en la realidad. Es como observar los engranajes internos de un reloj en vez de mirar solo las agujas: cuando entiendes el mecanismo con un ejemplo sencillo, puedes aplicarlo para resolver problemas reales."
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
