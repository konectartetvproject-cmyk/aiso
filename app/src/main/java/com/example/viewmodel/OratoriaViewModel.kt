package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ExerciseAttempt
import com.example.data.ExerciseRepository
import com.example.model.Exercise
import com.example.model.Lesson
import com.example.model.Technique
import com.example.model.aisoLessons
import com.example.model.sampleExercises
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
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

// ChatMessage is defined in AisoChatViewModel.kt
data class VoiceMetrics(
    val pace: Float,
    val clarity: Float,
    val sentiment: Float
)

sealed class FeedbackState {
    object Idle : FeedbackState()
    object Loading : FeedbackState()
    data class Success(val feedback: String) : FeedbackState()
    data class Error(val message: String) : FeedbackState()
}

data class DebateOpponentProfile(
    val id: String,
    val name: String,
    val title: String,
    val emoji: String,
    val styleDescription: String,
    val secretWeakness: String
)

val debateOpponents = listOf(
    DebateOpponentProfile(
        id = "ernesto",
        name = "Ernesto el Erudito",
        title = "Analítico e Hiper-Técnico",
        emoji = "🎓",
        styleDescription = "Exige cifras exactas, fuentes verificables y cuestiona cualquier generalización sin sustento técnico.",
        secretWeakness = "Usa A.V.R. (Agradecer, Valorar, Redirigir) y combina un dato concreto con el propósito humano."
    ),
    DebateOpponentProfile(
        id = "susana",
        name = "Susana la Sniper",
        title = "Incisiva y Cazadora de Contradicciones",
        emoji = "🎯",
        styleDescription = "Ataca el punto débil de tu premisa con preguntas cortas, directas y provocadoras para hacerte dudar.",
        secretWeakness = "Activa el Escudo de la Serenidad, haz una pausa de 2 segundos y responde con el Puente Retórico."
    ),
    DebateOpponentProfile(
        id = "nicanor",
        name = "Nicanor el Negativo",
        title = "Escéptico y Pragmático",
        emoji = "🌧️",
        styleDescription = "Alega que la propuesta es utópica, costosa o que 'ya se intentó antes y fracasó en la práctica'.",
        secretWeakness = "Valida el riesgo histórico y propón un primer paso mínimo viable y medible."
    ),
    DebateOpponentProfile(
        id = "socrates",
        name = "Moderador Socrático",
        title = "Filosófico y Ético",
        emoji = "⚖️",
        styleDescription = "Cuestiona las consecuencias éticas a largo plazo y lleva tus argumentos al límite lógico.",
        secretWeakness = "Apela a la Trinidad de la Influencia (Ethos, Pathos y Logos) con un principio ético claro."
    )
)

data class DebateRoundMetrics(
    val persuasionScore: Int = 78,
    val logicScore: Int = 76,
    val composureScore: Int = 82,
    val userDominancePercent: Int = 50,
    val tacticalTip: String = "Inicia con una tesis clara, un dato verificable y una breve historia que humanice tu postura.",
    val lastRoundWinner: String = "TIE",
    val verdictSummary: String = ""
)

data class ImpromptuTelemetry(
    val openingHookScore: Int = 0,
    val structureScore: Int = 0,
    val closingImpactScore: Int = 0,
    val mentalAgilityScore: Int = 0,
    val mentorCoaching: String = "",
    val upgradedExample: String = ""
)

class OratoriaViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ExerciseRepository

    init {
        val database = AppDatabase.getDatabase(application)
        repository = ExerciseRepository(database.exerciseAttemptDao())
    }

    val exerciseHistory: StateFlow<List<ExerciseAttempt>> = repository.getAllAttempts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- Gemini 3.8 Flash Models via Firebase AI Logic ---
    private val debateRoundSchema = Schema.obj(
        properties = mapOf(
            "opponentReply" to Schema.string(
                description = "La réplica directa en primera persona del contrincante elegido en español (2 a 3 oraciones punzantes y realistas)."
            ),
            "tacticalTip" to Schema.string(
                description = "Consejo táctico del mentor AISO basado en 'Los secretos del orador exitoso' para ganar el próximo turno (1 a 2 oraciones)."
            ),
            "persuasionScore" to Schema.integer(description = "Puntaje de persuasión del usuario de 0 a 100"),
            "logicScore" to Schema.integer(description = "Puntaje de solidez lógica y evidencia del usuario de 0 a 100"),
            "composureScore" to Schema.integer(description = "Puntaje de temple escénico y serenidad del usuario de 0 a 100"),
            "roundWinner" to Schema.string(description = "USER, OPPONENT o TIE según quién dominó este intercambio"),
            "verdictSummary" to Schema.string(description = "Si es el turno final, veredicto completo del debate; de lo contrario cadena vacía.")
        )
    )

    private val impromptuEvalSchema = Schema.obj(
        properties = mapOf(
            "mentorReply" to Schema.string(
                description = "Respuesta del mentor AISO evaluando este paso o discurso improvisado y guiando al siguiente acto en español."
            ),
            "upgradedExample" to Schema.string(
                description = "Versión elevada y pulida por AISO IA de lo que acaba de decir el usuario para que vea cómo suena con impacto magistral."
            ),
            "openingHookScore" to Schema.integer(description = "Puntaje de gancho inicial de 0 a 100"),
            "structureScore" to Schema.integer(description = "Puntaje de estructura y coherencia de 0 a 100"),
            "closingImpactScore" to Schema.integer(description = "Puntaje de fuerza de cierre y llamado a la acción de 0 a 100"),
            "mentalAgilityScore" to Schema.integer(description = "Puntaje de agilidad mental y creatividad de 0 a 100")
        )
    )

    private val debateAiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = debateRoundSchema
            }
        )
    }

    private val impromptuAiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = impromptuEvalSchema
            }
        )
    }

    // --- Quiz State ---
    private val _lessons = MutableStateFlow(aisoLessons)
    val lessons: StateFlow<List<Lesson>> = _lessons.asStateFlow()

    private val _currentLesson = MutableStateFlow<Lesson?>(null)
    val currentLesson: StateFlow<Lesson?> = _currentLesson.asStateFlow()

    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()

    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()

    private val _isQuizFinished = MutableStateFlow(false)
    val isQuizFinished: StateFlow<Boolean> = _isQuizFinished.asStateFlow()

    private val _selectedOptionIndex = MutableStateFlow<Int?>(null)
    val selectedOptionIndex: StateFlow<Int?> = _selectedOptionIndex.asStateFlow()

    private val _isAnswerChecked = MutableStateFlow(false)
    val isAnswerChecked: StateFlow<Boolean> = _isAnswerChecked.asStateFlow()

    private val _completedLessons = MutableStateFlow<Set<String>>(emptySet())
    val completedLessons: StateFlow<Set<String>> = _completedLessons.asStateFlow()

    // --- Technique Practice State & Gemini 3.8 Flash Workshop Models ---
    private val techniqueEvalSchema = Schema.obj(
        properties = mapOf(
            "formulaFidelityScore" to Schema.integer(
                description = "Puntaje de 0 a 100 según qué tan fielmente aplicó todos los pasos de la fórmula de la técnica."
            ),
            "persuasiveImpactScore" to Schema.integer(
                description = "Puntaje de 0 a 100 de impacto persuasivo y conexión emocional con el auditorio."
            ),
            "clarityScore" to Schema.integer(
                description = "Puntaje de 0 a 100 de claridad, ritmo y estructura."
            ),
            "mentorFeedback" to Schema.string(
                description = "Retroalimentación paso a paso en español evaluando cómo aplicó cada elemento de la fórmula de la técnica según 'Los secretos del orador exitoso'."
            ),
            "upgradedMasterVersion" to Schema.string(
                description = "Versión magistral pulida por AISO IA del mismo discurso del usuario aplicando la fórmula con máxima elocuencia."
            )
        )
    )

    private val customExampleSchema = Schema.obj(
        properties = mapOf(
            "customExampleText" to Schema.string(
                description = "Ejemplo completo de discurso en español adaptado a la profesión o tema solicitado, aplicando estrictamente la fórmula de la técnica."
            ),
            "stepBreakdown" to Schema.string(
                description = "Breve desglose numerado de cómo se aplicó cada paso de la fórmula en este ejemplo personalizado."
            )
        )
    )

    private val techniqueEvalAiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = techniqueEvalSchema
            }
        )
    }

    private val customExampleAiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = customExampleSchema
            }
        )
    }

    private val _currentTechnique = MutableStateFlow<Technique?>(null)
    val currentTechnique: StateFlow<Technique?> = _currentTechnique.asStateFlow()

    private val _aiFeedback = MutableStateFlow<String?>(null)
    val aiFeedback: StateFlow<String?> = _aiFeedback.asStateFlow()

    private val _upgradedTechniqueExample = MutableStateFlow<String?>(null)
    val upgradedTechniqueExample: StateFlow<String?> = _upgradedTechniqueExample.asStateFlow()

    private val _customProfessionExample = MutableStateFlow<String?>(null)
    val customProfessionExample: StateFlow<String?> = _customProfessionExample.asStateFlow()

    private val _customProfessionBreakdown = MutableStateFlow<String?>(null)
    val customProfessionBreakdown: StateFlow<String?> = _customProfessionBreakdown.asStateFlow()

    private val _isGeneratingCustomExample = MutableStateFlow(false)
    val isGeneratingCustomExample: StateFlow<Boolean> = _isGeneratingCustomExample.asStateFlow()

    private val _isEvaluatingTechnique = MutableStateFlow(false)
    val isEvaluatingTechnique: StateFlow<Boolean> = _isEvaluatingTechnique.asStateFlow()

    private val _completedTechniques = MutableStateFlow<Set<String>>(emptySet())
    val completedTechniques: StateFlow<Set<String>> = _completedTechniques.asStateFlow()

    private val _voiceMetrics = MutableStateFlow<VoiceMetrics?>(null)
    val voiceMetrics: StateFlow<VoiceMetrics?> = _voiceMetrics.asStateFlow()

    fun startTechniquePractice(technique: Technique) {
        _currentTechnique.value = technique
        _aiFeedback.value = null
        _upgradedTechniqueExample.value = null
        _customProfessionExample.value = null
        _customProfessionBreakdown.value = null
        _voiceMetrics.value = null
    }

    fun generateCustomTechniqueExample(professionOrTopic: String) {
        val technique = _currentTechnique.value ?: return
        if (professionOrTopic.isBlank() || _isGeneratingCustomExample.value) return
        _isGeneratingCustomExample.value = true

        viewModelScope.launch {
            try {
                val formulaSteps = technique.formula.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString("\n")
                val prompt = """
                    Eres AISO IA, autor y mentor de "Los secretos del orador exitoso".
                    Redacta un ejemplo vibrante, realista y listo para pronunciar en el escenario aplicando la técnica: "${technique.name}" (${technique.purpose}).
                    - Profesión, sector o tema del usuario: "$professionOrTopic"
                    - Fórmula exacta que debes cumplir paso a paso:
                    $formulaSteps
                """.trimIndent()

                val response = withTimeout(35_000L) {
                    customExampleAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Empty custom example response")
                val json = JSONObject(rawJson)

                _customProfessionExample.value = json.optString("customExampleText", "").ifBlank {
                    technique.example
                }
                _customProfessionBreakdown.value = json.optString("stepBreakdown", "")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OratoriaVM", "Fallback in generateCustomTechniqueExample", e)
                val stepsSummary = technique.formula.mapIndexed { index, step ->
                    "Paso ${index + 1}: $step"
                }.joinToString(" → ")
                _customProfessionExample.value =
                    "En el ámbito de $professionOrTopic, imaginen el impacto de aplicar '${technique.name}': ${technique.example}"
                _customProfessionBreakdown.value = "Fórmula aplicada ($stepsSummary) adaptada a $professionOrTopic."
            } finally {
                _isGeneratingCustomExample.value = false
            }
        }
    }

    fun evaluateTechniquePractice(text: String) {
        if (text.isBlank()) return
        _isEvaluatingTechnique.value = true
        _aiFeedback.value = null
        _upgradedTechniqueExample.value = null
        _voiceMetrics.value = null
        viewModelScope.launch {
            try {
                val technique = _currentTechnique.value ?: return@launch
                val formulaText = technique.formula.mapIndexed { idx, s -> "${idx + 1}. $s" }.joinToString("\n")

                val prompt = """
                    Eres AISO IA, mentor experto del libro "Los secretos del orador exitoso".
                    Evalúa la práctica del usuario para la técnica: "${technique.name}" (Tipo: ${technique.type}).
                    - Propósito de la técnica: ${technique.purpose}
                    - Fórmula obligatoria paso a paso:
                    $formulaText
                    - Discurso escrito o dictado por el usuario: "$text"

                    INSTRUCCIONES:
                    1. Evalúa de 0 a 100: formulaFidelityScore, persuasiveImpactScore y clarityScore.
                    2. En "mentorFeedback", analiza qué pasos de la fórmula cumplió con éxito y cuál puede potenciar.
                    3. En "upgradedMasterVersion", reescribe el discurso del usuario manteniendo su mismo tema pero elevándolo a nivel Maestro Orador AISO cumpliendo todos los pasos de la fórmula.
                """.trimIndent()

                val response = withTimeout(40_000L) {
                    techniqueEvalAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Empty technique eval response")
                val json = JSONObject(rawJson)

                val fidelity = json.optInt("formulaFidelityScore", 85).coerceIn(0, 100)
                val impact = json.optInt("persuasiveImpactScore", 86).coerceIn(0, 100)
                val clarity = json.optInt("clarityScore", 88).coerceIn(0, 100)
                val feedback = json.optString("mentorFeedback", "")
                val upgraded = json.optString("upgradedMasterVersion", "")

                val fullFeedbackText = if (upgraded.isNotBlank()) {
                    "$feedback\n\n✨ Versión Maestra AISO:\n\"$upgraded\""
                } else {
                    feedback
                }

                _aiFeedback.value = fullFeedbackText
                _upgradedTechniqueExample.value = upgraded

                repository.insertAttempt(
                    ExerciseAttempt(
                        exerciseId = technique.id,
                        userText = text,
                        aiFeedback = fullFeedbackText
                    )
                )

                _voiceMetrics.value = VoiceMetrics(
                    pace = fidelity / 100f,
                    clarity = clarity / 100f,
                    sentiment = impact / 100f
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OratoriaVM", "Fallback in evaluateTechniquePractice", e)
                val technique = _currentTechnique.value ?: return@launch
                val aiText = com.example.util.AisoOfflineEngine.evaluateTechnique(
                    techniqueName = technique.name,
                    formula = technique.formula,
                    userText = text
                )
                _aiFeedback.value = aiText
                repository.insertAttempt(
                    ExerciseAttempt(
                        exerciseId = technique.id,
                        userText = text,
                        aiFeedback = aiText
                    )
                )
                _voiceMetrics.value = VoiceMetrics(
                    pace = 0.86f,
                    clarity = 0.90f,
                    sentiment = 0.88f
                )
            } finally {
                _isEvaluatingTechnique.value = false
            }
        }
    }

    fun evaluateTechniquePracticeWithAudio(audioBytes: ByteArray, textFallback: String? = null) {
        val technique = _currentTechnique.value ?: return
        val effectiveText = textFallback?.takeIf { it.isNotBlank() }
            ?: "Práctica hablada en vivo aplicando la fórmula de ${technique.name}: ${technique.formula.joinToString(", ")}"
        evaluateTechniquePractice(effectiveText)
    }

    fun completeCurrentTechnique() {
        val technique = _currentTechnique.value
        if (technique != null) {
            _completedTechniques.value = _completedTechniques.value + technique.id
        }
    }

    fun clearTechnique() {
        _currentTechnique.value = null
        _aiFeedback.value = null
        _upgradedTechniqueExample.value = null
        _customProfessionExample.value = null
        _customProfessionBreakdown.value = null
    }

    fun startLesson(lesson: Lesson) {
        _currentLesson.value = lesson
        _currentQuestionIndex.value = 0
        _score.value = 0
        _isQuizFinished.value = false
        _selectedOptionIndex.value = null
        _isAnswerChecked.value = false
    }

    fun selectOption(index: Int) {
        if (!_isAnswerChecked.value) {
            _selectedOptionIndex.value = index
        }
    }

    fun checkAnswer() {
        if (_selectedOptionIndex.value != null && !_isAnswerChecked.value) {
            val lesson = _currentLesson.value ?: return
            val currentQuestion = lesson.questions[_currentQuestionIndex.value]
            if (_selectedOptionIndex.value == currentQuestion.correctAnswerIndex) {
                _score.value += 1
            }
            _isAnswerChecked.value = true
        }
    }

    fun nextQuestion() {
        val lesson = _currentLesson.value ?: return
        if (_currentQuestionIndex.value < lesson.questions.size - 1) {
            _currentQuestionIndex.value += 1
            _selectedOptionIndex.value = null
            _isAnswerChecked.value = false
        } else {
            _isQuizFinished.value = true
            _completedLessons.value = _completedLessons.value + lesson.id
        }
    }

    fun clearLesson() {
        _currentLesson.value = null
    }

    // --- Speech Evaluation State ---
    private val _exercises = MutableStateFlow(sampleExercises)
    val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

    private val _selectedExercise = MutableStateFlow<Exercise?>(null)
    val selectedExercise: StateFlow<Exercise?> = _selectedExercise.asStateFlow()

    private val _feedbackState = MutableStateFlow<FeedbackState>(FeedbackState.Idle)
    val feedbackState: StateFlow<FeedbackState> = _feedbackState.asStateFlow()

    fun selectExercise(exercise: Exercise) {
        _selectedExercise.value = exercise
        _feedbackState.value = FeedbackState.Idle
    }

    fun clearSelection() {
        _selectedExercise.value = null
        _feedbackState.value = FeedbackState.Idle
    }

    // =========================================================================
    // 1. LIVE DEBATE STATE & REAL GEMINI 3.8 FLASH ENGINE
    // =========================================================================
    private val _isLiveDebateActive = MutableStateFlow(false)
    val isLiveDebateActive: StateFlow<Boolean> = _isLiveDebateActive.asStateFlow()

    private val _debateTopic = MutableStateFlow("")
    val debateTopic: StateFlow<String> = _debateTopic.asStateFlow()

    private val _debateStance = MutableStateFlow("A FAVOR")
    val debateStance: StateFlow<String> = _debateStance.asStateFlow()

    private val _selectedDebateOpponent = MutableStateFlow(debateOpponents.first())
    val selectedDebateOpponent: StateFlow<DebateOpponentProfile> = _selectedDebateOpponent.asStateFlow()

    private val _debateMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val debateMessages: StateFlow<List<ChatMessage>> = _debateMessages.asStateFlow()

    private val _debateMetrics = MutableStateFlow(DebateRoundMetrics())
    val debateMetrics: StateFlow<DebateRoundMetrics> = _debateMetrics.asStateFlow()

    private val _debateRound = MutableStateFlow(1)
    val debateRound: StateFlow<Int> = _debateRound.asStateFlow()

    private val _isDebateLoading = MutableStateFlow(false)
    val isDebateLoading: StateFlow<Boolean> = _isDebateLoading.asStateFlow()

    private val _debateFinished = MutableStateFlow(false)
    val debateFinished: StateFlow<Boolean> = _debateFinished.asStateFlow()

    private val debateTopicsPool = listOf(
        "Prohibir completamente el uso de redes sociales en menores de 18 años",
        "Sustituir los exámenes universitarios tradicionales por defensas orales en vivo ante jurados",
        "Hacer obligatoria la jornada laboral de 4 días sin reducción salarial por ley",
        "Reemplazar a los jueces humanos por sistemas de Inteligencia Artificial en tribunales comerciales",
        "Imponer un límite máximo a la automatización con IA para proteger el empleo joven",
        "Eliminar el dinero en efectivo al 100% y adoptar únicamente pagos digitales trazables",
        "Exigir una certificación de oratoria, ética e inteligencia emocional para ocupar cargos públicos",
        "Regular con impuestos especiales a las empresas cuyos empleados trabajen más de 40 horas semanales"
    )

    fun selectDebateOpponent(opponent: DebateOpponentProfile) {
        _selectedDebateOpponent.value = opponent
    }

    fun setDebateStance(stance: String) {
        _debateStance.value = stance
    }

    fun setCustomDebateTopic(customTopic: String) {
        if (customTopic.isBlank()) return
        startLiveDebate(customTopic = customTopic.trim())
    }

    fun startLiveDebate(customTopic: String? = null) {
        val chosenTopic = customTopic?.takeIf { it.isNotBlank() } ?: debateTopicsPool.random()
        val opponent = _selectedDebateOpponent.value
        val stance = _debateStance.value

        _debateTopic.value = chosenTopic
        _isLiveDebateActive.value = true
        _debateFinished.value = false
        _debateRound.value = 1
        _debateMetrics.value = DebateRoundMetrics(
            persuasionScore = 75,
            logicScore = 75,
            composureScore = 85,
            userDominancePercent = 50,
            tacticalTip = opponent.secretWeakness
        )
        _debateMessages.value = listOf(
            ChatMessage(
                "${opponent.emoji} ${opponent.name}: \"Bienvenido a la Arena de Debate AISO. Hoy debatiremos sobre: '$chosenTopic'. Veo que defiendes la postura $stance. Te escucho: abre con tu argumento más sólido si crees que puedes sostenerlo con hechos.\"",
                isFromUser = false
            )
        )
    }

    fun stopLiveDebate() {
        _isLiveDebateActive.value = false
        _debateMessages.value = emptyList()
        _debateTopic.value = ""
        _debateFinished.value = false
    }

    fun sendDebateMessage(userMessageText: String, forceFinalVerdict: Boolean = false) {
        if (userMessageText.isBlank() || _isDebateLoading.value) return
        val newUserMessage = ChatMessage(userMessageText.trim(), isFromUser = true)
        _debateMessages.value = _debateMessages.value + newUserMessage
        _isDebateLoading.value = true

        viewModelScope.launch {
            try {
                val turnCount = _debateMessages.value.count { it.isFromUser }
                val isFinalRound = forceFinalVerdict || turnCount >= 4
                val opponent = _selectedDebateOpponent.value
                val stance = _debateStance.value
                val historyText = _debateMessages.value.takeLast(6).joinToString("\n") {
                    if (it.isFromUser) "Orador ($stance): ${it.text}" else "Contrincante: ${it.text}"
                }

                val prompt = """
                    Eres ${opponent.name} (${opponent.title}: ${opponent.styleDescription}) y también el juez experto AISO IA del libro "Los secretos del orador exitoso".
                    - Tema del debate: "${_debateTopic.value}"
                    - Postura del usuario: $stance
                    - Ronda actual: $turnCount de 4 ${if (isFinalRound) "(RONDA FINAL - INCLUYE VEREDICTO)" else ""}
                    - Historial reciente:
                    $historyText
                    - Último argumento del usuario: "$userMessageText"

                    INSTRUCCIONES:
                    1. En "opponentReply", responde en primera persona como ${opponent.name} refutando o poniendo a prueba el argumento del usuario con agudeza y realismo (2 a 3 oraciones).
                    2. Evalúa honestamente el argumento del usuario de 0 a 100 en "persuasionScore", "logicScore" y "composureScore" (si el argumento es muy corto, vago o agresivo, baja el puntaje; si usa datos, estructura A.V.R., Puente Retórico o ejemplos claros, súbelo).
                    3. En "tacticalTip", dale una recomendación concreta del libro "Los secretos del orador exitoso" para su siguiente intervención.
                    4. Si es la ronda final ($isFinalRound), redacta en "verdictSummary" un veredicto ejecutivo destacando quién ganó el debate, su mayor fortaleza retórica y qué técnica debe pulir.
                """.trimIndent()

                val response = withTimeout(40_000L) {
                    debateAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Respuesta vacía en debate IA")
                val json = JSONObject(rawJson)

                val opponentReply = json.optString("opponentReply", "").ifBlank {
                    "Tu argumento es interesante, pero carece de evidencia verificable para sostener su impacto real."
                }
                val tacticalTip = json.optString("tacticalTip", opponent.secretWeakness)
                val persuasion = json.optInt("persuasionScore", 80).coerceIn(0, 100)
                val logic = json.optInt("logicScore", 78).coerceIn(0, 100)
                val composure = json.optInt("composureScore", 84).coerceIn(0, 100)
                val winner = json.optString("roundWinner", "TIE")
                val verdict = json.optString("verdictSummary", "")

                val avgScore = (persuasion + logic + composure) / 3
                val newDominance = ((_debateMetrics.value.userDominancePercent + avgScore) / 2).coerceIn(15, 92)

                _debateMetrics.value = DebateRoundMetrics(
                    persuasionScore = persuasion,
                    logicScore = logic,
                    composureScore = composure,
                    userDominancePercent = newDominance,
                    tacticalTip = tacticalTip,
                    lastRoundWinner = winner,
                    verdictSummary = verdict
                )

                val formattedBotMessage = buildString {
                    append("${opponent.emoji} ${opponent.name}: \"$opponentReply\"")
                    if (tacticalTip.isNotBlank()) {
                        append("\n\n🛡️ Tip Táctico AISO: $tacticalTip")
                    }
                    if (isFinalRound && verdict.isNotBlank()) {
                        append("\n\n🏆 VEREDICTO FINAL AISO:\n$verdict")
                    }
                }

                _debateRound.value = (turnCount + 1).coerceAtMost(4)
                if (isFinalRound) {
                    _debateFinished.value = true
                }
                _debateMessages.value = _debateMessages.value + ChatMessage(formattedBotMessage, isFromUser = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OratoriaVM", "Fallback in sendDebateMessage", e)
                val turnCount = _debateMessages.value.count { it.isFromUser }
                val (offlineText, isFinished) = com.example.util.AisoOfflineEngine.evaluateDebateResponse(
                    topic = _debateTopic.value,
                    userText = userMessageText,
                    turnCount = turnCount
                )
                if (isFinished || forceFinalVerdict) _debateFinished.value = true
                _debateMessages.value = _debateMessages.value + ChatMessage(offlineText, isFromUser = false)
            } finally {
                _isDebateLoading.value = false
            }
        }
    }

    // =========================================================================
    // 2. IMPROMPTU SPEECH STATE & REAL GEMINI 3.8 FLASH ENGINE
    // =========================================================================
    private val _isImpromptuActive = MutableStateFlow(false)
    val isImpromptuActive: StateFlow<Boolean> = _isImpromptuActive.asStateFlow()

    private val _impromptuTopic = MutableStateFlow("")
    val impromptuTopic: StateFlow<String> = _impromptuTopic.asStateFlow()

    private val _impromptuCategory = MutableStateFlow("Liderazgo")
    val impromptuCategory: StateFlow<String> = _impromptuCategory.asStateFlow()

    private val _impromptuChallengeWords = MutableStateFlow<List<String>>(emptyList())
    val impromptuChallengeWords: StateFlow<List<String>> = _impromptuChallengeWords.asStateFlow()

    private val _impromptuCurrentStep = MutableStateFlow(1) // 1: Gancho, 2: Cuerpo/Historia, 3: Cierre
    val impromptuCurrentStep: StateFlow<Int> = _impromptuCurrentStep.asStateFlow()

    private val _impromptuTelemetry = MutableStateFlow(ImpromptuTelemetry())
    val impromptuTelemetry: StateFlow<ImpromptuTelemetry> = _impromptuTelemetry.asStateFlow()

    private val _impromptuMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val impromptuMessages: StateFlow<List<ChatMessage>> = _impromptuMessages.asStateFlow()

    private val _isImpromptuLoading = MutableStateFlow(false)
    val isImpromptuLoading: StateFlow<Boolean> = _isImpromptuLoading.asStateFlow()

    private val _impromptuFinished = MutableStateFlow(false)
    val impromptuFinished: StateFlow<Boolean> = _impromptuFinished.asStateFlow()

    private val impromptuTopicsByCategory = mapOf(
        "Liderazgo" to listOf(
            "Cómo inspirar a un equipo cansado en medio de una crisis",
            "La diferencia entre tener autoridad formal y tener liderazgo moral",
            "Por qué saber escuchar vale más que hablar fuerte en los negocios",
            "La decisión más difícil que define a un verdadero líder"
        ),
        "Storytelling" to listOf(
            "El fracaso que se convirtió en mi mayor maestro de vida",
            "Una conversación de dos minutos que cambió mi forma de pensar",
            "Lo que aprendí la primera vez que sentí miedo frente a un grupo",
            "Si pudiera darle un solo consejo a mi yo de hace diez años"
        ),
        "Filosofía" to listOf(
            "¿Qué nos hace verdaderamente irreemplazables en la era de la Inteligencia Artificial?",
            "El valor del silencio en un mundo lleno de ruido digital",
            "¿El éxito es cuestión de disciplina diaria o de aprovechar oportunidades?",
            "Por qué las grandes ideas mueren si no encuentran una voz valiente"
        ),
        "Ventas & Pitch" to listOf(
            "Convence a un inversionista escéptico en 60 segundos de apoyar tu visión",
            "Por qué las personas no compran productos, sino transformación y confianza",
            "Cómo defender el valor de tu trabajo cuando te dicen que 'es muy caro'",
            "Presenta una solución innovadora para ahorrar 2 horas al día a cualquier profesional"
        )
    )

    private val challengeWordsBank = listOf(
        listOf("Faro", "Adrenalina", "Puente"),
        listOf("Reloj", "Tormenta", "Semilla"),
        listOf("Espejo", "Brújula", "Horizonte"),
        listOf("Fuego", "Raíz", "Escenario"),
        listOf("Silencio", "Diamante", "Vuelo"),
        listOf("Latido", "Cima", "Ancla")
    )

    fun setImpromptuCategory(category: String) {
        _impromptuCategory.value = category
        startImpromptuSpeech(category = category)
    }

    fun startImpromptuSpeech(category: String = _impromptuCategory.value, customTopic: String? = null) {
        val list = impromptuTopicsByCategory[category] ?: impromptuTopicsByCategory.values.flatten()
        val chosenTopic = customTopic?.takeIf { it.isNotBlank() } ?: list.random()
        val chosenWords = challengeWordsBank.random()

        _impromptuTopic.value = chosenTopic
        _impromptuChallengeWords.value = chosenWords
        _impromptuCurrentStep.value = 1
        _impromptuTelemetry.value = ImpromptuTelemetry()
        _impromptuMessages.value = emptyList()
        _isImpromptuActive.value = true
        _impromptuFinished.value = false

        _impromptuMessages.value = listOf(
            ChatMessage(
                "🎙️ Reto de Improvisación AISO ($category):\n\"$chosenTopic\"\n\n" +
                    "✨ Palabras comodín opcionales para entrenar agilidad mental: ${chosenWords.joinToString(" • ")}\n\n" +
                    "Paso 1 de 3 (Gancho Magnético): Abre con una pregunta retórica, dato impactante o micro-historia que capture la atención en los primeros 10 segundos.",
                isFromUser = false
            )
        )
    }

    fun stopImpromptuSpeech() {
        _isImpromptuActive.value = false
        _impromptuMessages.value = emptyList()
        _impromptuTopic.value = ""
        _impromptuFinished.value = false
    }

    fun sendImpromptuMessage(userMessageText: String, isFullTimedChallenge: Boolean = false) {
        if (userMessageText.isBlank() || _isImpromptuLoading.value) return
        val newUserMessage = ChatMessage(userMessageText.trim(), isFromUser = true)
        _impromptuMessages.value = _impromptuMessages.value + newUserMessage
        _isImpromptuLoading.value = true

        viewModelScope.launch {
            try {
                val turnCount = _impromptuMessages.value.count { it.isFromUser }
                val isFinalStep = isFullTimedChallenge || turnCount >= 3
                val challengeWords = _impromptuChallengeWords.value
                val usedWords = challengeWords.filter { word ->
                    userMessageText.contains(word, ignoreCase = true)
                }

                val stepLabel = when {
                    isFullTimedChallenge -> "Discurso Improvisado Completo contra reloj"
                    turnCount == 1 -> "Acto 1: Apertura y Gancho Magnético"
                    turnCount == 2 -> "Acto 2: Cuerpo, Argumento e Historia (Trinidad de la Influencia)"
                    else -> "Acto 3: Cierre Memorable y Llamado a la Acción"
                }

                val prompt = """
                    Eres AISO IA, mentor de improvisación oratoria basado en el libro "Los secretos del orador exitoso".
                    - Tema improvisado: "${_impromptuTopic.value}"
                    - Etapa actual: $stepLabel
                    - Palabras comodín propuestas: ${challengeWords.joinToString(", ")} (Integradas en este turno: ${usedWords.joinToString(", ").ifBlank { "ninguna aún" }})
                    - Intervención del orador: "$userMessageText"

                    INSTRUCCIONES:
                    1. Evalúa de 0 a 100: openingHookScore, structureScore, closingImpactScore y mentalAgilityScore.
                    2. En "mentorReply", ofrece feedback específico sobre lo que acaba de decir y ${if (!isFinalStep) "pídele el siguiente acto (${if (turnCount == 1) "Acto 2: Cuerpo con una historia o dato" else "Acto 3: Cierre memorable con llamado a la acción"})" else "entrega la evaluación final de su discurso improvisado"}.
                    3. En "upgradedExample", reescribe o eleva el fragmento del usuario con un estilo oratorio magistral para que pueda compararlo y aprender.
                """.trimIndent()

                val response = withTimeout(40_000L) {
                    impromptuAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Respuesta vacía en improvisación IA")
                val json = JSONObject(rawJson)

                val mentorReply = json.optString("mentorReply", "")
                val upgradedExample = json.optString("upgradedExample", "")
                val hookScore = json.optInt("openingHookScore", 82).coerceIn(0, 100)
                val structScore = json.optInt("structureScore", 80).coerceIn(0, 100)
                val closeScore = json.optInt("closingImpactScore", if (isFinalStep) 85 else 75).coerceIn(0, 100)
                val agilityScore = json.optInt("mentalAgilityScore", 84).coerceIn(0, 100)

                _impromptuTelemetry.value = ImpromptuTelemetry(
                    openingHookScore = hookScore,
                    structureScore = structScore,
                    closingImpactScore = closeScore,
                    mentalAgilityScore = agilityScore,
                    mentorCoaching = mentorReply,
                    upgradedExample = upgradedExample
                )

                val formattedBotMessage = buildString {
                    append(mentorReply)
                    if (upgradedExample.isNotBlank()) {
                        append("\n\n✨ Versión Elevada AISO:\n\"$upgradedExample\"")
                    }
                }

                _impromptuCurrentStep.value = (turnCount + 1).coerceAtMost(3)
                if (isFinalStep) {
                    _impromptuFinished.value = true
                }
                _impromptuMessages.value = _impromptuMessages.value + ChatMessage(formattedBotMessage, isFromUser = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("OratoriaVM", "Fallback in sendImpromptuMessage", e)
                val turnCount = _impromptuMessages.value.count { it.isFromUser }
                val (offlineText, isFinished) = com.example.util.AisoOfflineEngine.evaluateImpromptuResponse(
                    topic = _impromptuTopic.value,
                    userText = userMessageText,
                    turnCount = turnCount
                )
                _impromptuCurrentStep.value = (turnCount + 1).coerceAtMost(3)
                if (isFinished || isFullTimedChallenge) _impromptuFinished.value = true
                _impromptuMessages.value = _impromptuMessages.value + ChatMessage(offlineText, isFromUser = false)
            } finally {
                _isImpromptuLoading.value = false
            }
        }
    }

    fun submitSpeech(speechText: String) {
        val exercise = _selectedExercise.value ?: return
        if (speechText.isBlank()) return

        _feedbackState.value = FeedbackState.Loading
        viewModelScope.launch {
            try {
                val cachedFeedback = repository.getCachedFeedback(exercise.id, speechText)
                if (cachedFeedback != null) {
                    _feedbackState.value = FeedbackState.Success(cachedFeedback.aiFeedback)
                    return@launch
                }

                val offlineText = com.example.util.AisoOfflineEngine.evaluateExerciseSpeech(
                    title = exercise.title,
                    description = exercise.description,
                    speechText = speechText
                )

                var finalText = offlineText
                if (com.example.network.GeminiClient.isApiKeyConfigured()) {
                    val prompt = """
                        Evalúa el siguiente discurso para el ejercicio "${exercise.title}" (${exercise.description}).
                        Discurso del usuario: "$speechText"
                        Ofrece retroalimentación estructurada (Fortalezas, Uso de Técnicas del libro 'Los secretos del orador exitoso', y Sugerencia de Mejora) en máximo 6 líneas.
                    """.trimIndent()
                    val aiResp = com.example.network.GeminiClient.chat(
                        contents = listOf(com.example.network.Content(role = "user", parts = listOf(com.example.network.Part(text = prompt)))),
                        systemPrompt = "Eres AISO IA, mentor de oratoria."
                    )
                    if (!aiResp.startsWith("Error:") && aiResp.isNotBlank()) {
                        finalText = aiResp
                    }
                }

                repository.insertAttempt(
                    ExerciseAttempt(
                        exerciseId = exercise.id,
                        userText = speechText,
                        aiFeedback = finalText
                    )
                )
                _feedbackState.value = FeedbackState.Success(finalText)
            } catch (e: Exception) {
                val offlineText = com.example.util.AisoOfflineEngine.evaluateExerciseSpeech(
                    title = exercise.title,
                    description = exercise.description,
                    speechText = speechText
                )
                _feedbackState.value = FeedbackState.Success(offlineText)
            }
        }
    }
}
