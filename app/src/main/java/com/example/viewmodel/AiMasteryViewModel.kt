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

private const val TAG = "AiMasteryViewModel"

data class AiStudioExercise(
    val id: String,
    val skillTitle: String,
    val inductiveHint: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class AiPitchChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelPitchAnswer: String
)

data class AiPersonalizedCourse(
    val customTitle: String,
    val userRole: String,
    val userGoal: String,
    val experienceLevel: String,
    val powerOfAiStudioLesson: String,
    val stepByStepBlueprint: List<String>,
    val masterPromptTemplate: String,
    val exercises: List<AiStudioExercise>,
    val pitchChallenge: AiPitchChallenge,
    val isFromCloudAi: Boolean = true
)

data class AiMentorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class AiPitchEvaluation(
    val spokenText: String,
    val clarityScorePercent: Int,
    val matchedConcepts: List<Pair<String, Boolean>>,
    val missingConceptsNote: String,
    val aiFeedback: String
)

class AiMasteryViewModel : ViewModel() {

    val suggestedRoles = listOf(
        "💼 Emprendedor / Dueño de Negocio",
        "🎓 Estudiante / Docente",
        "🎤 Orador / Creador de Contenido",
        "💻 Profesional / Consultor",
        "🏥 Salud / Bienestar / Servicios",
        "🎨 Diseñador / Creativo"
    )

    val suggestedGoals = listOf(
        "📱 Crear una App Android completa para mis clientes o alumnos",
        "🌐 Crear un Sitio Web interactivo o plataforma digital",
        "🤖 Crear un asistente con voz, cámara y lectura de PDFs",
        "📈 Automatizar ventas, presupuestos y atención al cliente",
        "📚 Crear una academia interactiva con ejercicios de IA"
    )

    val experienceLevels = listOf(
        "Principiante (Desde Cero)",
        "Creador (Uso prompts básicos)",
        "Constructor (Quiero lanzar apps completas)"
    )

    val quickArchitectQuestions = listOf(
        "✨ ¿Cómo escribo el primer prompt perfecto para mi app en AI Studio?",
        "📱 ¿Qué diferencia hay entre crear una App Android y una Web en AI Studio?",
        "🎙️ ¿Cómo le agrego voz, cámara o análisis de PDFs a mi proyecto?",
        "🚀 ¿Cómo paso de un prototipo en AI Studio a publicarlo para usuarios reales?"
    )

    private val _userRole = MutableStateFlow("Emprendedor / Dueño de Negocio")
    val userRole: StateFlow<String> = _userRole.asStateFlow()

    private val _userGoal = MutableStateFlow("Crear una App Android completa para mis clientes o alumnos")
    val userGoal: StateFlow<String> = _userGoal.asStateFlow()

    private val _selectedLevel = MutableStateFlow("Principiante (Desde Cero)")
    val selectedLevel: StateFlow<String> = _selectedLevel.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingMoreExercises = MutableStateFlow(false)
    val isGeneratingMoreExercises: StateFlow<Boolean> = _isGeneratingMoreExercises.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingPitch = MutableStateFlow(false)
    val isEvaluatingPitch: StateFlow<Boolean> = _isEvaluatingPitch.asStateFlow()

    private val _currentCourse = MutableStateFlow(
        buildAdaptiveOfflineAiCourse(
            role = "Emprendedor / Dueño de Negocio",
            goal = "Crear una App Android completa para mis clientes o alumnos",
            level = "Principiante (Desde Cero)",
            batchSeed = 0
        )
    )
    val currentCourse: StateFlow<AiPersonalizedCourse> = _currentCourse.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _mentorChatMessages = MutableStateFlow<List<AiMentorChatMessage>>(
        listOf(
            AiMentorChatMessage(
                id = "ai_mentor_welcome_0",
                isUser = false,
                text = "¡Bienvenido a «Aprende sobre IA»! Responde arriba a qué te dedicas y qué sueñas crear. Te enseñaré paso a paso cómo usar el poder de Google AI Studio para construir aplicaciones Android, sitios web y herramientas inteligentes usando lenguaje natural."
            )
        )
    )
    val mentorChatMessages: StateFlow<List<AiMentorChatMessage>> = _mentorChatMessages.asStateFlow()

    private val _pitchEvaluation = MutableStateFlow<AiPitchEvaluation?>(null)
    val pitchEvaluation: StateFlow<AiPitchEvaluation?> = _pitchEvaluation.asStateFlow()

    private var exerciseBatchCounter = 0

    private val aiCourseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "customTitle" to Schema.string("Título inspirador y personalizado de la clase según la profesión y meta del usuario"),
                "powerOfAiStudioLesson" to Schema.string("Enseñanza inductiva personalizada (2 a 3 párrafos) que explica el poder de Google AI Studio Build para crear apps Android, sitios web, herramientas con voz, cámara y bases de datos, conectada directamente con lo que hace el usuario y lo que quiere lograr"),
                "stepByStepBlueprint" to Schema.array(
                    items = Schema.string("Paso práctico concreto para construir su aplicación o sitio web en AI Studio"),
                    description = "Exactamente 3 pasos accionables desde el primer prompt hasta la app/web lista"
                ),
                "masterPromptTemplate" to Schema.string("Un Prompt Maestro completo y personalizado listo para copiar y pegar en AI Studio para que el usuario construya la app o sitio web que desea"),
                "exercises" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "skillTitle" to Schema.string("Habilidad de AI Studio o ingeniería de prompts evaluada en este reto"),
                            "inductiveHint" to Schema.string("Cápsula previa ('💡 Laboratorio AI Studio: Observa y Deduce') que muestra un principio real de creación de apps/webs con IA para que el usuario deduzca la respuesta correcta"),
                            "question" to Schema.string("Pregunta práctica aplicada al proyecto que el usuario quiere crear con IA"),
                            "options" to Schema.array(
                                items = Schema.string("Opción de respuesta"),
                                description = "Exactamente 4 opciones"
                            ),
                            "correctIndex" to Schema.integer("Índice entre 0 y 3 de la respuesta correcta"),
                            "explanation" to Schema.string("Explicación formativa de por qué esa práctica aprovecha al máximo el poder de AI Studio")
                        )
                    ),
                    description = "Lista de 4 ejercicios interactivos personalizados para el perfil del usuario"
                ),
                "pitchChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Reto de voz para que el usuario explique con sus palabras cómo funciona AI Studio y qué app o sitio web va a construir para su actividad"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su explicación oral"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Concepto clave de creación con IA / AI Studio"),
                            description = "4 conceptos clave que debería mencionar"
                        ),
                        "modelPitchAnswer" to Schema.string("Ejemplo de explicación clara y convincente de 3 oraciones")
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
                responseSchema = aiCourseSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.65f
                responseMimeType = "application/json"
                responseSchema = aiCourseSchema
            }
        )
    }

    private val architectTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.65f
            }
        )
    }

    fun updateUserRole(role: String) {
        _userRole.value = role.replace(Regex("^[💼🎓🎤💻🏥🎨]+\\s*"), "")
    }

    fun updateUserGoal(goal: String) {
        _userGoal.value = goal.replace(Regex("^[📱🌐🤖📈📚]+\\s*"), "")
    }

    fun selectExperienceLevel(level: String) {
        _selectedLevel.value = level
    }

    fun selectExerciseAnswer(exerciseId: String, optionIndex: Int) {
        if (_selectedAnswers.value.containsKey(exerciseId)) return
        _selectedAnswers.value = _selectedAnswers.value + (exerciseId to optionIndex)
    }

    fun resetExercises() {
        _selectedAnswers.value = emptyMap()
    }

    fun clearPitchEvaluation() {
        _pitchEvaluation.value = null
    }

    fun generatePersonalizedAiCourse() {
        val role = _userRole.value.trim().ifBlank { "Emprendedor / Profesional" }
        val goal = _userGoal.value.trim().ifBlank { "Crear una App o Sitio Web inteligente con AI Studio" }
        val level = _selectedLevel.value
        exerciseBatchCounter = 0

        _isLoading.value = true
        _selectedAnswers.value = emptyMap()
        _pitchEvaluation.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildAdaptiveOfflineAiCourse(role, goal, level, exerciseBatchCounter)
                    _currentCourse.value = offline
                    resetArchitectChat(offline)
                    return@launch
                }

                val prompt = buildAiMasteryPrompt(
                    role = role,
                    goal = goal,
                    level = level,
                    batchNumber = 1
                )
                val cloudCourse = requestCloudAiCourse(prompt, role, goal, level)
                if (cloudCourse != null) {
                    _currentCourse.value = cloudCourse
                    resetArchitectChat(cloudCourse)
                } else {
                    val offline = buildAdaptiveOfflineAiCourse(role, goal, level, exerciseBatchCounter)
                    _currentCourse.value = offline
                    resetArchitectChat(offline)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando curso personalizado de IA", e)
                    val offline = buildAdaptiveOfflineAiCourse(role, goal, level, exerciseBatchCounter)
                    _currentCourse.value = offline
                    resetArchitectChat(offline)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando curso de IA, usando guía personalizada local", e)
                val offline = buildAdaptiveOfflineAiCourse(role, goal, level, exerciseBatchCounter)
                _currentCourse.value = offline
                resetArchitectChat(offline)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreAiExercises() {
        if (_isGeneratingMoreExercises.value || _isLoading.value) return
        val current = _currentCourse.value
        _isGeneratingMoreExercises.value = true
        exerciseBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineMore = buildAdaptiveOfflineAiCourse(
                        role = current.userRole,
                        goal = current.userGoal,
                        level = current.experienceLevel,
                        batchSeed = exerciseBatchCounter
                    )
                    _currentCourse.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.exercises.joinToString(" | ") { it.question }
                val prompt = buildAiMasteryPrompt(
                    role = current.userRole,
                    goal = current.userGoal,
                    level = current.experienceLevel,
                    batchNumber = exerciseBatchCounter + 1,
                    avoidQuestions = previousQuestions
                )

                val newCourse = requestCloudAiCourse(
                    prompt = prompt,
                    role = current.userRole,
                    goal = current.userGoal,
                    level = current.experienceLevel
                )
                if (newCourse != null && newCourse.exercises.isNotEmpty()) {
                    _currentCourse.value = current.copy(exercises = newCourse.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    val offlineMore = buildAdaptiveOfflineAiCourse(
                        role = current.userRole,
                        goal = current.userGoal,
                        level = current.experienceLevel,
                        batchSeed = exerciseBatchCounter
                    )
                    _currentCourse.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineMore = buildAdaptiveOfflineAiCourse(
                        role = current.userRole,
                        goal = current.userGoal,
                        level = current.experienceLevel,
                        batchSeed = exerciseBatchCounter
                    )
                    _currentCourse.value = current.copy(exercises = offlineMore.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando más retos de AI Studio", e)
                val offlineMore = buildAdaptiveOfflineAiCourse(
                    role = current.userRole,
                    goal = current.userGoal,
                    level = current.experienceLevel,
                    batchSeed = exerciseBatchCounter
                )
                _currentCourse.value = current.copy(exercises = offlineMore.exercises)
                _selectedAnswers.value = emptyMap()
            } finally {
                _isGeneratingMoreExercises.value = false
            }
        }
    }

    fun sendArchitectChatMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[✨📱🎙️🚀]+\\s*"), "")
            .trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val current = _currentCourse.value
        val userMsg = AiMentorChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderMsg = AiMentorChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Diseñando solución con AI Studio..."
        )

        _mentorChatMessages.value = _mentorChatMessages.value + userMsg + placeholderMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres un Arquitecto Experto en Google AI Studio Build, desarrollo de Apps Android (Kotlin/Jetpack Compose), Sitios Web modernos y soluciones multimodales con Gemini.
                    Perfil del usuario:
                    - Lo que hace: "${current.userRole}"
                    - Lo que quiere lograr con IA: "${current.userGoal}"
                    - Nivel: "${current.experienceLevel}"

                    REGLAS DE ENSEÑANZA:
                    1. Explica de forma práctica, motivadora e inductiva cómo usar AI Studio para crear apps, sitios web, herramientas con voz, visión, documentos, YouTube y bases de datos.
                    2. Adapta cada ejemplo y prompt al perfil de "${current.userRole}" y su objetivo "${current.userGoal}".
                    3. Incluye siempre un consejo concreto o mini-prompt que el usuario pueda aplicar de inmediato.
                    4. Responde en español claro (máximo 170 palabras).
                """.trimIndent()

                val historyContents = _mentorChatMessages.value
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
                        _mentorChatMessages.value = _mentorChatMessages.value.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partialText) else msg
                        }
                    }
                )

                if (finalResponse.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalResponse)
                    _mentorChatMessages.value = _mentorChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = finalResponse) else msg
                    }
                } else {
                    val fallback = buildOfflineArchitectReply(current, cleanQuestion)
                    _mentorChatMessages.value = _mentorChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineArchitectReply(current, cleanQuestion)
                    _mentorChatMessages.value = _mentorChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en chat de Mentor AI Studio, usando respuesta local", e)
                val fallback = buildOfflineArchitectReply(current, cleanQuestion)
                _mentorChatMessages.value = _mentorChatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluateAiPitchSpeech(spokenTranscript: String) {
        val current = _currentCourse.value
        val challenge = current.pitchChallenge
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
            "¡Incluiste todos los conceptos clave de creación en AI Studio!"
        } else {
            "Conceptos sugeridos para potenciar tu Pitch: ${missingConcepts.joinToString(", ")}."
        }

        val initialFeedback = when {
            baseScore >= 85 -> "¡Excelente Pitch de Creador IA! Explicaste con total claridad cómo usarás AI Studio para transformar tu actividad como ${current.userRole}."
            baseScore >= 60 -> "¡Muy buena visión de proyecto! Tienes claro el objetivo; añade los conceptos pendientes para describir cómo interactuarán tus usuarios con la IA."
            else -> "¡Buen comienzo! Escucha el Pitch Modelo de referencia y vuelve a explicar qué problema resolverá tu app o sitio web y cómo lo construirás paso a paso."
        }

        _pitchEvaluation.value = AiPitchEvaluation(
            spokenText = spokenTranscript,
            clarityScorePercent = baseScore,
            matchedConcepts = conceptChecks,
            missingConceptsNote = missingNote,
            aiFeedback = initialFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingPitch.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un mentor de Google AI Studio evaluando el Pitch por voz (Método Feynman) de un usuario que se dedica a "${current.userRole}" y quiere "${current.userGoal}".
                    Reto planteado: "${challenge.promptQuestion}"
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Transcripción hablada del usuario: "$spokenTranscript"

                    Evalúa en español (máximo 70 palabras) con tono entusiasta y constructivo:
                    1. Qué tan clara y accionable es su idea de aplicación o sitio web con IA.
                    2. Una sugerencia práctica de función que puede pedirle a AI Studio en su próximo prompt para hacer su proyecto inolvidable.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    architectTextModel.generateContent(prompt)
                }
                val aiText = response.text?.trim().orEmpty()
                if (aiText.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiText)
                    _pitchEvaluation.value = _pitchEvaluation.value?.copy(
                        aiFeedback = aiText
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando Pitch de IA con Gemini", e)
            } finally {
                _isEvaluatingPitch.value = false
            }
        }
    }

    private fun resetArchitectChat(course: AiPersonalizedCourse) {
        _mentorChatMessages.value = listOf(
            AiMentorChatMessage(
                id = "ai_mentor_${System.currentTimeMillis()}",
                isUser = false,
                text = "🚀 He diseñado tu ruta personalizada: **«${course.customTitle}»** adaptada a tu perfil de **${course.userRole}** para lograr **«${course.userGoal}»**. En la pestaña «🚀 Tu Ruta IA» tienes tu Prompt Maestro listo para copiar, y en «🧠 Retos AI Studio» tienes 4 ejercicios inductivos. ¿Qué función te gustaría agregarle a tu app o web?"
            )
        )
    }

    private fun buildOfflineArchitectReply(course: AiPersonalizedCourse, question: String): String {
        val steps = course.stepByStepBlueprint.joinToString("\n") { "• $it" }
        return "Para responder a «$question» aplicado a tu perfil de **${course.userRole}** y tu meta de **${course.userGoal}**:\n\n" +
            "En **AI Studio Build**, tú eres el director de arquitectura y la IA escribe todo el código (Kotlin/Compose para Android o React/TypeScript para Web). Sigue esta ruta en 3 pasos:\n$steps\n\n" +
            "💡 **Tip Pro**: Copia el «Prompt Maestro Personalizado» de la primera pestaña y úsalo como punto de partida; luego pide mejoras incrementales una por una."
    }

    private fun buildAiMasteryPrompt(
        role: String,
        goal: String,
        level: String,
        batchNumber: Int,
        avoidQuestions: String = ""
    ): String {
        val avoidClause = if (avoidQuestions.isNotBlank()) {
            "\n- Es una nueva tanda de retos (Serie #$batchNumber). NO repitas estas preguntas previas: $avoidQuestions"
        } else ""

        return """
            Eres un Arquitecto Senior y Pedagogo experto en Google AI Studio Build (creación de aplicaciones Android nativas con Kotlin/Jetpack Compose, sitios web completos, integración multimodal con Gemini: voz, cámara, PDFs, YouTube, bases de datos y salida JSON estructurada).

            El usuario acaba de responder estas preguntas sobre su perfil:
            1. ¿A qué se dedica?: "$role"
            2. ¿Qué le gustaría hacer o crear con la IA?: "$goal"
            3. Nivel actual: "$level" (Serie #$batchNumber).

            INSTRUCCIONES PEDAGÓGICAS OBLIGATORIAS:
            1. PERSONALIZACIÓN 100%: Toda la enseñanza, la hoja de ruta de 3 pasos, el Prompt Maestro y los 4 ejercicios inductivos deben estar diseñados ESPECÍFICAMENTE para alguien que se dedica a "$role" y quiere "$goal".
            2. ENSEÑAR EL PODER DE AI STUDIO: Explica con claridad cómo en AI Studio cualquier persona puede pasar de una idea en lenguaje natural a una App Android instalable (APK/AAB) o un Sitio Web moderno iterando paso a paso ("Vibe Coding" con arquitectura profesional).
            3. PENSAMIENTO INDUCTIVO ANTES DE CADA EJERCICIO ("inductiveHint"):
               - Cada uno de los 4 ejercicios debe incluir primero una cápsula "💡 Laboratorio AI Studio: Observa y Deduce" con un caso práctico de diseño de prompts o arquitectura en AI Studio para que el usuario deduzca la respuesta correcta antes de contestar.$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "customTitle": "Título personalizado para el proyecto de $role",
              "powerOfAiStudioLesson": "Lección inductiva personalizada sobre cómo el poder de AI Studio le permite a un $role construir '$goal' sin barreras técnicas",
              "stepByStepBlueprint": [
                "Paso 1: Cómo estructurar la visión y primer prompt de su proyecto en AI Studio",
                "Paso 2: Cómo añadir funciones multimodales de Gemini (voz, cámara, archivos o JSON estructurado) para $goal",
                "Paso 3: Cómo iterar el diseño, probar en el emulador/vista previa y exportar o publicar su app/web"
              ],
              "masterPromptTemplate": "Actúa como un desarrollador senior en AI Studio. Necesito crear [descripción completa y detallada de la app o web para $role que logra $goal con módulos, diseño y funciones de IA]...",
              "exercises": [
                {
                  "skillTitle": "Habilidad 1 de AI Studio aplicada a $role",
                  "inductiveHint": "💡 Laboratorio AI Studio (Observa y Deduce): Observa la diferencia entre un prompt ambiguo y un prompt que especifica flujo de usuario, módulos y formato de respuesta...",
                  "question": "Cuando estés en AI Studio construyendo tu solución para '$goal', ¿cuál es la decisión más efectiva en esta situación?",
                  "options": ["Opción A", "Opción B", "Opción C", "Opción D"],
                  "correctIndex": 0,
                  "explanation": "Explicación clara de por qué esta estrategia aprovecha al máximo el motor de AI Studio."
                }
              ],
              "pitchChallenge": {
                "promptQuestion": "Explica con tu voz en 45 segundos qué aplicación o sitio web vas a crear con AI Studio para tu actividad como $role y cómo transformará tu trabajo.",
                "guidingHint": "Menciona a quién ayuda tu proyecto, qué función inteligente de IA tendrá y cómo la construirás paso a paso.",
                "keyConcepts": ["Prompt", "App", "Multimodal", "Iteración"],
                "modelPitchAnswer": "Explicación modelo de 3 oraciones en primera persona sobre su proyecto en AI Studio."
              }
            }
        """.trimIndent()
    }

    private suspend fun requestCloudAiCourse(
        prompt: String,
        role: String,
        goal: String,
        level: String
    ): AiPersonalizedCourse? {
        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(50_000L) {
                    model.generateContent(prompt)
                }
                val rawJson = response.text?.trim().orEmpty()
                if (rawJson.isNotBlank()) {
                    val parsed = parseAiCourseJsonOrNull(rawJson, role, goal, level)
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawJson)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado de Aprende sobre IA", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado de Aprende sobre IA, probando respaldo", e)
            }
        }

        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido siguiendo el esquema personalizado de AI Studio."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseAiCourseJsonOrNull(rawChatJson, role, goal, level)
                if (parsed != null && parsed.exercises.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para Aprende sobre IA", e)
        }

        return null
    }

    private fun parseAiCourseJsonOrNull(
        rawInput: String,
        role: String,
        goal: String,
        level: String
    ): AiPersonalizedCourse? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val customTitle = json.optString("customTitle").trim()
                .ifBlank { "AI Studio para $role: $goal" }
            val lesson = json.optString("powerOfAiStudioLesson").trim()
            val masterPrompt = json.optString("masterPromptTemplate").trim()

            val blueprintJson = json.optJSONArray("stepByStepBlueprint")
            val blueprint = mutableListOf<String>()
            if (blueprintJson != null) {
                for (i in 0 until blueprintJson.length()) {
                    val step = blueprintJson.optString(i).trim()
                    if (step.isNotBlank()) blueprint.add(step)
                }
            }

            val exercisesJson = json.optJSONArray("exercises")
            val exercises = mutableListOf<AiStudioExercise>()
            if (exercisesJson != null) {
                for (i in 0 until exercisesJson.length()) {
                    val item = exercisesJson.optJSONObject(i) ?: continue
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
                        val correctIdx = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        exercises.add(
                            AiStudioExercise(
                                id = "ai_ex_${System.currentTimeMillis()}_$i",
                                skillTitle = item.optString("skillTitle", "Principio AI Studio #${i + 1}").ifBlank { "Principio AI Studio #${i + 1}" },
                                inductiveHint = hint.ifBlank {
                                    "💡 Laboratorio AI Studio: Observa cómo dividir tu idea en flujo de usuario, procesamiento con Gemini y módulos visuales produce código limpio y funcional a la primera."
                                },
                                question = question,
                                options = opts,
                                correctIndex = correctIdx,
                                explanation = item.optString("explanation", "¡Excelente criterio de construcción con AI Studio!")
                            )
                        )
                    }
                }
            }

            if (exercises.isEmpty()) return null

            val adaptiveFallback = buildAdaptiveOfflineAiCourse(role, goal, level, exerciseBatchCounter)
            val pitchObj = json.optJSONObject("pitchChallenge")
            val pitchChallenge = if (pitchObj != null) {
                val conceptsJson = pitchObj.optJSONArray("keyConcepts")
                val concepts = mutableListOf<String>()
                if (conceptsJson != null) {
                    for (k in 0 until conceptsJson.length()) {
                        val c = conceptsJson.optString(k).trim()
                        if (c.isNotBlank()) concepts.add(c)
                    }
                }
                AiPitchChallenge(
                    promptQuestion = pitchObj.optString("promptQuestion").ifBlank { adaptiveFallback.pitchChallenge.promptQuestion },
                    guidingHint = pitchObj.optString("guidingHint").ifBlank { adaptiveFallback.pitchChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { adaptiveFallback.pitchChallenge.keyConcepts },
                    modelPitchAnswer = pitchObj.optString("modelPitchAnswer").ifBlank { adaptiveFallback.pitchChallenge.modelPitchAnswer }
                )
            } else {
                adaptiveFallback.pitchChallenge
            }

            AiPersonalizedCourse(
                customTitle = customTitle,
                userRole = role,
                userGoal = goal,
                experienceLevel = level,
                powerOfAiStudioLesson = lesson.ifBlank { adaptiveFallback.powerOfAiStudioLesson },
                stepByStepBlueprint = blueprint.ifEmpty { adaptiveFallback.stepByStepBlueprint },
                masterPromptTemplate = masterPrompt.ifBlank { adaptiveFallback.masterPromptTemplate },
                exercises = exercises,
                pitchChallenge = pitchChallenge,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de Aprende sobre IA", e)
            null
        }
    }

    /**
     * Motor personalizado local que adapta la lección de AI Studio, el Prompt Maestro y los 4 ejercicios
     * al rol exacto del usuario y a lo que desea crear con la IA.
     */
    private fun buildAdaptiveOfflineAiCourse(
        role: String,
        goal: String,
        level: String,
        batchSeed: Int
    ): AiPersonalizedCourse {
        val cleanRole = role.trim().ifBlank { "Emprendedor / Profesional" }
        val cleanGoal = goal.trim().ifBlank { "Crear una App o Sitio Web con IA" }
        val ts = System.currentTimeMillis() + batchSeed

        return AiPersonalizedCourse(
            customTitle = "🚀 Poder de AI Studio para $cleanRole: $cleanGoal",
            userRole = cleanRole,
            userGoal = cleanGoal,
            experienceLevel = level,
            powerOfAiStudioLesson = "Hasta hace muy poco, si trabajabas como **$cleanRole** y tenías la idea de **«$cleanGoal»**, necesitabas contratar un equipo de programadores durante meses o aprender miles de líneas de código. Piensa en la diferencia entre construir un edificio colocando ladrillo por ladrillo a mano frente a ser el Arquitecto Director que describe los planos y cuenta con un motor robótico que levanta la estructura en minutos.\n\n" +
                "Eso es exactamente **Google AI Studio Build**: un entorno de creación donde describes en español claro qué pantallas quieres, qué datos debe procesar Gemini (texto, voz, cámara, fotos, PDFs o enlaces de YouTube) y qué diseño visual necesitas. AI Studio escribe el código completo de tu App Android nativa (Kotlin y Jetpack Compose) o de tu Sitio Web interactivo, lo compila en la nube, te muestra el resultado en un emulador en vivo y te permite descargar el APK/AAB o publicarlo en la web.",
            stepByStepBlueprint = listOf(
                "1. Define el Flujo y los Módulos (Arquitectura por Prompts): En lugar de pedir 'hazme una app para $cleanRole', describe 3 bloques claros: 1) Qué introduce el usuario (texto, voz, foto o PDF), 2) Cómo lo transforma Gemini (con salida JSON estructurada) y 3) En qué pestañas o tarjetas se muestra el resultado.",
                "2. Activa Superpoderes Multimodales y Persistencia: Pídele a AI Studio que integre Firebase AI Logic (para usar Gemini sin exponer claves API), TextToSpeech y SpeechRecognizer (para interacción por voz) y bases de datos como Room o Firestore si necesitas guardar el progreso de tus usuarios.",
                "3. Itera una Función a la Vez y Exporta: Prueba tu aplicación directamente en el emulador interactivo de AI Studio; pide ajustes visuales o nuevas secciones paso a paso, y cuando esté lista, genera tu APK/AAB para Google Play o despliega tu sitio web con un clic."
            ),
            masterPromptTemplate = """
Actúa como un desarrollador senior en Google AI Studio experto en diseño moderno e integración con Gemini.
Me dedico a: $cleanRole.
Quiero crear un proyecto cuyo objetivo es: $cleanGoal.

Estructura la aplicación con estos 3 bloques:
1. Flujo de Entrada: Una pantalla principal intuitiva adaptada a $cleanRole donde el usuario pueda ingresar su consulta, hablar por micrófono o subir un archivo/imagen, con un selector de nivel y opciones rápidas sugeridas.
2. Procesamiento con Gemini (JSON Estructurado): Analiza la entrada del usuario y devuelve un diagnóstico o plan estructurado con puntos clave, ejercicios prácticos interactivos con pistas inductivas previas y retroalimentación inmediata.
3. Módulos Interactivos: Organiza la pantalla en pestañas claras con lectura en voz alta (TextToSpeech), ejercicios verificables, un chat de asesoría en tiempo real contextualizado en $cleanRole y un reto de voz con evaluación IA.
            """.trimIndent(),
            exercises = listOf(
                AiStudioExercise(
                    id = "ais_${ts}_1",
                    skillTitle = "1. El Secreto del Prompt Arquitectónico en AI Studio",
                    inductiveHint = "💡 Laboratorio AI Studio (Observa y Deduce): Imagina que le dices a un constructor 'hazme una oficina bonita' vs. decirle 'necesito una recepción con 3 puestos, una sala de reuniones con pantalla y un archivo'. Cuanto más clara es la estructura funcional que pides, más exacta y útil es la obra que recibes.",
                    question = "Como $cleanRole que quiere «$cleanGoal», ¿cuál de estos prompts producirá la mejor aplicación o sitio web en AI Studio?",
                    options = listOf(
                        "Un prompt estructurado en secciones que especifique: 1) Flujo del usuario y entradas, 2) Qué debe generar Gemini en formato JSON estructurado, y 3) Qué pestañas o módulos interactivos tendrá la pantalla.",
                        "Un prompt de tres palabras como 'haz una app' sin explicar para quién es ni qué funciones tiene.",
                        "Pedir 50 funciones desconectadas en una sola oración sin orden ni propósito.",
                        "Escribir código binario manualmente sin usar lenguaje natural."
                    ),
                    correctIndex = 0,
                    explanation = "¡Deducción perfecta! AI Studio brilla cuando actúas como director de producto: dividir tu pedido en Flujo de Usuario, Procesamiento IA y Módulos de Pantalla le permite generar la arquitectura completa sin errores."
                ),
                AiStudioExercise(
                    id = "ais_${ts}_2",
                    skillTitle = "2. Cómo Evitar que la IA Dé Respuestas Desordenadas en tu App",
                    inductiveHint = "💡 Laboratorio AI Studio (Observa y Deduce): Si tu app necesita mostrar tarjetas bonitas con título, 3 puntos clave y un test de 4 opciones con respuesta correcta, recibir un párrafo de texto libre haría difícil dibujar los botones. En cambio, si pides un molde exacto de datos (JSON Schema), cada dato encaja en su tarjeta visual.",
                    question = "Cuando le pidas a AI Studio que conecte tu app o web con Gemini para generar contenido dinámico, ¿qué técnica debes pedirle que utilice?",
                    options = listOf(
                        "Pedir 'Salida JSON Estructurada' (Schema.obj / responseSchema) para que Gemini devuelva siempre los campos exactos (título, pasos, opciones, respuesta correcta) listos para mostrarse en tarjetas interactivas.",
                        "Pedir que la aplicación no tenga ningún formato y muestre texto plano sin diseño.",
                        "Hacer que todas las respuestas sean fijas y escritas a mano sin usar la IA.",
                        "Bloquear la conexión a internet de la aplicación."
                    ),
                    correctIndex = 0,
                    explanation = "¡Exacto! La salida JSON estructurada es el puente mágico entre Gemini y el diseño visual: convierte la inteligencia de la IA en botones, tarjetas, cuestionarios y gráficos interactivos."
                ),
                AiStudioExercise(
                    id = "ais_${ts}_3",
                    skillTitle = "3. El Poder Multimodal: Más Allá del Texto",
                    inductiveHint = "💡 Laboratorio AI Studio (Observa y Deduce): Tus clientes o usuarios como $cleanRole no siempre quieren escribir largos textos en el teclado: a veces tienen una foto de un documento, un PDF, un enlace de YouTube o prefieren hablarle al micrófono.",
                    question = "¿Qué capacidades multimodales puedes pedirle a AI Studio que agregue a tu proyecto de «$cleanGoal»?",
                    options = listOf(
                        "Cámara y galería de fotos, lector de documentos PDF, análisis de videos de YouTube, lectura en voz alta (TextToSpeech) y evaluación por micrófono (SpeechRecognizer).",
                        "Únicamente texto en blanco y negro sin imágenes ni sonido.",
                        "Solo calculadoras numéricas básicas sin conexión con Gemini.",
                        "Ninguna, porque las apps creadas con IA no pueden usar el micrófono ni la cámara."
                    ),
                    correctIndex = 0,
                    explanation = "¡Así es! Tal como has visto en esta misma aplicación, con AI Studio puedes integrar cámara, PDFs, enlaces de YouTube y voz bidireccional en cuestión de minutos."
                ),
                AiStudioExercise(
                    id = "ais_${ts}_4",
                    skillTitle = "4. Iteración Inteligente: Cómo Escalar tu Proyecto sin Romperlo",
                    inductiveHint = "💡 Laboratorio AI Studio (Observa y Deduce): Los mejores creadores en AI Studio no intentan construir 20 pantallas en un solo segundo; primero crean y prueban el núcleo de su app, verifican que funcione en el emulador y luego van agregando nuevas secciones una por una.",
                    question = "Ya tienes la primera versión de tu app o sitio web funcionando en la vista previa de AI Studio. ¿Cuál es la forma más profesional de seguir mejorándola?",
                    options = listOf(
                        "Iterar paso a paso: probar la sección actual en el emulador y pedir en el siguiente mensaje una mejora o una nueva sección específica manteniendo lo que ya funciona.",
                        "Borrar todo el proyecto cada vez que quieras cambiar el color de un botón.",
                        "No probar nunca la vista previa ni el emulador interactivo.",
                        "Renunciar al primer error de compilación en vez de pedirle al agente de AI Studio que lo corrija automáticamente."
                    ),
                    correctIndex = 0,
                    explanation = "¡Brillante! El desarrollo iterativo en AI Studio te permite construir aplicaciones enormes y estables agregando módulos verificados paso a paso, exactamente como hacen los ingenieros de software senior."
                )
            ),
            pitchChallenge = AiPitchChallenge(
                promptQuestion = "Explica con tu propia voz en 45 segundos cómo funciona Google AI Studio y qué aplicación o sitio web vas a crear para tu actividad como $cleanRole.",
                guidingHint = "Menciona a qué te dedicas, qué problema resolverá tu proyecto («$cleanGoal») y cómo usarás prompts estructurados y funciones multimodales.",
                keyConcepts = listOf("Prompt", "App", "Multimodal", "Iteración"),
                modelPitchAnswer = "Con Google AI Studio puedo transformar mis ideas en aplicaciones Android y sitios web reales describiendo la arquitectura en lenguaje natural. Como $cleanRole, voy a construir una herramienta para $cleanGoal usando prompts estructurados en JSON y funciones multimodales de voz e imagen, iterando paso a paso hasta publicarla."
            ),
            isFromCloudAi = false
        )
    }
}
