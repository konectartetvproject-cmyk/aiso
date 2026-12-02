package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.Part
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class LiveCallPhase {
    AISO_SPEAKING,
    USER_LISTENING,
    AISO_THINKING,
    MIC_PAUSED
}

data class CopilotLessonPillar(
    val title: String,
    val explanation: String,
    val practicalAction: String
)

data class CopilotMiniExercise(
    val id: String = UUID.randomUUID().toString(),
    val hint: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class CopilotInteractiveLessonCard(
    val id: String = UUID.randomUUID().toString(),
    val lessonTitle: String,
    val categoryBadge: String,
    val spokenExplanation: String,
    val pillars: List<CopilotLessonPillar>,
    val miniExercise: CopilotMiniExercise,
    val recommendedRoute: String,
    val recommendedFeatureTitle: String,
    val recommendedFeatureDescription: String
)

data class CopilotChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val interactiveLesson: CopilotInteractiveLessonCard? = null,
    val followUpSuggestions: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

data class AppFeatureCatalogEntry(
    val route: String,
    val title: String,
    val badge: String,
    val shortDescription: String
)

class AisoCopilotViewModel : ViewModel() {

    companion object {
        private const val TAG = "AisoLiveCallVM"
    }

    val appFeaturesCatalog = listOf(
        AppFeatureCatalogEntry(
            route = "ai_learn_anything",
            title = "Aprende lo que sea",
            badge = "LECCIONES INDUCTIVAS",
            shortDescription = "Crea un curso inductivo completo con teoría, flashcards, quiz y reto Feynman por voz."
        ),
        AppFeatureCatalogEntry(
            route = "step_by_step_guide",
            title = "Paso a Paso: Hazlo Posible",
            badge = "PASO A PASO + FOTO",
            shortDescription = "Guía adaptativa un paso a la vez con verificación por foto y chat técnico en vivo."
        ),
        AppFeatureCatalogEntry(
            route = "ai_english_tutor",
            title = "Aprende Inglés con AISO IA",
            badge = "INGLÉS + VOZ",
            shortDescription = "Practica vocabulario, pronunciación normal/lenta y ejercicios interactivos en inglés."
        ),
        AppFeatureCatalogEntry(
            route = "live",
            title = "AISO Live & Teleprompter",
            badge = "CÁMARA + TELEPROMPTER",
            shortDescription = "Genera un guion escénico y practícalo en cámara con análisis de postura y voz en vivo."
        ),
        AppFeatureCatalogEntry(
            route = "body_language",
            title = "Espejo Corporal 180°",
            badge = "VISIÓN IA",
            shortDescription = "Evalúa tu Columna de Oro, contacto visual y Zona de Influencia con la cámara."
        ),
        AppFeatureCatalogEntry(
            route = "techniques",
            title = "Laboratorio de Técnicas de Oratoria",
            badge = "FÓRMULAS AISO",
            shortDescription = "Domina las fórmulas de apertura, desarrollo persuasivo y cierre del libro."
        ),
        AppFeatureCatalogEntry(
            route = "scan_and_learn",
            title = "Escanea y Aprende con AISO IA",
            badge = "FOTO / PDF",
            shortDescription = "Sube una foto de tus apuntes o un PDF para transformarlo en una clase interactiva."
        ),
        AppFeatureCatalogEntry(
            route = "youtube_learn",
            title = "De YouTube a Lección IA",
            badge = "VIDEO A CLASE",
            shortDescription = "Convierte cualquier enlace de YouTube en resumen, ejercicios y tutor interactivo."
        ),
        AppFeatureCatalogEntry(
            route = "sales_practice",
            title = "Simulador de Práctica de Ventas",
            badge = "VENTAS + IA",
            shortDescription = "Entrena negociación y manejo de objeciones frente a un cliente potencial con IA."
        ),
        AppFeatureCatalogEntry(
            route = "customer_service_practice",
            title = "Simulador de Atención al Cliente",
            badge = "EMPATÍA + IA",
            shortDescription = "Practica resolución de reclamos y desescalada de conflictos en tiempo real."
        ),
        AppFeatureCatalogEntry(
            route = "finances",
            title = "AISO Finanzas & Estratega BCV",
            badge = "FINANZAS IA",
            shortDescription = "Gestiona ingresos, gastos, tasa BCV, recibos con cámara y planes de ahorro con IA."
        ),
        AppFeatureCatalogEntry(
            route = "ai_notes",
            title = "AISO Notas IA Studio",
            badge = "7 MODOS IA",
            shortDescription = "Transforma tus apuntes en esquemas de discurso, mapas conceptuales y planes de acción."
        )
    )

    val quickVoiceTopics = listOf(
        "Quiero aprender a hablar en público sin nervios",
        "Enséñame a negociar y cerrar ventas difíciles",
        "Quiero practicar inglés para entrevistas",
        "Enséñame educación financiera y ahorro",
        "Cómo estructurar un discurso persuasivo de 3 minutos"
    )

    private val liveCallResponseSchema = Schema.obj(
        mapOf(
            "spokenCallReply" to Schema.string("Respuesta hablada natural, cálida, directa y conversacional de AISO IA como en una llamada telefónica en vivo (2 a 4 oraciones fluidas)"),
            "shouldSuggestLesson" to Schema.boolean("true cuando el usuario pide aprender algo, necesita practicar una habilidad, pide consejos sobre un tema o se beneficiaría de una lección práctica con ejercicio en vivo"),
            "spokenSuggestionInvite" to Schema.string("Frase breve y natural al final de tu respuesta hablada invitando al usuario a abrir la lección en pantalla (ej. 'Si quieres, dime sí o toca el botón en pantalla y abrimos ahora mismo una lección rápida con un ejercicio práctico sin cortar la llamada.')"),
            "lessonTitle" to Schema.string("Título atractivo de la lección personalizada preparada para el usuario"),
            "categoryBadge" to Schema.string("Etiqueta corta en mayúsculas (ej. ORATORIA EN VIVO, INGLÉS PRÁCTICO, VENTAS & NEGOCIACIÓN, FINANZAS, PASO A PASO)"),
            "spokenExplanation" to Schema.string("Explicación hablada didáctica y clara que AISO IA dirá cuando el usuario acepte abrir la lección (3 a 5 frases explicando las claves y presentando el ejercicio)"),
            "pillars" to Schema.array(
                Schema.obj(
                    mapOf(
                        "title" to Schema.string("Título corto de la clave práctica"),
                        "explanation" to Schema.string("Explicación clara y directa"),
                        "practicalAction" to Schema.string("Acción inmediata para aplicar ahora")
                    )
                )
            ),
            "miniExercise" to Schema.obj(
                mapOf(
                    "hint" to Schema.string("Pista inductiva breve"),
                    "question" to Schema.string("Pregunta práctica de opción múltiple para resolver en vivo durante la llamada"),
                    "options" to Schema.array(Schema.string("Opción de respuesta (exactamente 4 opciones)")),
                    "correctIndex" to Schema.integer("Índice de la respuesta correcta (0 a 3)"),
                    "explanation" to Schema.string("Explicación clara y motivadora que AISO IA dirá en la llamada al responder")
                )
            ),
            "recommendedRoute" to Schema.string(
                "Ruta de la función de la app más relacionada: ai_learn_anything, step_by_step_guide, ai_english_tutor, live, body_language, techniques, scan_and_learn, youtube_learn, sales_practice, customer_service_practice, finances, ai_notes"
            ),
            "recommendedFeatureTitle" to Schema.string("Nombre de la función de la app recomendada"),
            "recommendedFeatureDescription" to Schema.string("Por qué esta función de la app complementa la lección en 1 oración"),
            "followUpSuggestions" to Schema.array(
                Schema.string("Frase corta que el usuario puede decir en la llamada para seguir profundizando")
            )
        )
    )

    private val extraExerciseSchema = Schema.obj(
        mapOf(
            "hint" to Schema.string("Pista inductiva breve"),
            "question" to Schema.string("Nueva pregunta práctica sobre la lección actual"),
            "options" to Schema.array(Schema.string("4 opciones de respuesta")),
            "correctIndex" to Schema.integer("Índice correcto de 0 a 3"),
            "explanation" to Schema.string("Explicación didáctica hablada de la respuesta correcta")
        )
    )

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = liveCallResponseSchema
                temperature = 0.5f
            }
        )
    }

    private val liteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = liveCallResponseSchema
                temperature = 0.5f
            }
        )
    }

    private val extraExerciseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = extraExerciseSchema
                temperature = 0.55f
            }
        )
    }

    private val _callPhase = MutableStateFlow(LiveCallPhase.AISO_SPEAKING)
    val callPhase: StateFlow<LiveCallPhase> = _callPhase.asStateFlow()

    private val _handsFreeEnabled = MutableStateFlow(true)
    val handsFreeEnabled: StateFlow<Boolean> = _handsFreeEnabled.asStateFlow()

    private val _speakerEnabled = MutableStateFlow(true)
    val speakerEnabled: StateFlow<Boolean> = _speakerEnabled.asStateFlow()

    private val _currentAisoSubtitle = MutableStateFlow(
        "¡Hola! Ya estamos en llamada en vivo. Cuéntame con confianza sobre qué quieres que conversemos o qué te gustaría aprender hoy."
    )
    val currentAisoSubtitle: StateFlow<String> = _currentAisoSubtitle.asStateFlow()

    private val _currentUserTranscript = MutableStateFlow("")
    val currentUserTranscript: StateFlow<String> = _currentUserTranscript.asStateFlow()

    // Lección sugerida por AISO IA lista para desplegarse cuando el usuario confirme por voz o botón
    private val _suggestedLesson = MutableStateFlow<CopilotInteractiveLessonCard?>(null)
    val suggestedLesson: StateFlow<CopilotInteractiveLessonCard?> = _suggestedLesson.asStateFlow()

    // Lección actualmente abierta en pantalla DENTRO de la llamada en vivo
    private val _activeInCallLesson = MutableStateFlow<CopilotInteractiveLessonCard?>(null)
    val activeInCallLesson: StateFlow<CopilotInteractiveLessonCard?> = _activeInCallLesson.asStateFlow()

    // Opción seleccionada en el ejercicio en vivo actual
    private val _selectedExerciseOption = MutableStateFlow<Int?>(null)
    val selectedExerciseOption: StateFlow<Int?> = _selectedExerciseOption.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingExtraQuiz = MutableStateFlow(false)
    val isGeneratingExtraQuiz: StateFlow<Boolean> = _isGeneratingExtraQuiz.asStateFlow()

    private val _followUpSuggestions = MutableStateFlow(quickVoiceTopics)
    val followUpSuggestions: StateFlow<List<String>> = _followUpSuggestions.asStateFlow()

    private val _messages = MutableStateFlow<List<CopilotChatMessage>>(emptyList())
    val messages: StateFlow<List<CopilotChatMessage>> = _messages.asStateFlow()

    init {
        val greeting = "¡Hola! Ya estamos en llamada en vivo. Cuéntame sobre qué quieres conversar o dime qué tema quieres aprender, y si lo necesitas te prepararé una lección personalizada con ejercicios aquí mismo sin cortar la llamada."
        _currentAisoSubtitle.value = greeting
        _messages.value = listOf(
            CopilotChatMessage(
                isUser = false,
                text = greeting
            )
        )
    }

    fun setCallPhase(phase: LiveCallPhase) {
        _callPhase.value = phase
    }

    fun updatePartialUserTranscript(partial: String) {
        _currentUserTranscript.value = partial
    }

    fun toggleHandsFreeMode(): Boolean {
        val next = !_handsFreeEnabled.value
        _handsFreeEnabled.value = next
        if (!next && _callPhase.value == LiveCallPhase.USER_LISTENING) {
            _callPhase.value = LiveCallPhase.MIC_PAUSED
        }
        return next
    }

    fun toggleSpeakerMode(): Boolean {
        val next = !_speakerEnabled.value
        _speakerEnabled.value = next
        return next
    }

    /**
     * Confirma y despliega en la pantalla de la llamada la lección sugerida por AISO IA,
     * manteniendo la llamada activa y narrando la explicación + ejercicio en vivo.
     */
    fun confirmAndOpenSuggestedLesson(onSpeakInCall: (String) -> Unit = {}) {
        val lessonToOpen = _suggestedLesson.value ?: _activeInCallLesson.value ?: return
        _suggestedLesson.value = null
        _activeInCallLesson.value = lessonToOpen
        _selectedExerciseOption.value = null

        val liveNarration = buildString {
            append("Perfecto, aquí tienes en pantalla tu lección: ${lessonToOpen.lessonTitle}. ")
            append("${lessonToOpen.spokenExplanation} ")
            lessonToOpen.pillars.forEachIndexed { idx, pillar ->
                append("Clave ${idx + 1}, ${pillar.title}: ${pillar.explanation} ")
            }
            append("Ahora hagamos el ejercicio en vivo juntos: ${lessonToOpen.miniExercise.question} ")
            append("Puedes tocar tu respuesta en pantalla o decirme en voz alta opción A, B, C o D, y seguimos en la llamada.")
        }

        _currentAisoSubtitle.value = "🎓 Lección en vivo: ${lessonToOpen.lessonTitle}\n\n${lessonToOpen.spokenExplanation}"
        onSpeakInCall(liveNarration)
    }

    /**
     * Permite cerrar/minimizar el panel de la lección para ver solo el orbe de llamada,
     * o volver a mostrarla si el usuario quiere consultarla.
     */
    fun minimizeActiveLessonToBanner() {
        val current = _activeInCallLesson.value ?: return
        _activeInCallLesson.value = null
        _suggestedLesson.value = current
    }

    /**
     * Selecciona una opción del ejercicio en vivo (ya sea tocando la pantalla o diciendo la opción por voz)
     * y AISO IA comenta la retroalimentación en vivo dentro de la llamada.
     */
    fun selectLiveExerciseOption(optionIndex: Int, onSpeakFeedback: (String) -> Unit = {}) {
        val lesson = _activeInCallLesson.value ?: return
        val exercise = lesson.miniExercise
        if (optionIndex !in exercise.options.indices) return

        _selectedExerciseOption.value = optionIndex
        val isCorrect = optionIndex == exercise.correctIndex
        val optionLetter = listOf("A", "B", "C", "D").getOrElse(optionIndex) { "${optionIndex + 1}" }
        val correctLetter = listOf("A", "B", "C", "D").getOrElse(exercise.correctIndex) { "${exercise.correctIndex + 1}" }

        val spokenFeedback = if (isCorrect) {
            "¡Excelente! Elegiste la opción $optionLetter y es totalmente correcta. ${exercise.explanation} ¿Quieres que te ponga otro ejercicio en vivo sobre esta lección o seguimos conversando?"
        } else {
            "Elegiste la opción $optionLetter. En este caso la respuesta ideal es la opción $correctLetter: ${exercise.options[exercise.correctIndex]}. ${exercise.explanation} Si quieres, dime «otro ejercicio» para intentarlo con una nueva pregunta."
        }

        _currentAisoSubtitle.value = spokenFeedback
        onSpeakFeedback(spokenFeedback)
    }

    /**
     * Genera un nuevo ejercicio en vivo dentro de la lección abierta en plena llamada.
     */
    fun generateAnotherLiveExercise(onSpeakNewExercise: (String) -> Unit = {}) {
        val lesson = _activeInCallLesson.value ?: return
        if (_isGeneratingExtraQuiz.value) return

        _isGeneratingExtraQuiz.value = true
        _callPhase.value = LiveCallPhase.AISO_THINKING

        viewModelScope.launch {
            try {
                val prompt = """
                    Estamos en una llamada en vivo de AISO IA practicando la lección: "${lesson.lessonTitle}".
                    Claves de la lección:
                    ${lesson.pillars.joinToString("\n") { "- ${it.title}: ${it.explanation}" }}
                    Pregunta anterior (NO la repitas): "${lesson.miniExercise.question}"
                    
                    Genera UN NUEVO ejercicio práctico en vivo diferente sobre esta lección en formato JSON con "hint", "question", "options" (4 opciones), "correctIndex" (0 a 3) y "explanation".
                """.trimIndent()

                val response = withTimeout(35_000L) {
                    extraExerciseModel.generateContent(prompt)
                }
                val cleanJson = extractCleanJsonObject(response.text.orEmpty())
                if (cleanJson.isNotBlank()) {
                    val obj = JSONObject(cleanJson)
                    val optsArr = obj.optJSONArray("options") ?: JSONArray()
                    val opts = mutableListOf<String>()
                    for (i in 0 until optsArr.length()) {
                        val o = optsArr.optString(i).trim()
                        if (o.isNotBlank()) opts.add(o)
                    }
                    if (opts.size >= 2) {
                        val newExercise = CopilotMiniExercise(
                            hint = obj.optString("hint", "💡 Aplica las 3 claves prácticas que acabamos de revisar en la llamada."),
                            question = obj.optString("question", "¿Cómo aplicarías «${lesson.lessonTitle}» en este nuevo escenario?"),
                            options = opts,
                            correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                            explanation = obj.optString("explanation", "¡Muy bien razonado!")
                        )
                        val updatedLesson = lesson.copy(miniExercise = newExercise)
                        _activeInCallLesson.value = updatedLesson
                        _selectedExerciseOption.value = null

                        val narration = "Aquí tienes un nuevo ejercicio en pantalla: ${newExercise.question} Dime cuál opción eliges o tócala en la tarjeta."
                        _currentAisoSubtitle.value = narration
                        onSpeakNewExercise(narration)
                        return@launch
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generating extra live exercise in call", e)
            } finally {
                _isGeneratingExtraQuiz.value = false
            }
        }
    }

    /**
     * Procesa lo que el usuario acaba de decir en la llamada en vivo.
     * Detecta comandos de voz naturales en la llamada (como "sí, abre la lección",
     * "opción A", "otro ejercicio") o conversa con AISO IA y prepara/sugiere una lección si corresponde.
     */
    fun processUserVoiceOrTextTurn(
        userInput: String,
        forceOpenLessonImmediately: Boolean = false,
        onSpeakResponse: (String) -> Unit
    ) {
        val cleanInput = userInput.trim()
        if (cleanInput.isBlank() || _isLoading.value) return

        _currentUserTranscript.value = cleanInput
        val lower = cleanInput.lowercase()

        // 1. Si hay una lección sugerida pendiente y el usuario confirma por voz ("sí", "claro", "muéstrala", "ábrela", "dale", "créala")
        if (_suggestedLesson.value != null && isVoiceConfirmationToOpenLesson(lower)) {
            _messages.value = _messages.value + CopilotChatMessage(isUser = true, text = cleanInput)
            confirmAndOpenSuggestedLesson(onSpeakResponse)
            return
        }

        // 2. Si hay una lección abierta en pantalla y el usuario responde el ejercicio con la voz ("opción A", "la primera", "la B", etc.)
        if (_activeInCallLesson.value != null) {
            val detectedOption = detectVoiceExerciseAnswer(lower)
            if (detectedOption != null) {
                _messages.value = _messages.value + CopilotChatMessage(isUser = true, text = cleanInput)
                selectLiveExerciseOption(detectedOption, onSpeakResponse)
                return
            }
            if (lower.contains("otro ejercicio") || lower.contains("otra pregunta") || lower.contains("siguiente ejercicio")) {
                _messages.value = _messages.value + CopilotChatMessage(isUser = true, text = cleanInput)
                generateAnotherLiveExercise(onSpeakResponse)
                return
            }
        }

        // 3. Conversación normal en vivo con AISO IA
        val userMessage = CopilotChatMessage(
            isUser = true,
            text = cleanInput
        )
        _messages.value = _messages.value + userMessage
        _isLoading.value = true
        _callPhase.value = LiveCallPhase.AISO_THINKING

        val recentContext = _messages.value
            .takeLast(6)
            .joinToString("\n") { msg ->
                if (msg.isUser) "Usuario (en llamada): ${msg.text}" else "AISO IA (en llamada): ${msg.text}"
            }

        val catalogSummary = appFeaturesCatalog.joinToString("\n") { entry ->
            "- route: \"${entry.route}\" -> ${entry.title}: ${entry.shortDescription}"
        }

        viewModelScope.launch {
            try {
                val prompt = """
                    Estás en una LLAMADA DE VOZ EN VIVO con el usuario. Eres AISO IA, su mentor experto en oratoria, comunicación persuasiva, inteligencia emocional (basado en "Los secretos del orador exitoso") y tutor universal capaz de enseñar cualquier tema o habilidad en tiempo real.
                    
                    El usuario te acaba de decir en la llamada:
                    "$cleanInput"
                    
                    Historial reciente de la llamada:
                    $recentContext
                    
                    FUNCIONES DE LA APP QUE CONOCES Y PUEDES CONECTAR:
                    $catalogSummary
                    
                    REGLAS PARA TU RESPUESTA EN LA LLAMADA (JSON):
                    1. `spokenCallReply`: Habla como en una llamada en vivo real: cercano, claro, fluido y sin formato markdown (2 a 3 oraciones). Si es una duda de oratoria o comunicación, aplica conceptos del libro (Trinidad de la Influencia, Columna de Oro, respiración de caja 4-4-4-4, técnicas de apertura). Si es cualquier otro tema, responde con sabiduría práctica.
                    2. `shouldSuggestLesson`: Pon `true` si el usuario quiere aprender un tema, entrenar una habilidad, preparar algo paso a paso o recibir una explicación estructurada con ejercicio. Pon `false` solo si es un saludo casual breve donde aún no menciona ningún tema.
                    3. `spokenSuggestionInvite`: Una frase natural al final para invitarle a ver la lección en pantalla sin colgar la llamada (ej. "¿Quieres que te muestre en pantalla la lección personalizada con un ejercicio en vivo sobre esto? Solo dime que sí o toca el botón.").
                    4. `lessonTitle`, `categoryBadge`, `spokenExplanation`, `pillars` (exactamente 3 claves prácticas) y `miniExercise` (con `hint`, `question`, 4 `options`, `correctIndex` 0..3 y `explanation`): Diseña la lección personalizada completa sobre lo que pidió el usuario para que esté lista apenas confirme.
                    5. `recommendedRoute`, `recommendedFeatureTitle`, `recommendedFeatureDescription`: Selecciona la función de la app más útil para este tema.
                    6. `followUpSuggestions`: 3 frases cortas que el usuario puede decirte en la llamada a continuación.
                """.trimIndent()

                var parsedOutcome: ParsedLiveCallTurn? = null

                for (model in listOf(primaryModel, liteModel)) {
                    try {
                        val response = withTimeout(50_000L) {
                            model.generateContent(prompt)
                        }
                        val rawJson = extractCleanJsonObject(response.text.orEmpty())
                        if (rawJson.isNotBlank()) {
                            parsedOutcome = parseLiveCallTurnFromJson(rawJson, cleanInput)
                            if (parsedOutcome != null) break
                        }
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Error en modelo primario de Llamada a AISO IA, probando respaldo", e)
                    }
                }

                if (parsedOutcome == null) {
                    val rawFallback = GeminiClient.chat(
                        contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                        systemPrompt = "Devuelve ÚNICAMENTE un objeto JSON válido con spokenCallReply, shouldSuggestLesson, spokenSuggestionInvite, lessonTitle, categoryBadge, spokenExplanation, pillars, miniExercise, recommendedRoute, recommendedFeatureTitle, recommendedFeatureDescription, followUpSuggestions."
                    )
                    val cleanJson = extractCleanJsonObject(rawFallback)
                    if (cleanJson.isNotBlank()) {
                        parsedOutcome = parseLiveCallTurnFromJson(cleanJson, cleanInput)
                    }
                }

                val finalTurn = parsedOutcome ?: buildSmartLiveCallFallback(cleanInput)

                _messages.value = _messages.value + finalTurn.chatMessage
                _followUpSuggestions.value = finalTurn.chatMessage.followUpSuggestions.ifEmpty { quickVoiceTopics }

                val userExplicitlyAskedToCreateLessonNow = forceOpenLessonImmediately ||
                    lower.contains("crea la lección") ||
                    lower.contains("créame una lección") ||
                    lower.contains("abre la lección") ||
                    lower.contains("muéstrame la lección")

                if (userExplicitlyAskedToCreateLessonNow && finalTurn.lessonCard != null) {
                    _suggestedLesson.value = null
                    _activeInCallLesson.value = finalTurn.lessonCard
                    _selectedExerciseOption.value = null
                    val fullSpeech = "${finalTurn.spokenCallReply} Aquí tienes la lección en pantalla: ${finalTurn.lessonCard.lessonTitle}. ${finalTurn.lessonCard.spokenExplanation} Vamos con el ejercicio en vivo: ${finalTurn.lessonCard.miniExercise.question}"
                    _currentAisoSubtitle.value = "${finalTurn.spokenCallReply}\n\n🎓 ${finalTurn.lessonCard.lessonTitle}"
                    onSpeakResponse(fullSpeech)
                } else if (finalTurn.shouldSuggestLesson && finalTurn.lessonCard != null) {
                    _suggestedLesson.value = finalTurn.lessonCard
                    val combinedSpeech = "${finalTurn.spokenCallReply} ${finalTurn.spokenSuggestionInvite}".trim()
                    _currentAisoSubtitle.value = combinedSpeech
                    onSpeakResponse(combinedSpeech)
                } else {
                    _currentAisoSubtitle.value = finalTurn.spokenCallReply
                    onSpeakResponse(finalTurn.spokenCallReply)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fallback activated in Llamada a AISO IA", e)
                val fallbackTurn = buildSmartLiveCallFallback(cleanInput)
                _messages.value = _messages.value + fallbackTurn.chatMessage
                _suggestedLesson.value = fallbackTurn.lessonCard
                val combinedSpeech = "${fallbackTurn.spokenCallReply} ${fallbackTurn.spokenSuggestionInvite}".trim()
                _currentAisoSubtitle.value = combinedSpeech
                onSpeakResponse(combinedSpeech)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun isVoiceConfirmationToOpenLesson(lower: String): Boolean {
        val confirmationPhrases = listOf(
            "sí", "si", "claro", "por supuesto", "dale", "ok", "vale",
            "muéstrala", "muestrame", "muéstrame", "ábrela", "abre la lección",
            "abre la leccion", "crear lección", "crea la lección", "ver lección",
            "ver la lección", "quiero verla", "hagamos el ejercicio", "sí por favor", "si por favor"
        )
        return confirmationPhrases.any { phrase ->
            lower == phrase || lower.startsWith("$phrase ") || lower.endsWith(" $phrase") || lower.contains("abre la lección") || lower.contains("muéstrame la lección")
        }
    }

    private fun detectVoiceExerciseAnswer(lower: String): Int? {
        return when {
            lower == "a" || lower.contains("opción a") || lower.contains("opcion a") || lower.contains("la primera") || lower.contains("opción 1") || lower.contains("numero 1") -> 0
            lower == "b" || lower.contains("opción b") || lower.contains("opcion b") || lower.contains("la segunda") || lower.contains("opción 2") || lower.contains("numero 2") -> 1
            lower == "c" || lower.contains("opción c") || lower.contains("opcion c") || lower.contains("la tercera") || lower.contains("opción 3") || lower.contains("numero 3") -> 2
            lower == "d" || lower.contains("opción d") || lower.contains("opcion d") || lower.contains("la cuarta") || lower.contains("opción 4") || lower.contains("numero 4") -> 3
            else -> null
        }
    }

    private data class ParsedLiveCallTurn(
        val spokenCallReply: String,
        val shouldSuggestLesson: Boolean,
        val spokenSuggestionInvite: String,
        val lessonCard: CopilotInteractiveLessonCard?,
        val chatMessage: CopilotChatMessage
    )

    private fun parseLiveCallTurnFromJson(rawJson: String, userQuery: String): ParsedLiveCallTurn? {
        return try {
            val root = JSONObject(rawJson)
            val spokenReply = root.optString("spokenCallReply", "").trim()
            val lessonTitle = root.optString("lessonTitle", "").trim()
            if (spokenReply.isBlank() && lessonTitle.isBlank()) return null

            val shouldSuggest = root.optBoolean("shouldSuggestLesson", true)
            val spokenInvite = root.optString(
                "spokenSuggestionInvite",
                "¿Te gustaría que te muestre en pantalla una lección personalizada con un ejercicio en vivo sobre esto? Dime que sí o toca el botón."
            ).trim()

            val categoryBadge = root.optString("categoryBadge", "LECCIÓN EN LLAMADA").trim().ifBlank { "LECCIÓN EN LLAMADA" }
            val spokenExplanation = root.optString("spokenExplanation", spokenReply).trim().ifBlank { spokenReply }

            val pillarsList = mutableListOf<CopilotLessonPillar>()
            val pillarsArr = root.optJSONArray("pillars") ?: JSONArray()
            for (i in 0 until pillarsArr.length()) {
                val pObj = pillarsArr.optJSONObject(i) ?: continue
                val pTitle = pObj.optString("title", "Clave ${i + 1}").trim()
                val pExp = pObj.optString("explanation", "").trim()
                val pAct = pObj.optString("practicalAction", "").trim()
                if (pExp.isNotBlank()) {
                    pillarsList.add(
                        CopilotLessonPillar(
                            title = pTitle.ifBlank { "Clave ${i + 1}" },
                            explanation = pExp,
                            practicalAction = pAct.ifBlank { "Ponlo a prueba ahora mismo en la llamada." }
                        )
                    )
                }
            }

            if (pillarsList.isEmpty()) return null

            val quizObj = root.optJSONObject("miniExercise")
            val optionsList = mutableListOf<String>()
            val optsArr = quizObj?.optJSONArray("options") ?: JSONArray()
            for (j in 0 until optsArr.length()) {
                val opt = optsArr.optString(j).trim()
                if (opt.isNotBlank()) optionsList.add(opt)
            }
            if (optionsList.size < 2) {
                optionsList.clear()
                optionsList.add("Aplicar las 3 claves prácticas con enfoque consciente y verificación en vivo.")
                optionsList.add("Improvisar sin estructura ni claridad de objetivo.")
                optionsList.add("Evitar la práctica activa por temor a equivocarse.")
                optionsList.add("Dejar el tema en teoría sin llevarlo a la acción.")
            }

            val correctIdx = (quizObj?.optInt("correctIndex", 0) ?: 0).coerceIn(0, optionsList.lastIndex)
            val miniExercise = CopilotMiniExercise(
                hint = quizObj?.optString("hint")?.takeIf { it.isNotBlank() }
                    ?: "💡 Recuerda las claves que AISO IA te acaba de comentar en la llamada.",
                question = quizObj?.optString("question")?.takeIf { it.isNotBlank() }
                    ?: "Según lo que conversamos sobre «${lessonTitle.ifBlank { userQuery }}», ¿cuál es la mejor decisión?",
                options = optionsList,
                correctIndex = correctIdx,
                explanation = quizObj?.optString("explanation")?.takeIf { it.isNotBlank() }
                    ?: "¡Exacto! Aplicar una estructura clara transforma el conocimiento en dominio real."
            )

            val rawRoute = root.optString("recommendedRoute", "").trim()
            val matchedCatalog = appFeaturesCatalog.find { it.route.equals(rawRoute, ignoreCase = true) }
                ?: inferBestFeatureForQuery(userQuery)

            val recTitle = root.optString("recommendedFeatureTitle", "").trim()
                .ifBlank { matchedCatalog.title }
            val recDesc = root.optString("recommendedFeatureDescription", "").trim()
                .ifBlank { matchedCatalog.shortDescription }

            val followUps = mutableListOf<String>()
            val followArr = root.optJSONArray("followUpSuggestions") ?: JSONArray()
            for (k in 0 until followArr.length()) {
                val f = followArr.optString(k).trim()
                if (f.isNotBlank()) followUps.add(f)
            }
            if (followUps.isEmpty()) {
                followUps.add("Explícame un ejemplo práctico de esto")
                followUps.add("Hazme otra pregunta para practicar en vivo")
                followUps.add("¿Cómo lo aplico hoy mismo paso a paso?")
            }

            val lessonCard = CopilotInteractiveLessonCard(
                lessonTitle = lessonTitle.ifBlank { "Lección en Vivo: ${userQuery.take(42)}" },
                categoryBadge = categoryBadge,
                spokenExplanation = spokenExplanation,
                pillars = pillarsList,
                miniExercise = miniExercise,
                recommendedRoute = matchedCatalog.route,
                recommendedFeatureTitle = recTitle,
                recommendedFeatureDescription = recDesc
            )

            val msg = CopilotChatMessage(
                isUser = false,
                text = spokenReply.ifBlank { "Te escucho. He preparado una lección personalizada sobre $lessonTitle para que la practiquemos juntos en la llamada." },
                interactiveLesson = lessonCard,
                followUpSuggestions = followUps.take(3)
            )

            ParsedLiveCallTurn(
                spokenCallReply = msg.text,
                shouldSuggestLesson = shouldSuggest,
                spokenSuggestionInvite = spokenInvite,
                lessonCard = lessonCard,
                chatMessage = msg
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Llamada a AISO IA JSON", e)
            null
        }
    }

    private fun inferBestFeatureForQuery(query: String): AppFeatureCatalogEntry {
        val lower = query.lowercase()
        return when {
            lower.contains("inglés") || lower.contains("ingles") || lower.contains("english") || lower.contains("pronuncia") ->
                appFeaturesCatalog.first { it.route == "ai_english_tutor" }
            lower.contains("paso a paso") || lower.contains("cómo hacer") || lower.contains("como hacer") || lower.contains("reparar") || lower.contains("cocinar") || lower.contains("armar") || lower.contains("instalar") ->
                appFeaturesCatalog.first { it.route == "step_by_step_guide" }
            lower.contains("finanza") || lower.contains("dinero") || lower.contains("ahorro") || lower.contains("presupuesto") || lower.contains("bcv") || lower.contains("deuda") ->
                appFeaturesCatalog.first { it.route == "finances" }
            lower.contains("venta") || lower.contains("vender") || lower.contains("negocia") || lower.contains("objeci") ->
                appFeaturesCatalog.first { it.route == "sales_practice" }
            lower.contains("cliente") || lower.contains("reclamo") || lower.contains("atención") ->
                appFeaturesCatalog.first { it.route == "customer_service_practice" }
            lower.contains("postura") || lower.contains("manos") || lower.contains("cuerpo") || lower.contains("gesto") || lower.contains("mirada") ->
                appFeaturesCatalog.first { it.route == "body_language" }
            lower.contains("teleprompter") || lower.contains("cámara") || lower.contains("camara") || lower.contains("grabar") ->
                appFeaturesCatalog.first { it.route == "live" }
            lower.contains("youtube") || lower.contains("video") ->
                appFeaturesCatalog.first { it.route == "youtube_learn" }
            lower.contains("pdf") || lower.contains("escanear") || lower.contains("apunte") ->
                appFeaturesCatalog.first { it.route == "scan_and_learn" }
            lower.contains("discurso") || lower.contains("oratoria") || lower.contains("hablar en público") || lower.contains("nervios") || lower.contains("miedo escénico") ->
                appFeaturesCatalog.first { it.route == "techniques" }
            else -> appFeaturesCatalog.first { it.route == "ai_learn_anything" }
        }
    }

    private fun buildSmartLiveCallFallback(userQuery: String): ParsedLiveCallTurn {
        val cleanTopic = userQuery.trim()
        val matchedFeature = inferBestFeatureForQuery(cleanTopic)

        val spokenReply = "Es un excelente tema para trabajar juntos. Para dominar $cleanTopic, lo más importante es combinar claridad de propósito con una estructura práctica de tres pasos que puedas aplicar de inmediato."
        val spokenInvite = "Acabo de prepararte una lección interactiva con un ejercicio en vivo sobre $cleanTopic. Dime «sí» o toca el botón en pantalla para abrirla sin cortar nuestra llamada."

        val lesson = CopilotInteractiveLessonCard(
            lessonTitle = "Lección en Vivo: ${cleanTopic.replaceFirstChar { it.uppercase() }}",
            categoryBadge = matchedFeature.badge,
            spokenExplanation = "Vamos a dominar $cleanTopic paso a paso aquí mismo en la llamada. Revisa estas tres claves prácticas y dime cuál opción eliges en el ejercicio interactivo.",
            pillars = listOf(
                CopilotLessonPillar(
                    title = "1. Claridad de Objetivo y Base",
                    explanation = "Define exactamente qué resultado quieres lograr con «$cleanTopic» y comprende su principio esencial antes de actuar.",
                    practicalAction = "Dime en una frase cuál es tu meta principal con este tema."
                ),
                CopilotLessonPillar(
                    title = "2. Método Práctico en 3 Tiempos",
                    explanation = "Aplica preparación consciente, ejecución estructurada y evaluación inmediata de resultados.",
                    practicalAction = "Practica el primer paso durante 2 minutos hoy mismo."
                ),
                CopilotLessonPillar(
                    title = "3. Dominio y Retroalimentación en Vivo",
                    explanation = "Pon a prueba lo aprendido con ejercicios reales y apóyate en las herramientas interactivas de la aplicación.",
                    practicalAction = "Resuelve el ejercicio de abajo diciendo la opción A, B, C o D."
                )
            ),
            miniExercise = CopilotMiniExercise(
                hint = "💡 Piensa en qué transforma una idea sobre «$cleanTopic» en dominio real.",
                question = "Para dominar «$cleanTopic» con rapidez y seguridad, ¿cuál es el enfoque más efectivo?",
                options = listOf(
                    "Aplicar una estructura clara en pasos cortos y practicar con ejercicios en vivo.",
                    "Acumular teoría sin ponerla en práctica en situaciones reales.",
                    "Improvisar sin preparación ni objetivo definido.",
                    "Postergar la práctica hasta saberlo absolutamente todo."
                ),
                correctIndex = 0,
                explanation = "¡Totalmente cierto! La práctica guiada en vivo consolida tu habilidad mucho más rápido."
            ),
            recommendedRoute = matchedFeature.route,
            recommendedFeatureTitle = matchedFeature.title,
            recommendedFeatureDescription = matchedFeature.shortDescription
        )

        val msg = CopilotChatMessage(
            isUser = false,
            text = spokenReply,
            interactiveLesson = lesson,
            followUpSuggestions = listOf(
                "Dame un ejemplo práctico sobre $cleanTopic",
                "Ponme otro ejercicio en vivo",
                "¿Cuál es el error más común en $cleanTopic?"
            )
        )

        return ParsedLiveCallTurn(
            spokenCallReply = spokenReply,
            shouldSuggestLesson = true,
            spokenSuggestionInvite = spokenInvite,
            lessonCard = lesson,
            chatMessage = msg
        )
    }

    private fun extractCleanJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            ""
        }
    }
}
