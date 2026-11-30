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

private const val TAG = "GeopoliticsViewModel"

data class GeopoliticalDilemma(
    val id: String,
    val phaseTitle: String,
    val intelligenceBrief: String,
    val situationQuestion: String,
    val options: List<String>,
    val bestStrategicIndex: Int,
    val consequenceAndReality: String
)

data class PressConferenceChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelPressStatement: String
)

data class GeopoliticalScenario(
    val title: String,
    val perspectiveLevel: String,
    val roleBriefing: String,
    val keyDrivers: List<String>,
    val dilemmas: List<GeopoliticalDilemma>,
    val pressChallenge: PressConferenceChallenge,
    val isFromCloudAi: Boolean = true
)

data class CrisisChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class PressConferenceEvaluation(
    val spokenText: String,
    val clarityScorePercent: Int,
    val matchedConcepts: List<Pair<String, Boolean>>,
    val missingFactorFeedback: String,
    val aiEvaluationText: String
)

class GeopoliticsViewModel : ViewModel() {

    val perspectiveLevels = listOf(
        "Intuitivo (Ciudadano/Básico)",
        "Estratégico (Líder/Intermedio)",
        "Analista (Geopolítico/Experto)"
    )

    val suggestedScenarios = listOf(
        "🇺🇦 Guerra en Ucrania y negociaciones: Si fueras Ucrania bajo presión militar y diplomática, ¿qué harías?",
        "🇺🇸🇨🇳 Guerra Comercial y Taiwán: Disputa por semiconductores, aranceles y el Pacífico",
        "🌎 América Latina y la nueva Doctrina Monroe: Tensiones regionales, comercio y soberanía",
        "🇮🇷🇮🇱 Medio Oriente en tensión: Alianzas, rutas energéticas y escalada regional",
        "🇪🇺 Europa en la encrucijada: Seguridad, energía y el futuro de la OTAN",
        "🤖 Geopolítica de la IA y Minerales Críticos: La carrera por los recursos del futuro"
    )

    val crisisQuickQuestions = listOf(
        "⚖️ ¿Qué gana realmente cada bando?",
        "💰 ¿Cómo afecta esto a mi bolsillo?",
        "🔥 ¿Qué pasaría si escalara?",
        "🗺️ ¿Qué papel juegan la geografía y los recursos?"
    )

    private val _selectedPerspective = MutableStateFlow("Estratégico (Líder/Intermedio)")
    val selectedPerspective: StateFlow<String> = _selectedPerspective.asStateFlow()

    private val _scenarioQuery = MutableStateFlow(
        "Guerra en Ucrania y negociaciones: Si fueras Ucrania bajo presión militar y diplomática, ¿qué harías?"
    )
    val scenarioQuery: StateFlow<String> = _scenarioQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingEscalation = MutableStateFlow(false)
    val isGeneratingEscalation: StateFlow<Boolean> = _isGeneratingEscalation.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingPress = MutableStateFlow(false)
    val isEvaluatingPress: StateFlow<Boolean> = _isEvaluatingPress.asStateFlow()

    private val _currentScenario = MutableStateFlow(
        buildAdaptiveOfflineScenario(
            topic = "Guerra en Ucrania y negociaciones: Si fueras Ucrania bajo presión militar y diplomática, ¿qué harías?",
            perspective = "Estratégico (Líder/Intermedio)",
            batchSeed = 0
        )
    )
    val currentScenario: StateFlow<GeopoliticalScenario> = _currentScenario.asStateFlow()

    private val _selectedDecisions = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedDecisions: StateFlow<Map<String, Int>> = _selectedDecisions.asStateFlow()

    private val _crisisChatMessages = MutableStateFlow<List<CrisisChatMessage>>(
        listOf(
            CrisisChatMessage(
                id = "crisis_welcome_0",
                isUser = false,
                text = "Bienvenido a la Sala de Crisis. Soy tu Asesor de Inteligencia Geopolítica. Analizamos intereses reales —geografía, energía, cadenas de suministro, seguridad y alianzas (2025-2026)— sin sesgos partidistas. ¿Qué frente estratégico deseas evaluar?"
            )
        )
    )
    val crisisChatMessages: StateFlow<List<CrisisChatMessage>> = _crisisChatMessages.asStateFlow()

    private val _pressEvaluation = MutableStateFlow<PressConferenceEvaluation?>(null)
    val pressEvaluation: StateFlow<PressConferenceEvaluation?> = _pressEvaluation.asStateFlow()

    private var escalationCounter = 0

    private val geopoliticsSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Título claro e inmersivo del escenario geopolítico (2025-2026)"),
                "roleBriefing" to Schema.string("Contexto inmersivo ('Tu Situación Actual') escrito en segunda persona ('Eres el líder de...', 'Tu economía depende de...') explicando qué tienes en juego y 3 presiones reales que enfrentas"),
                "keyDrivers" to Schema.array(
                    items = Schema.string("Causa profunda o interés estratégico real (geografía, recursos, energía, tecnología, seguridad)"),
                    description = "Lista de exactamente 3 causas profundas o intereses ocultos que explican por qué existe este conflicto"
                ),
                "dilemmas" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "phaseTitle" to Schema.string("Título breve de la fase o momento crítico del dilema"),
                            "intelligenceBrief" to Schema.string("Cápsula inductiva previa ('📡 Reporte de Inteligencia: Observa y Deduce') con 2 datos observables reales (rutas comerciales, recursos, presión interna o movimientos del rival) para que el usuario deduzca la jugada más lógica"),
                            "situationQuestion" to Schema.string("El dilema directo en segunda/primera persona bajo presión (ej. '¿Qué orden das ahora desde el gabinete de crisis?')"),
                            "options" to Schema.array(
                                items = Schema.string("Decisión estratégica posible (diplomática, económica, disuasión militar o alianza)"),
                                description = "Exactamente 4 decisiones estratégicas posibles"
                            ),
                            "bestStrategicIndex" to Schema.integer("Índice entre 0 y 3 de la opción más coherente o la que mejor refleja la lógica geopolítica real"),
                            "consequenceAndReality" to Schema.string("Explicación detallada en dos partes: 1) Consecuencias de tu decisión en el tablero, y 2) Qué ocurrió realmente en 2025-2026 y POR QUÉ los líderes actuaron así")
                        )
                    ),
                    description = "Lista de 4 dilemas estratégicos interactivos en orden cronológico o de escalada"
                ),
                "pressChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Reto de Rueda de Prensa para que el usuario explique en 60 segundos con su voz por qué ocurre este conflicto y qué está en juego"),
                        "guidingHint" to Schema.string("Pista breve para estructurar su declaración ante la prensa con objetividad y causas reales"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Factor o concepto geopolítico clave del conflicto"),
                            description = "4 conceptos o factores clave que debería mencionar en la rueda de prensa"
                        ),
                        "modelPressStatement" to Schema.string("Declaración modelo clara, objetiva y estratégica de 3 oraciones")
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
                responseSchema = geopoliticsSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.65f
                responseMimeType = "application/json"
                responseSchema = geopoliticsSchema
            }
        )
    }

    private val advisorTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.6f
            }
        )
    }

    fun selectPerspective(perspective: String) {
        _selectedPerspective.value = perspective
    }

    fun updateScenarioQuery(query: String) {
        _scenarioQuery.value = query
    }

    fun selectDecision(dilemmaId: String, optionIndex: Int) {
        if (_selectedDecisions.value.containsKey(dilemmaId)) return
        _selectedDecisions.value = _selectedDecisions.value + (dilemmaId to optionIndex)
    }

    fun resetDecisions() {
        _selectedDecisions.value = emptyMap()
    }

    fun clearPressEvaluation() {
        _pressEvaluation.value = null
    }

    fun generateGeopoliticalScenario(customTopic: String? = null) {
        val rawTopic = (customTopic ?: _scenarioQuery.value).trim()
            .replace(Regex("^[🇺🇦🇺🇸🇨🇳🌎🇮🇷🇮🇱🇪🇺🤖⚖️💰🔥🗺️]+\\s*"), "")
            .trim()
        val targetTopic = rawTopic.ifBlank {
            "Guerra en Ucrania y negociaciones: Si fueras Ucrania bajo presión militar y diplomática, ¿qué harías?"
        }
        _scenarioQuery.value = targetTopic
        val perspective = _selectedPerspective.value
        escalationCounter = 0

        _isLoading.value = true
        _selectedDecisions.value = emptyMap()
        _pressEvaluation.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildAdaptiveOfflineScenario(targetTopic, perspective, escalationCounter)
                    _currentScenario.value = offline
                    resetCrisisChatForScenario(offline)
                    return@launch
                }

                val prompt = buildGeopoliticsPrompt(
                    targetTopic = targetTopic,
                    perspective = perspective,
                    escalationStage = 1
                )
                val cloudScenario = requestCloudScenario(prompt, targetTopic, perspective)
                if (cloudScenario != null) {
                    _currentScenario.value = cloudScenario
                    resetCrisisChatForScenario(cloudScenario)
                } else {
                    val offline = buildAdaptiveOfflineScenario(targetTopic, perspective, escalationCounter)
                    _currentScenario.value = offline
                    resetCrisisChatForScenario(offline)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando escenario geopolítico", e)
                    val offline = buildAdaptiveOfflineScenario(targetTopic, perspective, escalationCounter)
                    _currentScenario.value = offline
                    resetCrisisChatForScenario(offline)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando escenario geopolítico, usando simulación táctica adaptada", e)
                val offline = buildAdaptiveOfflineScenario(targetTopic, perspective, escalationCounter)
                _currentScenario.value = offline
                resetCrisisChatForScenario(offline)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateNewEscalationDilemmas() {
        if (_isGeneratingEscalation.value || _isLoading.value) return
        val current = _currentScenario.value
        _isGeneratingEscalation.value = true
        escalationCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineEscalation = buildAdaptiveOfflineScenario(
                        topic = current.title,
                        perspective = current.perspectiveLevel,
                        batchSeed = escalationCounter
                    )
                    _currentScenario.value = current.copy(dilemmas = offlineEscalation.dilemmas)
                    _selectedDecisions.value = emptyMap()
                    return@launch
                }

                val previousQuestions = current.dilemmas.joinToString(" | ") { it.situationQuestion }
                val prompt = buildGeopoliticsPrompt(
                    targetTopic = current.title,
                    perspective = current.perspectiveLevel,
                    escalationStage = escalationCounter + 1,
                    avoidDilemmas = previousQuestions
                )

                val newScenario = requestCloudScenario(prompt, current.title, current.perspectiveLevel)
                if (newScenario != null && newScenario.dilemmas.isNotEmpty()) {
                    _currentScenario.value = current.copy(
                        dilemmas = newScenario.dilemmas
                    )
                    _selectedDecisions.value = emptyMap()
                } else {
                    val offlineEscalation = buildAdaptiveOfflineScenario(
                        topic = current.title,
                        perspective = current.perspectiveLevel,
                        batchSeed = escalationCounter
                    )
                    _currentScenario.value = current.copy(dilemmas = offlineEscalation.dilemmas)
                    _selectedDecisions.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineEscalation = buildAdaptiveOfflineScenario(
                        topic = current.title,
                        perspective = current.perspectiveLevel,
                        batchSeed = escalationCounter
                    )
                    _currentScenario.value = current.copy(dilemmas = offlineEscalation.dilemmas)
                    _selectedDecisions.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando nueva escalada geopolítica", e)
                val offlineEscalation = buildAdaptiveOfflineScenario(
                    topic = current.title,
                    perspective = current.perspectiveLevel,
                    batchSeed = escalationCounter
                )
                _currentScenario.value = current.copy(dilemmas = offlineEscalation.dilemmas)
                _selectedDecisions.value = emptyMap()
            } finally {
                _isGeneratingEscalation.value = false
            }
        }
    }

    fun sendCrisisRoomMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[⚖️💰🔥🗺️]+\\s*"), "")
            .trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val current = _currentScenario.value
        val userMsg = CrisisChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderMsg = CrisisChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Analizando inteligencia estratégica..."
        )

        _crisisChatMessages.value = _crisisChatMessages.value + userMsg + placeholderMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres el Asesor Jefe de Inteligencia Geopolítica en la Sala de Crisis para el escenario: "${current.title}" (Perspectiva: ${current.perspectiveLevel}).
                    Contexto actual del líder: ${current.roleBriefing}
                    Causas profundas del conflicto: ${current.keyDrivers.joinToString(" | ")}

                    REGLAS DE ASESORÍA:
                    1. Mantén un tono objetivo, analítico, realista y sin sesgos partidistas.
                    2. Explica intereses tangibles (geografía, rutas marítimas, energía, semiconductores/minerales, inflación, seguridad y alianzas de 2025-2026).
                    3. Habla al usuario como si estuviera al mando en la Sala de Crisis.
                    4. Responde en español claro y directo (máximo 170 palabras).
                """.trimIndent()

                val historyContents = _crisisChatMessages.value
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
                    onChunk = { partial ->
                        _crisisChatMessages.value = _crisisChatMessages.value.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partial) else msg
                        }
                    }
                )

                if (finalResponse.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalResponse)
                    _crisisChatMessages.value = _crisisChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = finalResponse) else msg
                    }
                } else {
                    val fallback = buildOfflineCrisisReply(current, cleanQuestion)
                    _crisisChatMessages.value = _crisisChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineCrisisReply(current, cleanQuestion)
                    _crisisChatMessages.value = _crisisChatMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en Sala de Crisis, usando análisis local", e)
                val fallback = buildOfflineCrisisReply(current, cleanQuestion)
                _crisisChatMessages.value = _crisisChatMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluatePressConferenceSpeech(spokenTranscript: String) {
        val current = _currentScenario.value
        val challenge = current.pressChallenge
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
        val wordCountBonus = (spokenTranscript.split(Regex("\\s+")).size * 2).coerceAtMost(35)
        val baseScore = if (conceptChecks.isNotEmpty()) {
            (((matchedCount.toFloat() / conceptChecks.size) * 65).toInt() + wordCountBonus).coerceIn(30, 100)
        } else {
            75
        }

        val missingFactorText = if (missingConcepts.isEmpty()) {
            "Cubriste todos los vectores estratégicos clave del escenario (${challenge.keyConcepts.joinToString(", ")})."
        } else {
            "Factor clave para reforzar ante la prensa: ${missingConcepts.joinToString(", ")}."
        }

        val initialFeedback = when {
            baseScore >= 85 -> "¡Rueda de prensa sobresaliente! Explicaste con claridad, objetividad y visión de Estado las causas estructurales de «${current.title}»."
            baseScore >= 60 -> "Declaración sólida y bien encaminada. Transmitiste el dilema principal, aunque puedes profundizar en los factores geopolíticos pendientes."
            else -> "Buen primer comunicado ante los medios. Te recomendamos conectar la geografía, la economía y las alianzas reales como en la declaración modelo."
        }

        _pressEvaluation.value = PressConferenceEvaluation(
            spokenText = spokenTranscript,
            clarityScorePercent = baseScore,
            matchedConcepts = conceptChecks,
            missingFactorFeedback = missingFactorText,
            aiEvaluationText = initialFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingPress.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un analista internacional evaluando la Rueda de Prensa (Método Feynman de 60 segundos) del usuario sobre el escenario geopolítico: "${current.title}" (${current.perspectiveLevel}).
                    Causas reales del conflicto: ${current.keyDrivers.joinToString(" | ")}
                    Factores clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Transcripción de la declaración del usuario ante la prensa: "$spokenTranscript"

                    Evalúa en español (máximo 75 palabras) con tono profesional de asesor diplomático:
                    1. Claridad, objetividad y causas reales que logró explicar con acierto.
                    2. Qué factor estructural (económico, geográfico, energético o de seguridad) faltó mencionar o cómo blindar mejor su argumento ante periodistas críticos.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    advisorTextModel.generateContent(prompt)
                }
                val aiText = response.text?.trim().orEmpty()
                if (aiText.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiText)
                    _pressEvaluation.value = _pressEvaluation.value?.copy(
                        aiEvaluationText = aiText
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando Rueda de Prensa con Gemini", e)
            } finally {
                _isEvaluatingPress.value = false
            }
        }
    }

    private fun resetCrisisChatForScenario(scenario: GeopoliticalScenario) {
        _crisisChatMessages.value = listOf(
            CrisisChatMessage(
                id = "crisis_welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "📡 Sala de Crisis activa para «${scenario.title}» [${scenario.perspectiveLevel}]. He cargado tu briefing en primera persona, los 3 motores estructurales del conflicto y ${scenario.dilemmas.size} dilemas tácticos basados en los hechos reales de 2025-2026. ¿Qué vector deseas analizar?"
            )
        )
    }

    private fun buildOfflineCrisisReply(scenario: GeopoliticalScenario, question: String): String {
        val drivers = scenario.keyDrivers.joinToString("\n") { "• $it" }
        return "Analizando «$question» dentro del tablero **${scenario.title}**:\n\n" +
            "**1. Lo que está en juego en tu posición:**\n${scenario.roleBriefing}\n\n" +
            "**2. Motores estructurales (2025-2026):**\n$drivers\n\n" +
            "En geopolítica, los Estados no actúan por simpatía sino por imperativos geográficos, seguridad de suministros y equilibrio de poder. Pon a prueba tu criterio en la pestaña «♟️ Toma el Mando»."
    }

    private fun buildGeopoliticsPrompt(
        targetTopic: String,
        perspective: String,
        escalationStage: Int,
        avoidDilemmas: String = ""
    ): String {
        val avoidClause = if (avoidDilemmas.isNotBlank()) {
            "\n- Es una NUEVA ESCALADA (Fase #$escalationStage). NO repitas ninguno de estos dilemas previos: $avoidDilemmas"
        } else ""

        return """
            Eres un estratega geopolítico e historiador de relaciones internacionales experto en los sucesos globales de 2025-2026.
            El usuario quiere vivir y comprender inductivamente en primera persona este conflicto o suceso global:
            "$targetTopic"
            Rol / Nivel de profundidad elegido: "$perspective" (Escalada #$escalationStage).

            INSTRUCCIONES PEDAGÓGICAS OBLIGATORIAS:
            1. OBJETIVIDAD Y REALISMO: Adopta un tono 100% objetivo, analítico y sin sesgos partidistas. Explica los intereses materiales reales: geografía, cuellos de botella marítimos, energía, semiconductores, minerales críticos, demografía, deuda, seguridad nacional y alianzas.
            2. SEGUNDA PERSONA INMERSIVA: Habla siempre en segunda persona ("Eres el líder de...", "Tu economía depende de...", "Tus reservas energéticas durarán...").
            3. PENSAMIENTO INDUCTIVO PREVIO EN CADA DILEMA ("intelligenceBrief"):
               - Antes de cada pregunta ("situationQuestion"), entrega un "📡 Reporte de Inteligencia: Observa y Deduce" con 2 datos observables reales (ej. rutas comerciales bloqueadas, dependencia de recursos o movimientos del adversario) para que el usuario deduzca cuál es la jugada estratégica más coherente antes de ver las opciones.
            4. COMPARACIÓN CON LA REALIDAD 2025-2026 ("consequenceAndReality"):
               - Divide siempre la explicación de cada dilema en dos partes explícitas:
                 1) Consecuencias en el tablero de la decisión tomada.
                 2) Realidad Histórica (2025-2026): qué ocurrió realmente en el mundo real y POR QUÉ los líderes actuaron así.$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "title": "Título claro del escenario geopolítico",
              "roleBriefing": "Tu Situación Actual en segunda persona: quién eres, qué tienes en juego y las 3 presiones reales e inmediatas que enfrentas en 2025-2026.",
              "keyDrivers": [
                "Causa profunda 1 (geografía, recursos o rutas críticas)",
                "Causa profunda 2 (economía, tecnología o presión interna)",
                "Causa profunda 3 (arquitectura de alianzas y disuasión)"
              ],
              "dilemmas": [
                {
                  "phaseTitle": "Fase 1: Nombre del momento crítico",
                  "intelligenceBrief": "📡 Reporte de Inteligencia: Dato observable 1 + Dato observable 2 que permiten intuir la jugada más racional.",
                  "situationQuestion": "Pregunta directa en primera/segunda persona: ¿Qué orden das ahora?",
                  "options": [
                    "Opción A (vía diplomática / concesión condicional)",
                    "Opción B (presión económica / sanciones o cadenas de suministro)",
                    "Opción C (disuasión militar / movimiento táctico)",
                    "Opción D (alianza estratégica / cobertura multilateral)"
                  ],
                  "bestStrategicIndex": 0,
                  "consequenceAndReality": "1) En tu tablero: [consecuencia directa]. 2) Realidad 2025-2026: [qué ocurrió realmente y por qué los actores tomaron esa decisión]."
                }
              ],
              "pressChallenge": {
                "promptQuestion": "Explica ante la prensa internacional en 60 segundos por qué estalló o se intensificó este conflicto y qué intereses reales están en juego.",
                "guidingHint": "Menciona el factor geográfico/económico clave, la presión de las alianzas y por qué ninguna potencia cede fácilmente.",
                "keyConcepts": ["Factor 1", "Factor 2", "Factor 3", "Factor 4"],
                "modelPressStatement": "Declaración modelo de 3 oraciones clara, neutral y geopolíticamente rigurosa."
              }
            }
        """.trimIndent()
    }

    private suspend fun requestCloudScenario(
        prompt: String,
        targetTopic: String,
        perspective: String
    ): GeopoliticalScenario? {
        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(50_000L) {
                    model.generateContent(prompt)
                }
                val rawJson = response.text?.trim().orEmpty()
                if (rawJson.isNotBlank()) {
                    val parsed = parseScenarioJsonOrNull(rawJson, targetTopic, perspective)
                    if (parsed != null && parsed.dilemmas.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawJson)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado de geopolítica", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado de geopolítica, probando siguiente", e)
            }
        }

        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido siguiendo el esquema de simulación geopolítica solicitado."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseScenarioJsonOrNull(rawChatJson, targetTopic, perspective)
                if (parsed != null && parsed.dilemmas.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para geopolítica", e)
        }

        return null
    }

    private fun parseScenarioJsonOrNull(
        rawInput: String,
        fallbackTopic: String,
        perspective: String
    ): GeopoliticalScenario? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val title = json.optString("title", fallbackTopic).ifBlank { fallbackTopic }
            val roleBriefing = json.optString("roleBriefing").trim()

            val driversJson = json.optJSONArray("keyDrivers")
            val drivers = mutableListOf<String>()
            if (driversJson != null) {
                for (i in 0 until driversJson.length()) {
                    val d = driversJson.optString(i).trim()
                    if (d.isNotBlank()) drivers.add(d)
                }
            }

            val dilemmasJson = json.optJSONArray("dilemmas")
            val dilemmas = mutableListOf<GeopoliticalDilemma>()
            if (dilemmasJson != null) {
                for (i in 0 until dilemmasJson.length()) {
                    val item = dilemmasJson.optJSONObject(i) ?: continue
                    val optsJson = item.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optsJson != null) {
                        for (j in 0 until optsJson.length()) {
                            val opt = optsJson.optString(j).trim()
                            if (opt.isNotBlank()) opts.add(opt)
                        }
                    }
                    val question = item.optString("situationQuestion").trim()
                    val intelBrief = item.optString("intelligenceBrief").trim()
                    if (opts.size >= 2 && question.isNotBlank()) {
                        val bestIdx = item.optInt("bestStrategicIndex", 0).coerceIn(0, opts.size - 1)
                        dilemmas.add(
                            GeopoliticalDilemma(
                                id = "geo_dil_${System.currentTimeMillis()}_$i",
                                phaseTitle = item.optString("phaseTitle", "Dilema Estratégico #${i + 1}").ifBlank { "Dilema Estratégico #${i + 1}" },
                                intelligenceBrief = intelBrief.ifBlank {
                                    "📡 Reporte de Inteligencia: Observa las restricciones de recursos, las alianzas activas y el costo de oportunidad antes de emitir tu orden."
                                },
                                situationQuestion = question,
                                options = opts,
                                bestStrategicIndex = bestIdx,
                                consequenceAndReality = item.optString(
                                    "consequenceAndReality",
                                    "1) Consecuencia estratégica evaluada. 2) En la realidad de 2025-2026, los actores priorizaron la combinación de disuasión y canales diplomáticos pragmáticos."
                                )
                            )
                        )
                    }
                }
            }

            if (dilemmas.isEmpty()) return null

            val adaptiveFallback = buildAdaptiveOfflineScenario(fallbackTopic, perspective, escalationCounter)
            val pressObj = json.optJSONObject("pressChallenge")
            val pressChallenge = if (pressObj != null) {
                val conceptsArray = pressObj.optJSONArray("keyConcepts")
                val concepts = mutableListOf<String>()
                if (conceptsArray != null) {
                    for (k in 0 until conceptsArray.length()) {
                        val c = conceptsArray.optString(k).trim()
                        if (c.isNotBlank()) concepts.add(c)
                    }
                }
                PressConferenceChallenge(
                    promptQuestion = pressObj.optString("promptQuestion").ifBlank { adaptiveFallback.pressChallenge.promptQuestion },
                    guidingHint = pressObj.optString("guidingHint").ifBlank { adaptiveFallback.pressChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { adaptiveFallback.pressChallenge.keyConcepts },
                    modelPressStatement = pressObj.optString("modelPressStatement").ifBlank { adaptiveFallback.pressChallenge.modelPressStatement }
                )
            } else {
                adaptiveFallback.pressChallenge
            }

            GeopoliticalScenario(
                title = title,
                perspectiveLevel = perspective,
                roleBriefing = roleBriefing.ifBlank { adaptiveFallback.roleBriefing },
                keyDrivers = drivers.ifEmpty { adaptiveFallback.keyDrivers },
                dilemmas = dilemmas,
                pressChallenge = pressChallenge,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de escenario geopolítico", e)
            null
        }
    }

    /**
     * Motor táctico local de alta fidelidad para los escenarios 2025-2026 y cualquier conflicto personalizado.
     */
    private fun buildAdaptiveOfflineScenario(
        topic: String,
        perspective: String,
        batchSeed: Int
    ): GeopoliticalScenario {
        val cleanTopic = topic.trim().ifBlank {
            "Guerra en Ucrania y negociaciones: Si fueras Ucrania bajo presión militar y diplomática, ¿qué harías?"
        }
        val lower = cleanTopic.lowercase(Locale("es", "ES"))
        val ts = System.currentTimeMillis() + batchSeed

        return when {
            lower.contains("ucrania") || lower.contains("rusia") || lower.contains("otan") && lower.contains("negociaciones") -> {
                GeopoliticalScenario(
                    title = "🇺🇦 Ucrania 2025-2026: Entre el Frente Militar y la Mesa Diplomática",
                    perspectiveLevel = perspective,
                    roleBriefing = "Estás al mando del Gobierno en Kiev en 2025-2026. Después de años de guerra de desgaste de alta intensidad, tu país enfrenta 3 presiones simultáneas que definen tu supervivencia:\n\n" +
                        "1) Fatiga de suministros externos: Washington presiona por abrir una mesa de negociación rápida mientras Europa intenta aumentar su producción industrial militar pero no logra cubrir toda la brecha a corto plazo.\n" +
                        "2) Desgaste demográfico y energético: Tu red eléctrica e infraestructura crítica sufren ataques constantes con drones y misiles, y necesitas rotar tropas agotadas en un frente de más de 1.000 km.\n" +
                        "3) El dilema territorial vs. garantías reales: Cualquier alto el fuego sin garantías de seguridad blindadas podría ser solo una pausa para que Moscú reagrupe fuerzas.",
                    keyDrivers = listOf(
                        "Geografía y Profundidad Estratégica: Rusia busca controlar el corredor terrestre hacia Crimea y la cuenca industrial del Donbás, además de impedir que la infraestructura militar de la OTAN se asiente en su frontera occidental.",
                        "Economía de Guerra y Demografía: El conflicto se transformó en una guerra industrial de artillería, drones FPV y defensa aérea donde la capacidad de fabricación y el relevo de tropas pesan tanto como la táctica.",
                        "Arquitectura de Seguridad Occidental: Estados Unidos busca reorientar recursos hacia el Indo-Pacífico, obligando a Kiev y a las capitales europeas a redefinir quién financia y garantiza la seguridad posguerra."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "ukr_${ts}_1",
                            phaseTitle = "Dilema 1: Presión por Negociar desde Washington",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) La Casa Blanca condiciona nuevos paquetes de ayuda financiera y de inteligencia a que muestres disposición real a un cese al fuego negociado. 2) Si rechazas de plano dialogar, pierdes el respaldo clave de EE. UU.; pero si aceptas congelar el frente sin garantías, tu defensa futura queda expuesta.",
                            situationQuestion = "El enviado especial estadounidense aterriza en Kiev exigiendo una postura oficial en 24 horas sobre la apertura de negociaciones. ¿Qué orden das?",
                            options = listOf(
                                "Aceptar la apertura diplomática vinculándola estrictamente a garantías de seguridad occidentales verificables, suministro continuo de defensa aérea y cooperación en minerales estratégicos.",
                                "Romper relaciones diplomáticas con Washington y anunciar que Ucrania continuará la guerra únicamente con recursos propios.",
                                "Firmar una capitulación incondicional inmediata desmantelando las fuerzas armadas.",
                                "Declarar la guerra simultáneamente a otros países vecinos para ampliar el conflicto."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Mantienes abierto el flujo vital de inteligencia y defensa antiaérea estadounidense mientras trasladas la presión diplomática a Moscú para que demuestre si realmente quiere negociar.\n\n2) Realidad 2025-2026: Kiev adoptó una diplomacia pragmática: aceptó explorar marcos de alto el fuego y acuerdos de inversión conjunta en recursos críticos y reconstrucción con EE. UU. y Europa, dejando claro que la soberanía y la capacidad de disuasión armada no son negociables."
                        ),
                        GeopoliticalDilemma(
                            id = "ukr_${ts}_2",
                            phaseTitle = "Dilema 2: Asimetría en el Frente y Revolución de Drones",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) El adversario supera a tus fuerzas en cantidad de soldados y proyectiles de artillería convencional en proporción 3 a 1. 2) Sin embargo, tus talleres tecnológicos locales pueden fabricar millones de drones FPV, sistemas de guerra electrónica y drones navales a una fracción del costo de un tanque.",
                            situationQuestion = "Tu Estado Mayor te pide decidir dónde concentrar el presupuesto militar de emergencia de este trimestre. ¿Qué priorizas?",
                            options = listOf(
                                "Escalar masivamente la producción nacional de drones de largo alcance, guerra electrónica y misiles propios para golpear logística y refinerías en profundidad sin depender de permisos externos.",
                                "Gastar todo el presupuesto en caballería tradicional y trincheras estáticas sin tecnología.",
                                "Desactivar toda la defensa aérea de las ciudades para ahorrar combustible.",
                                "Comprar únicamente buques insignia de gran calado en el Mar Negro."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Compensas la inferioridad numérica humana con tecnología asimétrica, encareciendo cada kilómetro para el adversario y neutralizando la flota rival en el Mar Negro.\n\n2) Realidad 2025-2026: Ucrania se convirtió en el mayor laboratorio mundial de guerra con drones (aéreos, terrestres y marítimos), produciendo millones de unidades anuales y desarrollando capacidades propias de golpe profundo para reducir su dependencia de autorizaciones extranjeras."
                        ),
                        GeopoliticalDilemma(
                            id = "ukr_${ts}_3",
                            phaseTitle = "Dilema 3: El Invierno Energético y la Moral Interna",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Los ataques combinados han dañado más del 50% de tus grandes centrales térmicas centralizadas. 2) Reparar una megacentral lleva más de un año y vuelve a ser un blanco fácil, mientras que una red descentralizada de microturbinas, baterías e interconexión con la red europea es mucho más difícil de destruir.",
                            situationQuestion = "A pocos meses del invierno, el Ministerio de Energía te presenta dos planes. ¿Cuál apruebas?",
                            options = listOf(
                                "Descentralizar la generación eléctrica con cientos de plantas modulares distribuidas, blindar subestaciones clave y ampliar la importación eléctrica desde la red de la Unión Europea.",
                                "Concentrar toda la electricidad del país en una sola megacentral sin defensa antiaérea.",
                                "Suspender toda la actividad industrial y bancaria del país durante seis meses.",
                                "Exportar las reservas de gas restantes en pleno invierno."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Evitas el apagón total de las grandes ciudades y sostienes la economía de guerra pese a los bombardeos.\n\n2) Realidad 2025-2026: Ucrania aceleró la descentralización energética con generación distribuida, escudos pasivos en subestaciones y sincronización de emergencia con la red europea ENTSO-E."
                        ),
                        GeopoliticalDilemma(
                            id = "ukr_${ts}_4",
                            phaseTitle = "Dilema 4: El Rol de Europa en las Garantías Posguerra",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Un ingreso pleno e inmediato a la OTAN no cuenta aún con unanimidad entre todos los aliados. 2) No obstante, potencias europeas (Reino Unido, Francia, Polonia, países nórdicos y bálticos) están dispuestas a financiar tu industria militar y desplegar misiones de respaldo y entrenamiento si se alcanza una tregua.",
                            situationQuestion = "¿Cómo aseguras que una eventual pausa en los combates no deje a tu país indefenso en 2026?",
                            options = listOf(
                                "Construir una 'disuasión por puercoespín': integrar tu industria de defensa con consorcios europeos, asegurar financiamiento con activos congelados y pactar fuerzas europeas de respaldo y vigilancia.",
                                "Reducir el ejército a una fuerza simbólica confiando solo en promesas verbales sin tratado.",
                                "Rechazar cualquier cooperación financiera o industrial con la Unión Europea.",
                                "Abandonar el proceso de adhesión económica al mercado único europeo."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Conviertes a tu país en un bastión industrial y militar integrado de facto en la seguridad europea.\n\n2) Realidad 2025-2026: La estrategia real se centró en acuerdos bilaterales de seguridad a 10 años, empresas conjuntas de armamento en suelo ucraniano y el uso de rendimientos de activos soberanos congelados para sostener la defensa."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa internacional en 60 segundos por qué la guerra en Ucrania en 2025-2026 no es solo una disputa fronteriza local, sino un pulso entre desgaste industrial, garantías de seguridad y el nuevo equilibrio entre EE. UU., Europa y Rusia.",
                        guidingHint = "Menciona las 3 fuerzas: la presión por negociar, la guerra tecnológica/industrial de drones y por qué Kiev exige garantías reales de seguridad para evitar un nuevo ataque.",
                        keyConcepts = listOf("Desgaste", "Garantías", "Drones", "Europa"),
                        modelPressStatement = "Este conflicto se define hoy por tres realidades: primero, es una guerra industrial y tecnológica donde los drones y la defensa aérea deciden el frente; segundo, cualquier negociación sostenible requiere garantías de seguridad reales y no solo una pausa táctica; y tercero, redefine toda la arquitectura de seguridad de Europa frente a la reorientación global de Estados Unidos."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("taiwán") || lower.contains("taiwan") || lower.contains("china") || lower.contains("semiconductores") || lower.contains("aranceles") -> {
                GeopoliticalScenario(
                    title = "🇺🇸🇨🇳 Guerra Comercial, Semiconductores y el Estrecho de Taiwán (2025-2026)",
                    perspectiveLevel = perspective,
                    roleBriefing = "Estás en el centro de mando estratégico entre Washington, Pekín y Taipéi en 2025-2026. Tu economía y seguridad nacional dependen del llamado 'Escudo de Silicio':\n\n" +
                        "1) Cuello de botella tecnológico: Más del 60% de los semiconductores del mundo y cerca del 90% de los chips más avanzados para IA, defensa y smartphones se fabrican en Taiwán (TSMC).\n" +
                        "2) Escalada arancelaria y controles de exportación: EE. UU. restringe el acceso chino a litografía extrema (EUV) y chips de IA, mientras China responde controlando la exportación de galio, germanio, grafito y tierras raras.\n" +
                        "3) Presión en 'Zona Gris': Maniobras aeronavales constantes en el Estrecho de Taiwán buscan desgastar la respuesta sin cruzar aún el umbral de una guerra abierta que paralizaría el PIB mundial.",
                    keyDrivers = listOf(
                        "El Monopolio del Silicio Avanzado: Quien controle o interrumpa las fundiciones de chips de 2nm y 3nm domina la carrera global de la Inteligencia Artificial, la computación cuántica y los sistemas militares autónomos.",
                        "Geografía de la Primera Cadena de Islas: Taiwán es la llave marítima que separa a China del Pacífico profundo y por donde transita casi la mitad de la flota mundial de portacontenedores.",
                        "Desacoplamiento Selectivo ('De-risking') vs. Interdependencia: Ambas superpotencias intentan reducir su vulnerabilidad mutua mediante aranceles y subsidios industriales, pero siguen atadas por cadenas de suministro globales."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "tw_${ts}_1",
                            phaseTitle = "Dilema 1: El Dilema del 'Escudo de Silicio'",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Estados Unidos, Japón y Europa te piden construir fábricas de chips avanzados en sus territorios para reducir el riesgo si hay bloqueo en el Estrecho. 2) Si trasladas toda tu tecnología punta al extranjero, tu isla pierde su principal valor estratégico irremplazable; si te niegas, enfrentas aranceles punitivos.",
                            situationQuestion = "Como estratega de la política de semiconductores en Taipéi, ¿qué regla estableces para la expansión internacional de tus fábricas de chips?",
                            options = listOf(
                                "Aplicar la regla 'N-1': invertir y abrir plantas en EE. UU., Japón y Europa para evitar aranceles y fortalecer alianzas, pero mantener siempre la generación más avanzada (I+D y nodos de 2nm) exclusivamente en casa.",
                                "Regalar todas las patentes de litografía y cerrar las fábricas locales.",
                                "Prohibir cualquier exportación de chips a clientes de Estados Unidos y Asia.",
                                "Desmantelar la industria electrónica para dedicarse solo a la agricultura."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Calmas la presión arancelaria de Washington y aseguras aliados industriales sin perder el 'Escudo de Silicio' que hace indispensable la estabilidad de la isla.\n\n2) Realidad 2025-2026: TSMC amplió sus inversiones en Arizona, Kumamoto (Japón) y Dresde (Alemania), pero mantuvo por ley y estrategia sus nodos más avanzados y centros de investigación matriz dentro de Taiwán."
                        ),
                        GeopoliticalDilemma(
                            id = "tw_${ts}_2",
                            phaseTitle = "Dilema 2: Contraataque con Minerales Críticos",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Washington impone nuevas restricciones a la venta de aceleradores de IA y equipos de fabricación de chips hacia Pekín. 2) China procesa más del 80% de las tierras raras, galio, germanio y antimonio del planeta, insumos sin los cuales Occidente no puede fabricar radares, baterías ni chips.",
                            situationQuestion = "Desde la perspectiva del Ministerio de Comercio en Pekín, ¿cuál es la respuesta asimétrica más calculada?",
                            options = listOf(
                                "Imponer controles de licencia a la exportación de minerales críticos (galio, germanio, antimonio y tierras raras) y acelerar al mismo tiempo el desarrollo doméstico de chips y modelos de IA eficientes.",
                                "Suspender todo el comercio mundial de bienes de consumo de un día para otro.",
                                "Abandonar por completo el desarrollo de inteligencia artificial y semiconductores.",
                                "Vender todas las reservas estratégicas de tierras raras a mitad de precio sin control."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Golpeas el punto vulnerable de la cadena de suministro aeroespacial y tecnológica occidental mientras ganas tiempo para tu autosuficiencia tecnológica.\n\n2) Realidad 2025-2026: China utilizó controles quirúrgicos sobre minerales críticos y grafito como palanca negociadora frente a los aranceles y controles de chips de EE. UU., al tiempo que impulsó arquitecturas propias de IA y hardware nacional."
                        ),
                        GeopoliticalDilemma(
                            id = "tw_${ts}_3",
                            phaseTitle = "Dilema 3: Presión en 'Zona Gris' en el Estrecho",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Patrullas guardacostas, globos y ejercicios aeronavales rodean las rutas de acceso marítimo sin disparar un solo misil, buscando normalizar el control jurisdiccional. 2) Si sobrerreaccionas disparando primero, desencadenas la crisis militar; si no haces nada, pierdes el control de tus aguas y cables submarinos.",
                            situationQuestion = "¿Cómo respondes a una operación de bloqueo simulado e inspección de buques comerciales en la zona gris?",
                            options = listOf(
                                "Desplegar escolta de guardacostas sin escalar a fuego militar, blindar cables submarinos y reservas de GNL/alimentos, y coordinar patrullaje de libertad de navegación e inteligencia con aliados del Pacífico.",
                                "Lanzar un ataque preventivo con misiles contra puertos continentales.",
                                "Apagar todos los radares costeros y retirar la guardia marítima.",
                                "Cerrar voluntariamente todos los puertos comerciales de la isla durante un año."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Nieegas al adversario el pretexto de una escalada militar mientras mantienes abiertas las líneas vitales de comercio y datos.\n\n2) Realidad 2025-2026: La disputa en el Indo-Pacífico se juega día a día en la 'zona gris': vigilancia de cables submarinos, resiliencia energética y disuasión asimétrica coordinada con EE. UU., Japón y Filipinas."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa en 60 segundos por qué la disputa entre EE. UU. y China en torno a Taiwán y los aranceles afecta directamente a toda la economía mundial.",
                        guidingHint = "Conecta tres elementos: el monopolio de los semiconductores avanzados, la respuesta con minerales críticos y el tránsito comercial por el Estrecho.",
                        keyConcepts = listOf("Semiconductores", "Minerales", "Aranceles", "Estrecho"),
                        modelPressStatement = "La tensión en el Pacífico y la guerra comercial no son solo un pulso militar, sino una batalla por la cadena de suministro tecnológica del siglo XXI: Taiwán concentra la fabricación de los semiconductores más avanzados del mundo, Estados Unidos controla el diseño y la litografía, y China domina el procesamiento de minerales críticos y la manufactura global."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("américa latina") || lower.contains("america latina") || lower.contains("monroe") || lower.contains("latinoamérica") -> {
                GeopoliticalScenario(
                    title = "🌎 América Latina y la Nueva Doctrina Monroe (2025-2026)",
                    perspectiveLevel = perspective,
                    roleBriefing = "Eres el presidente de una nación clave de América Latina en 2025-2026. Tu país posee recursos estratégicos (litio, cobre, petróleo, alimentos o pasos logísticos bioceánicos), pero navegas aguas turbulentas:\n\n" +
                        "1) El pulso Washington vs. Pekín en tu territorio: China es tu mayor comprador de materias primas y financia puertos, redes eléctricas y trenes; pero Estados Unidos exige frenar la infraestructura estratégica china en el hemisferio occidental bajo amenazas de aranceles y sanciones.\n" +
                        "2) Seguridad, migración y comercio: La Casa Blanca vincula el acceso preferencial a su mercado y el financiamiento multilateral a acuerdos estrictos en control migratorio, seguridad fronteriza y cadenas de suministro ('nearshoring').\n" +
                        "3) Presión social interna: Tu población exige empleo, estabilidad cambiaria e inversión real hoy, no promesas ideológicas.",
                    keyDrivers = listOf(
                        "Competencia por Infraestructura Crítica y Puertos: Desde el megapuerto de Chancay en Perú hasta el Canal de Panamá y las redes 5G, EE. UU. ve la presencia logística china en el continente como un desafío directo de seguridad hemisférica.",
                        "El Triángulo del Litio, Cobre y Energía: América Latina concentra más del 50% de las reservas mundiales de litio y gran parte del cobre, indispensables para la transición energética y tecnológica global.",
                        "Nearshoring vs. Aranceles Comerciales: La relocalización industrial ofrece una oportunidad histórica para la región, pero está condicionada a reglas de origen que limitan componentes asiáticos."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "lat_${ts}_1",
                            phaseTitle = "Dilema 1: El Megapuerto y la Presión de Dos Superpotencias",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Un consorcio asiático ofrece financiar al 100% la modernización de tu puerto de aguas profundas, reduciendo en 10 días el flete de tus exportaciones. 2) Washington advierte que si entregas el control operativo exclusivo de infraestructura dual (civil/logística), aplicará sobrecargos arancelarios a tus exportaciones manufactureras.",
                            situationQuestion = "Tienes a ambos embajadores esperando tu decisión final sobre la concesión portuaria y tecnológica. ¿Qué estrategia adoptas?",
                            options = listOf(
                                "Practicar el 'no alineamiento activo': aprobar la inversión logística bajo jurisdicción soberana y regulación transparente abierta a múltiples operadores, mientras licitas proyectos de energía, telecomunicaciones y nearshoring con capital estadounidense y europeo.",
                                "Romper el comercio con tu principal comprador de materias primas sin tener mercado alternativo.",
                                "Ceder la soberanía legal y militar del puerto a una potencia extranjera.",
                                "Cancelar toda inversión en infraestructura portuaria y ferroviaria del país."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Captas capital de infraestructura vital para tus exportaciones mientras preservas el acceso al mercado estadounidense diversificando adjudicaciones estratégicas.\n\n2) Realidad 2025-2026: La mayoría de las economías latinoamericanas buscan un pragmatismo comercial ('multi-alineamiento'), intentando atraer inversión asiática en comercio físico sin romper los vínculos de seguridad y mercado con Estados Unidos."
                        ),
                        GeopoliticalDilemma(
                            id = "lat_${ts}_2",
                            phaseTitle = "Dilema 2: Litio y Cobre — ¿Exportar Roca Cruda o Valor Agregado?",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Si solo exportas carbonato de litio o mineral sin procesar, quedas sujeto a los ciclos de precios de las materias primas. 2) Si exiges condiciones imposibles sin seguridad jurídica, los inversores se van a Australia o África; pero si negocias transferencia tecnológica, plantas de refinación local e infraestructura compartida, multiplicas tus ingresos.",
                            situationQuestion = "¿Cómo diseñas el contrato nacional para la explotación de minerales críticos en 2025-2026?",
                            options = listOf(
                                "Establecer asociaciones público-privadas con estabilidad jurídica que exijan refinación local progresiva, regalías vinculadas al precio internacional e infraestructura hídrica y energética para las comunidades.",
                                "Prohibir por decreto toda minería y exportación de minerales durante veinte años.",
                                "Entregar los yacimientos sin regalías ni impuestos ni procesamiento local.",
                                "Fijar por ley un precio diez veces superior al del mercado mundial."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Atraes capital multimillonario de Occidente y Asia compitiendo por tus minerales, reteniendo mayor valor industrial en tu territorio.\n\n2) Realidad 2025-2026: Países del Cono Sur y la región andina compiten por atraer plantas de procesamiento y acuerdos de suministro directo con fabricantes de baterías y tecnológicas bajo esquemas de valor agregado."
                        ),
                        GeopoliticalDilemma(
                            id = "lat_${ts}_3",
                            phaseTitle = "Dilema 3: Negociación Arancelaria, Seguridad y Nearshoring",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Washington anuncia una revisión de tratados comerciales y amenaza con aranceles del 25% si detecta triangulación de productos asiáticos o falta de cooperación en seguridad regional. 2) Tu industria manufacturera y agroexportadora depende en gran medida del consumidor norteamericano.",
                            situationQuestion = "¿Con qué propuesta viajas a la cumbre bilateral para proteger tus exportaciones y empleo?",
                            options = listOf(
                                "Proponer un pacto integral de seguridad hemisférica y trazabilidad industrial (reglas de origen claras contra la triangulación) a cambio de exención arancelaria y fondos de coinversión para parques industriales de nearshoring.",
                                "Responder con una guerra total de aranceles sin capacidad financiera para sostenerla.",
                                "Cerrar las fronteras al comercio regional con los países vecinos.",
                                "Abandonar el sistema financiero internacional."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Blindas el acceso libre de aranceles para tus exportadores y posicionas a tu país como socio confiable en la relocalización de cadenas de suministro.\n\n2) Realidad 2025-2026: La relación entre EE. UU. y América Latina en 2025-2026 giró en torno a negociaciones transaccionales directas: cooperación en seguridad, control de triangulación comercial e incentivos para cadenas regionales."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa en 60 segundos cuál es el gran dilema de América Latina en 2025-2026 frente a la competencia entre Estados Unidos y China.",
                        guidingHint = "Menciona cómo la región necesita simultáneamente el comercio e infraestructura con Asia y el mercado e inversión de EE. UU., además del valor de sus minerales y puertos.",
                        keyConcepts = listOf("Soberanía", "Minerales", "Infraestructura", "Nearshoring"),
                        modelPressStatement = "América Latina se encuentra en el centro de una disputa estratégica: por un lado, China es un socio comercial y financiero indispensable para sus materias primas e infraestructura; por otro, Estados Unidos reactiva su prioridad hemisférica vinculando comercio, aranceles y seguridad. El reto de la región es ejercer una diplomacia pragmática que capture valor agregado sin convertirse en rehén de bloques."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("medio oriente") || lower.contains("irák") || lower.contains("irán") || lower.contains("iran") || lower.contains("israel") -> {
                GeopoliticalScenario(
                    title = "🇮🇷🇮🇱 Medio Oriente en Tensión: Alianzas, Rutas Energéticas y Disuasión (2025-2026)",
                    perspectiveLevel = perspective,
                    roleBriefing = "Estás en la mesa de decisiones estratégicas de Medio Oriente en 2025-2026. Cada movimiento en este tablero impacta instantáneamente el precio mundial del petróleo, el comercio entre Asia y Europa y la seguridad global:\n\n" +
                        "1) Cuellos de botella marítimos: El Estrecho de Ormuz (por donde pasa el 20% del petróleo mundial) y el Estrecho de Bab el-Mandeb en el Mar Rojo (acceso al Canal de Suez) son las arterias energéticas del planeta.\n" +
                        "2) Guerra de sombras vs. enfrentamiento directo: El debilitamiento del llamado 'Eje de la Resistencia' y los intercambios directos de misiles y ataques aéreos entre Israel e Irán han roto las viejas reglas de contención.\n" +
                        "3) El dilema de las potencias del Golfo: Arabia Saudita y los Emiratos Árabes Unidos buscan transformar sus economías hacia la tecnología y la IA (Visión 2030), para lo cual necesitan estabilidad regional y evitar que sus instalaciones petroleras sean blanco de represalias.",
                    keyDrivers = listOf(
                        "Geografía de los Estrechos Energéticos: Ormuz y Bab el-Mandeb conectan el petróleo y gas del Golfo Pérsico con Europa y Asia; cualquier cierre dispara la inflación global en cuestión de horas.",
                        "Disuasión Tecnológica y Nuclear: La pugna entre la superioridad aérea y de inteligencia israelí frente al programa nuclear y de misiles balísticos/drones iraní define el equilibrio militar regional.",
                        "Realineamiento Árabe y Corredores Comerciales: Las monarquías del Golfo buscan acuerdos de defensa y tecnología con EE. UU. mientras mantienen canales diplomáticos de distensión con Teherán y comercio energético con China."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "me_${ts}_1",
                            phaseTitle = "Dilema 1: Escalada Directa y el Umbral Energético",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Tras un ataque con misiles y drones, tu gabinete militar propone golpear terminales de exportación petrolera e instalaciones sensibles del rival. 2) Tus aliados occidentales y los estados del Golfo advierten que si destruyes las terminales petroleras, el barril superará los 120 dólares y el rival atacará refinerías vecinas.",
                            situationQuestion = "Debes calibrar la operación de respuesta esta misma noche. ¿Qué objetivo autorizas?",
                            options = listOf(
                                "Ejecutar una respuesta de precisión quirúrgica contra radares, defensas aéreas y fábricas de misiles militares, demostrando superioridad tecnológica sin desatar un shock petrolero mundial que aliene a tus aliados.",
                                "Bloquear y bombardear todos los petroleros comerciales de países neutrales en el Golfo Pérsico.",
                                "Desactivar el escudo antimisiles nacional en plena alerta.",
                                "Romper toda coordinación de defensa aérea con Estados Unidos y países vecinos."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Degradas severamente la capacidad militar y de defensa aérea del adversario manteniendo intacta la coalición internacional de defensa.\n\n2) Realidad 2025-2026: En los intercambios directos recientes, la estrategia priorizó destruir sistemas antiaéreos S-300 y plantas de propulsión de misiles evitando golpear terminales de crudo para no provocar una crisis energética global."
                        ),
                        GeopoliticalDilemma(
                            id = "me_${ts}_2",
                            phaseTitle = "Dilema 2: Seguridad en el Mar Rojo y el Canal de Suez",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Los ataques con drones y misiles antibuque en Bab el-Mandeb obligan a las navieras a rodear África por el Cabo de Buena Esperanza, sumando 14 días y millones de dólares en fletes. 2) Los ataques aéreos puntuales no bastan si los grupos armados siguen recibiendo componentes, financiamiento e inteligencia marítima.",
                            situationQuestion = "¿Cuál es la estrategia más efectiva para restaurar la seguridad de las rutas comerciales?",
                            options = listOf(
                                "Combinar escolta naval multinacional y defensa antimisiles con la interdicción de las redes de suministro de armas, sanciones financieras e incentivos diplomáticos a los actores regionales que controlan las costas.",
                                "Abandonar definitivamente el comercio marítimo entre Europa y Asia.",
                                "Hundir barcos mercantes propios para bloquear el estrecho.",
                                "Retirar todos los radares y satélites de vigilancia marítima."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Atas la seguridad táctica en el mar con la presión sobre la cadena logística que alimenta los ataques.\n\n2) Realidad 2025-2026: La crisis del Mar Rojo demostró que un actor con drones de bajo costo puede alterar el comercio mundial, obligando a combinar defensa naval, inteligencia e interdicción logística."
                        ),
                        GeopoliticalDilemma(
                            id = "me_${ts}_3",
                            phaseTitle = "Dilema 3: El Tablero de las Monarquías del Golfo",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Como líder de una potencia del Golfo, necesitas microchips avanzados y garantías de defensa de EE. UU. para modernizar tu economía más allá del petróleo. 2) Al mismo tiempo, tu principal cliente petrolero es Asia y necesitas evitar que tu territorio sea campo de batalla de una guerra regional.",
                            situationQuestion = "¿Qué postura diplomática adoptas frente a la tensión regional?",
                            options = listOf(
                                "Mantener canales de distensión diplomática para proteger tu infraestructura energética, mientras negocias un pacto estratégico de defensa, inteligencia artificial y energía civil con Occidente condicionado a una hoja de ruta de estabilidad regional.",
                                "Financiar una guerra abierta contra todos tus vecinos simultáneamente.",
                                "Cerrar tus propios campos petroleros y fondos soberanos de inversión.",
                                "Aislarte diplomáticamente de Asia, Europa y Estados Unidos."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Proteges tus ciudades e inversiones billonarias mientras aumentas tu peso diplomático como mediador y potencia financiera global.\n\n2) Realidad 2025-2026: Las capitales del Golfo equilibraron su acercamiento diplomático pragmático para evitar ataques a su infraestructura con grandes acuerdos tecnológicos y de defensa."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa en 60 segundos por qué las tensiones en Medio Oriente (2025-2026) impactan directamente la inflación, la energía y el comercio en todo el mundo.",
                        guidingHint = "Menciona los estrechos marítimos (Ormuz y Mar Rojo), el paso de la guerra indirecta al pulso directo y el equilibrio de las potencias del Golfo.",
                        keyConcepts = listOf("Ormuz", "Mar Rojo", "Disuasión", "Energía"),
                        modelPressStatement = "Medio Oriente es el corazón logístico y energético entre Oriente y Occidente: por los estrechos de Ormuz y Bab el-Mandeb fluyen el petróleo y las mercancías que sostienen la economía global. En 2025-2026, el pulso entre disuasión militar, seguridad nuclear y estabilidad de las rutas marítimas determina desde el costo del transporte hasta la inflación mundial."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("europa") || lower.contains("otan") -> {
                GeopoliticalScenario(
                    title = "🇪🇺 Europa en la Encrucijada: Rearme, Energía y el Futuro de la OTAN (2025-2026)",
                    perspectiveLevel = perspective,
                    roleBriefing = "Estás al frente del Consejo Europeo en Bruselas en 2025-2026. Durante tres décadas Europa construyó su prosperidad sobre tres pilares externos que han cambiado de golpe:\n\n" +
                        "1) Fin de la energía barata rusa: Tu industria pesada (especialmente en Alemania y Europa Central) paga la electricidad y el gas natural licuado (GNL) mucho más caros que tus competidores en EE. UU. y China.\n" +
                        "2) El giro de Washington en la OTAN: Estados Unidos exige que Europa asuma la carga principal de su propia defensa convencional (3% a 5% del PIB) y advierte que el paraguas de seguridad ya no es automático.\n" +
                        "3) Competitividad tecnológica y presión fiscal: Debes financiar un rearme histórico sin desmantelar tu Estado de bienestar ni quedar rezagado en Inteligencia Artificial y transición industrial.",
                    keyDrivers = listOf(
                        "Autonomía Estratégica vs. Fragmentación Industrial: Europa gasta en conjunto grandes sumas en defensa, pero tiene decenas de sistemas de armas distintos en lugar de una industria militar unificada.",
                        "Trilema Energético e Industrial: El alto costo energético presiona la competitividad de la industria automotriz, química y siderúrgica europea frente a los subsidios de EE. UU. y la sobrecapacidad manufacturera de China.",
                        "Frontera Oriental y Disuasión: Polonia, los países bálticos y los nórdicos ven la defensa territorial como una urgencia existencial inmediata."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "eu_${ts}_1",
                            phaseTitle = "Dilema 1: ¿Cómo Financiar y Unificar la Defensa Europea?",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Si cada uno de los 27 países compra armamento por separado en el extranjero, el dinero sale de la economía europea y los ejércitos siguen sin poder compartir munición estándar. 2) Si creas compras conjuntas e instrumentos financieros comunes para consorcios europeos, reduces costos unitarios y reindustrializas el continente.",
                            situationQuestion = "En la cumbre extraordinaria de defensa en Bruselas, ¿qué arquitectura apruebas?",
                            options = listOf(
                                "Lanzar un fondo europeo de defensa e inversión conjunta que priorice compras mancomunadas, estandarización de municiones, escudo aéreo integrado y producción industrial dentro del continente.",
                                "Que cada país diseñe un calibre de munición incompatible con el de sus vecinos.",
                                "Disolver todos los presupuestos de defensa y ciberseguridad.",
                                "Subir los impuestos a la energía industrial un 300% sin plan productivo."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Conviertes el gasto militar obligatorio en un motor tecnológico e industrial propio dentro de Europa.\n\n2) Realidad 2025-2026: La Unión Europea activó cláusulas de flexibilidad fiscal y programas de adquisiciones conjuntas de defensa (EDIP / Rearm Europe) para reconstruir su base industrial militar y fortalecer el pilar europeo de la OTAN."
                        ),
                        GeopoliticalDilemma(
                            id = "eu_${ts}_2",
                            phaseTitle = "Dilema 2: El Choque Industrial entre EE. UU. y China",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Tus fabricantes de automóviles y tecnología enfrentan aranceles en EE. UU. y una competencia feroz de vehículos eléctricos y baterías chinas más baratas. 2) Si aplicas proteccionismo ciego, Pekín toma represalias contra tus exportaciones; si no haces nada, tu base industrial desaparece.",
                            situationQuestion = "¿Cómo defiendes el tejido industrial europeo sin provocar una recesión comercial?",
                            options = listOf(
                                "Negociar aranceles calibrados que incentiven que las fábricas de baterías y vehículos se instalen dentro de Europa con empleo y tecnología local, al tiempo que reduces costos energéticos e integras el mercado de capitales (Informe Draghi).",
                                "Cerrar por completo las fronteras europeas a todo comercio internacional.",
                                "Prohibir la fabricación de automóviles y maquinaria en Europa.",
                                "Eliminar toda inversión en investigación científica y digital."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Obligas a los competidores externos a invertir y producir en suelo europeo mientras modernizas tu propia competitividad.\n\n2) Realidad 2025-2026: Bruselas combinó medidas comerciales selectivas con exigencias de inversión productiva local e iniciativas inspiradas en el Informe Draghi para abaratar la energía y movilizar ahorro europeo hacia la innovación."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa en 60 segundos cuáles son los tres grandes desafíos que obligan a Europa a reinventarse en 2025-2026.",
                        guidingHint = "Menciona la seguridad/OTAN, el costo de la energía tras perder el gas barato y la competencia industrial frente a EE. UU. y China.",
                        keyConcepts = listOf("OTAN", "Energía", "Industria", "Autonomía"),
                        modelPressStatement = "Europa atraviesa una transformación histórica porque los tres pilares de las últimas décadas cambiaron: ya no cuenta con gas ruso barato, debe asumir la responsabilidad principal de su seguridad dentro de la OTAN y necesita recuperar competitividad industrial y tecnológica frente a Estados Unidos y China mediante integración y autonomía estratégica."
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                GeopoliticalScenario(
                    title = "🤖 $cleanTopic (Tablero Estratégico 2025-2026)",
                    perspectiveLevel = perspective,
                    roleBriefing = "Estás al mando de la estrategia nacional frente a «$cleanTopic» en 2025-2026. Tu posición de poder depende de equilibrar tres fuerzas implacables:\n\n" +
                        "1) Control de recursos e infraestructura crítica: En el siglo XXI, los centros de datos de IA, la energía eléctrica firme, los semiconductores y los minerales críticos (litio, cobre, tierras raras, cobalto) son el nuevo petróleo.\n" +
                        "2) Vulnerabilidad de cadenas de suministro: Cualquier dependencia superior al 70% de un único proveedor externo puede convertirse mañana en un arma de coerción geopolítica.\n" +
                        "3) Presión interna y velocidad tecnológica: Si regulas o bloqueas sin invertir, quedas rezagado; si avanzas sin asegurar energía y alianzas, tu sistema colapsa ante el primer shock externo.",
                    keyDrivers = listOf(
                        "Cuellos de Botella Físicos y Tecnológicos: Detrás de cada avance digital o militar hay una cadena física limitada de minerales refinados, energía eléctrica continua y talento especializado.",
                        "Geopolítica de Redes y Estándares: Las potencias no solo compiten por territorio, sino por definir quién controla la infraestructura digital, financiera y energética que usan los demás países.",
                        "Seguridad Económica Nacional: El comercio global pasó del criterio de 'solo el costo más bajo' (eficiencia) al criterio de 'resiliencia y seguridad estratégica' (redundancia y aliados confiables)."
                    ),
                    dilemmas = listOf(
                        GeopoliticalDilemma(
                            id = "gen_${ts}_1",
                            phaseTitle = "Dilema 1: Dependencia Crítica vs. Soberanía Estratégica",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Tu auditoría de seguridad revela que el 80% de un insumo crítico para «$cleanTopic» proviene de un solo actor externo con el que aumentan las tensiones diplomáticas. 2) Cortar el suministro hoy paralizaría tu economía, pero seguir igual te deja expuesto a un chantaje estratégico.",
                            situationQuestion = "En el Consejo de Seguridad Nacional, ¿qué plan de acción ordenas ejecutar de inmediato?",
                            options = listOf(
                                "Crear una reserva estratégica de amortiguación, firmar acuerdos de suministro diversificado con al menos 3 países socios y cofinanciar capacidad de procesamiento y tecnología propia a mediano plazo.",
                                "Cortar hoy mismo el 100% de las importaciones sin tener reservas ni sustitutos.",
                                "Ignorar el reporte de inteligencia y aumentar la dependencia a un solo proveedor.",
                                "Desmantelar el sector tecnológico e industrial nacional."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Evitas un shock económico inmediato mientras reduces sistemáticamente la capacidad de coerción del rival.\n\n2) Realidad 2025-2026: Todas las grandes potencias aplicaron en 2025-2026 estrategias de 'de-risking' (reducción de riesgos): reservas estratégicas, alianzas de minerales críticos y subsidios para capacidad doméstica."
                        ),
                        GeopoliticalDilemma(
                            id = "gen_${ts}_2",
                            phaseTitle = "Dilema 2: El Cuello de Botella Energético y de Infraestructura",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) La expansión acelerada vinculada a «$cleanTopic» exige duplicar la capacidad eléctrica firme y de transmisión en los próximos 36 meses. 2) Los países que aseguren energía limpia, estable y abundante atraerán los centros de innovación y manufactura de alto valor.",
                            situationQuestion = "¿Qué reforma estructural priorizas para sostener tu liderazgo en este escenario?",
                            options = listOf(
                                "Acelerar permisos de redes de transmisión, combinar energías renovables con energía firme de base (nuclear/gas/hidroeléctrica) y vincular las inversiones tecnológicas a coinversión en infraestructura eléctrica.",
                                "Racionar la electricidad de hospitales y hogares sin ampliar la red.",
                                "Prohibir la construcción de nuevas líneas de transmisión eléctrica.",
                                "Depender exclusivamente de generadores diésel importados de emergencia."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Conviertes la disponibilidad de energía firme en tu mayor ventaja competitiva para atraer capital y talento.\n\n2) Realidad 2025-2026: En 2025-2026, la disponibilidad de gigavatios eléctricos firmes se convirtió en el principal factor determinante para la localización de centros de datos de IA y manufactura avanzada."
                        ),
                        GeopoliticalDilemma(
                            id = "gen_${ts}_3",
                            phaseTitle = "Dilema 3: Alianzas y Diplomacia bajo Presión de Bloques",
                            intelligenceBrief = "📡 Reporte de Inteligencia (Observa y Deduce): 1) Dos bloques rivales te presionan para que adoptes exclusivamente sus estándares y excluyas al otro en «$cleanTopic». 2) Tu fortaleza negociadora aumenta cuando eres un nodo indispensable que ofrece soluciones, recursos o logística a múltiples mercados sin comprometer tu seguridad nacional.",
                            situationQuestion = "¿Cómo posicionas a tu país en la cumbre internacional sobre este tema?",
                            options = listOf(
                                "Proteger con firmeza la seguridad nacional en sectores sensibles, pero mantener interoperabilidad comercial, acuerdos de transferencia tecnológica y alianzas diversificadas que maximicen tu autonomía.",
                                "Ceder gratuitamente tus recursos estratégicos sin pedir transferencia tecnológica.",
                                "Romper relaciones diplomáticas con ambos bloques simultáneamente.",
                                "Renunciar a participar en la definición de estándares internacionales."
                            ),
                            bestStrategicIndex = 0,
                            consequenceAndReality = "1) En tu tablero: Evitas quedar subordinado y utilizas la competencia entre potencias para obtener mejores condiciones financieras y tecnológicas.\n\n2) Realidad 2025-2026: Las potencias medias más exitosas en 2025-2026 practicaron el pragmatismo estratégico: blindaron su seguridad nacional mientras apalancaron su posición geográfica y recursos para negociar con múltiples polos."
                        )
                    ),
                    pressChallenge = PressConferenceChallenge(
                        promptQuestion = "Explica ante la prensa en 60 segundos por qué «$cleanTopic» es un factor decisivo del poder mundial en 2025-2026 y qué intereses reales están en juego.",
                        guidingHint = "Menciona los recursos físicos/energéticos, la seguridad de las cadenas de suministro y cómo impacta la economía real de los ciudadanos.",
                        keyConcepts = listOf("Recursos", "Energía", "Suministros", "Autonomía"),
                        modelPressStatement = "En 2025-2026, «$cleanTopic» define el poder real de las naciones porque articula tres dimensiones: el control de recursos físicos y energía firme, la resiliencia de las cadenas de suministro frente a crisis externas y la capacidad de mantener autonomía estratégica en un mundo multipolar."
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
