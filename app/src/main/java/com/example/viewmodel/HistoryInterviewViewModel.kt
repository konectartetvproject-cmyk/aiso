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

private const val TAG = "HistoryInterviewVM"

data class HistoricalEraDilemma(
    val id: String,
    val dilemmaTitle: String,
    val historicalContext: String,
    val dilemmaQuestion: String,
    val options: List<String>,
    val correctIndex: Int,
    val characterReflection: String
)

data class HistoryFeynmanChallenge(
    val promptQuestion: String,
    val guidingHint: String,
    val keyConcepts: List<String>,
    val modelHistoricalSummary: String
)

data class HistoricalInterviewProfile(
    val characterName: String,
    val toneStyle: String,
    val welcomeMonologue: String,
    val mentalModels: List<String>,
    val eraDilemmas: List<HistoricalEraDilemma>,
    val feynmanChallenge: HistoryFeynmanChallenge,
    val isFromCloudAi: Boolean = true
)

data class InterviewChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class HistoryFeynmanEvaluation(
    val spokenText: String,
    val clarityScorePercent: Int,
    val matchedConcepts: List<Pair<String, Boolean>>,
    val missingConceptsNote: String,
    val aiFeedback: String
)

class HistoryInterviewViewModel : ViewModel() {

    val toneStyles = listOf(
        "Cercano (Divulgativo)",
        "Riguroso (Histórico)",
        "Filosófico (Profundo)"
    )

    val suggestedCharacters = listOf(
        "🏛️ Aristóteles (Lógica, ética y persuasión)",
        "⚡ Nikola Tesla (Invención, energía y visión)",
        "☢️ Marie Curie (Ciencia, rigor y perseverancia)",
        "⚔️ Simón Bolívar (Estrategia, liderazgo y política)",
        "🎨 Leonardo da Vinci (Creatividad e ingeniería)",
        "🍏 Steve Jobs (Diseño, producto y visión)"
    )

    val quickInterviewQuestions = listOf(
        "🕯️ ¿Cuál fue tu mayor error o momento más difícil?",
        "🌍 ¿Qué opinarías del mundo actual si lo vieras hoy?",
        "💡 Dame un consejo práctico para mi vida hoy",
        "🧠 ¿Cuál era tu método diario para pensar y crear?"
    )

    private val _selectedTone = MutableStateFlow("Cercano (Divulgativo)")
    val selectedTone: StateFlow<String> = _selectedTone.asStateFlow()

    private val _characterQuery = MutableStateFlow("Aristóteles (Lógica, ética y persuasión)")
    val characterQuery: StateFlow<String> = _characterQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingMoreDilemmas = MutableStateFlow(false)
    val isGeneratingMoreDilemmas: StateFlow<Boolean> = _isGeneratingMoreDilemmas.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _isEvaluatingFeynman = MutableStateFlow(false)
    val isEvaluatingFeynman: StateFlow<Boolean> = _isEvaluatingFeynman.asStateFlow()

    private val _currentProfile = MutableStateFlow(
        buildAdaptiveOfflineProfile(
            characterInput = "Aristóteles (Lógica, ética y persuasión)",
            toneStyle = "Cercano (Divulgativo)",
            batchSeed = 0
        )
    )
    val currentProfile: StateFlow<HistoricalInterviewProfile> = _currentProfile.asStateFlow()

    private val _selectedDecisions = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedDecisions: StateFlow<Map<String, Int>> = _selectedDecisions.asStateFlow()

    private val _interviewMessages = MutableStateFlow<List<InterviewChatMessage>>(
        listOf(
            InterviewChatMessage(
                id = "hist_welcome_0",
                isUser = false,
                text = "Saludos. Soy Aristóteles de Estagira. En el Liceo de Atenas solíamos caminar mientras investigábamos las causas de todas las cosas, desde la lógica y la virtud hasta el arte de persuadir con la verdad. ¿Sobre qué deseas que conversemos hoy?"
            )
        )
    )
    val interviewMessages: StateFlow<List<InterviewChatMessage>> = _interviewMessages.asStateFlow()

    private val _feynmanEvaluation = MutableStateFlow<HistoryFeynmanEvaluation?>(null)
    val feynmanEvaluation: StateFlow<HistoryFeynmanEvaluation?> = _feynmanEvaluation.asStateFlow()

    private var dilemmaBatchCounter = 0

    private val historyInterviewSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "characterName" to Schema.string("Nombre completo, época histórica y rol principal del personaje"),
                "welcomeMonologue" to Schema.string("Saludo inmersivo SIEMPRE en primera persona ('Yo...', 'En mi época...') presentando su mayor obsesión o descubrimiento con una analogía comprensible hoy"),
                "mentalModels" to Schema.array(
                    items = Schema.string("Principio o modelo mental escrito o explicado desde la visión del personaje"),
                    description = "Lista de exactamente 3 principios que definen cómo pensaba este personaje"
                ),
                "eraDilemmas" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dilemmaTitle" to Schema.string("Título breve del momento histórico o encrucijada real"),
                            "historicalContext" to Schema.string("Cápsula inductiva previa ('📜 Contexto de mi Época: Observa y Deduce') narrada en primera persona con 2 hechos o presiones reales que el personaje enfrentaba"),
                            "dilemmaQuestion" to Schema.string("Pregunta directa del personaje al usuario en primera persona (ej. '¿Qué habrías hecho tú en mi lugar?')"),
                            "options" to Schema.array(
                                items = Schema.string("Decisión posible en ese contexto histórico"),
                                description = "Exactamente 4 decisiones posibles"
                            ),
                            "correctIndex" to Schema.integer("Índice entre 0 y 3 de la decisión que tomó realmente o que mejor refleja su método"),
                            "characterReflection" to Schema.string("El personaje explica en primera persona qué decidió realmente, por qué lo hizo y qué consecuencias tuvo en la historia")
                        )
                    ),
                    description = "Lista de 3 a 4 dilemas reales que enfrentó en su vida"
                ),
                "feynmanChallenge" to Schema.obj(
                    properties = mapOf(
                        "promptQuestion" to Schema.string("Reto de voz para que el usuario resuma con sus propias palabras cuál fue el mayor aporte de este personaje y cómo aplicarlo hoy"),
                        "guidingHint" to Schema.string("Pista breve para estructurar la síntesis oral"),
                        "keyConcepts" to Schema.array(
                            items = Schema.string("Concepto, invento o principio histórico clave del personaje"),
                            description = "4 conceptos clave del personaje"
                        ),
                        "modelHistoricalSummary" to Schema.string("Síntesis modelo de 3 oraciones clara, precisa y aplicable hoy")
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
                responseSchema = historyInterviewSchema
            }
        )
    }

    private val liteStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.65f
                responseMimeType = "application/json"
                responseSchema = historyInterviewSchema
            }
        )
    }

    private val evaluatorTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.65f
            }
        )
    }

    fun selectTone(tone: String) {
        _selectedTone.value = tone
    }

    fun updateCharacterQuery(query: String) {
        _characterQuery.value = query
    }

    fun selectDilemmaDecision(dilemmaId: String, optionIndex: Int) {
        if (_selectedDecisions.value.containsKey(dilemmaId)) return
        _selectedDecisions.value = _selectedDecisions.value + (dilemmaId to optionIndex)
    }

    fun resetDilemmas() {
        _selectedDecisions.value = emptyMap()
    }

    fun clearFeynmanEvaluation() {
        _feynmanEvaluation.value = null
    }

    fun generateHistoricalInterview(customCharacter: String? = null) {
        val rawCharacter = (customCharacter ?: _characterQuery.value).trim()
            .replace(Regex("^[🏛️⚡☢️⚔️🎨🍏🕯️🌍💡🧠]+\\s*"), "")
            .trim()
        val targetCharacter = rawCharacter.ifBlank { "Aristóteles (Lógica, ética y persuasión)" }
        _characterQuery.value = targetCharacter
        val tone = _selectedTone.value
        dilemmaBatchCounter = 0

        _isLoading.value = true
        _selectedDecisions.value = emptyMap()
        _feynmanEvaluation.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offline = buildAdaptiveOfflineProfile(targetCharacter, tone, dilemmaBatchCounter)
                    _currentProfile.value = offline
                    resetInterviewChat(offline)
                    return@launch
                }

                val prompt = buildHistoryInterviewPrompt(
                    targetCharacter = targetCharacter,
                    toneStyle = tone,
                    batchNumber = 1
                )
                val cloudProfile = requestCloudInterviewProfile(prompt, targetCharacter, tone)
                if (cloudProfile != null) {
                    _currentProfile.value = cloudProfile
                    resetInterviewChat(cloudProfile)
                } else {
                    val offline = buildAdaptiveOfflineProfile(targetCharacter, tone, dilemmaBatchCounter)
                    _currentProfile.value = offline
                    resetInterviewChat(offline)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando entrevista histórica", e)
                    val offline = buildAdaptiveOfflineProfile(targetCharacter, tone, dilemmaBatchCounter)
                    _currentProfile.value = offline
                    resetInterviewChat(offline)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando entrevista histórica, usando perfil histórico adaptado", e)
                val offline = buildAdaptiveOfflineProfile(targetCharacter, tone, dilemmaBatchCounter)
                _currentProfile.value = offline
                resetInterviewChat(offline)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreEraDilemmas() {
        if (_isGeneratingMoreDilemmas.value || _isLoading.value) return
        val current = _currentProfile.value
        _isGeneratingMoreDilemmas.value = true
        dilemmaBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineMore = buildAdaptiveOfflineProfile(
                        characterInput = current.characterName,
                        toneStyle = current.toneStyle,
                        batchSeed = dilemmaBatchCounter
                    )
                    _currentProfile.value = current.copy(eraDilemmas = offlineMore.eraDilemmas)
                    _selectedDecisions.value = emptyMap()
                    return@launch
                }

                val previousDilemmas = current.eraDilemmas.joinToString(" | ") { it.dilemmaQuestion }
                val prompt = buildHistoryInterviewPrompt(
                    targetCharacter = current.characterName,
                    toneStyle = current.toneStyle,
                    batchNumber = dilemmaBatchCounter + 1,
                    avoidDilemmas = previousDilemmas
                )

                val newProfile = requestCloudInterviewProfile(
                    prompt = prompt,
                    targetCharacter = current.characterName,
                    toneStyle = current.toneStyle
                )
                if (newProfile != null && newProfile.eraDilemmas.isNotEmpty()) {
                    _currentProfile.value = current.copy(
                        eraDilemmas = newProfile.eraDilemmas
                    )
                    _selectedDecisions.value = emptyMap()
                } else {
                    val offlineMore = buildAdaptiveOfflineProfile(
                        characterInput = current.characterName,
                        toneStyle = current.toneStyle,
                        batchSeed = dilemmaBatchCounter
                    )
                    _currentProfile.value = current.copy(eraDilemmas = offlineMore.eraDilemmas)
                    _selectedDecisions.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineMore = buildAdaptiveOfflineProfile(
                        characterInput = current.characterName,
                        toneStyle = current.toneStyle,
                        batchSeed = dilemmaBatchCounter
                    )
                    _currentProfile.value = current.copy(eraDilemmas = offlineMore.eraDilemmas)
                    _selectedDecisions.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando nuevos dilemas históricos", e)
                val offlineMore = buildAdaptiveOfflineProfile(
                    characterInput = current.characterName,
                    toneStyle = current.toneStyle,
                    batchSeed = dilemmaBatchCounter
                )
                _currentProfile.value = current.copy(eraDilemmas = offlineMore.eraDilemmas)
                _selectedDecisions.value = emptyMap()
            } finally {
                _isGeneratingMoreDilemmas.value = false
            }
        }
    }

    fun sendInterviewMessage(rawQuestion: String) {
        val cleanQuestion = rawQuestion.trim()
            .replace(Regex("^[🕯️🌍💡🧠]+\\s*"), "")
            .trim()
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        val current = _currentProfile.value
        val userMsg = InterviewChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanQuestion
        )
        val aiMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderMsg = InterviewChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "Reflexionando desde mi experiencia histórica..."
        )

        _interviewMessages.value = _interviewMessages.value + userMsg + placeholderMsg
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                val systemPrompt = """
                    Eres ${current.characterName}.
                    Tono de la conversación: ${current.toneStyle}.
                    Tus modelos mentales: ${current.mentalModels.joinToString(" | ")}

                    REGLAS OBLIGATORIAS DE INTERPRETACIÓN HISTÓRICA:
                    1. Habla SIEMPRE en primera persona ("Yo descubrí...", "En mi tiempo...", "Cuando enfrenté...").
                    2. Mantén rigor histórico sobre tus obras, descubrimientos, batallas, dolores y filosofía, pero exprésalo de forma comprensible y valiosa para tu interlocutor actual.
                    3. Responde en español con tu personalidad auténtica (máximo 165 palabras).
                """.trimIndent()

                val historyContents = _interviewMessages.value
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
                        _interviewMessages.value = _interviewMessages.value.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partialText) else msg
                        }
                    }
                )

                if (finalResponse.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanQuestion, finalResponse)
                    _interviewMessages.value = _interviewMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = finalResponse) else msg
                    }
                } else {
                    val fallback = buildOfflineCharacterReply(current, cleanQuestion)
                    _interviewMessages.value = _interviewMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val fallback = buildOfflineCharacterReply(current, cleanQuestion)
                    _interviewMessages.value = _interviewMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                    }
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error en Entrevista Viva, usando respuesta histórica local", e)
                val fallback = buildOfflineCharacterReply(current, cleanQuestion)
                _interviewMessages.value = _interviewMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(text = fallback) else msg
                }
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun evaluateHistoryFeynmanSpeech(spokenTranscript: String) {
        val current = _currentProfile.value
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
            "¡Mencionaste todos los pilares históricos de «${current.characterName}»!"
        } else {
            "Conceptos históricos para reforzar: ${missingConcepts.joinToString(", ")}."
        }

        val initialFeedback = when {
            baseScore >= 85 -> "¡Magnífica síntesis histórica con el Método Feynman! Capturaste el legado y el método mental de «${current.characterName}»."
            baseScore >= 60 -> "¡Muy buena explicación! Comprendiste su aporte principal; intenta integrar también los conceptos señalados en ámbar."
            else -> "¡Buen primer resumen! Escucha la síntesis histórica de referencia y vuelve a explicar con tus palabras cuál fue su gran aporte y cómo aplicarlo hoy."
        }

        _feynmanEvaluation.value = HistoryFeynmanEvaluation(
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
                    Eres ${current.characterName} evaluando personalmente en primera persona el Reto Feynman por voz del usuario sobre tu vida, legado y forma de pensar.
                    Consigna: "${challenge.promptQuestion}"
                    Conceptos clave esperados: ${challenge.keyConcepts.joinToString(", ")}
                    Transcripción hablada del usuario: "$spokenTranscript"

                    Evalúa en español y en primera persona (máximo 75 palabras) con el tono ${current.toneStyle}:
                    1. Qué parte de tu legado y método explicó con claridad y precisión histórica.
                    2. Qué matiz o enseñanza tuya le recomiendas recordar para aplicarla en su propia vida hoy.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    evaluatorTextModel.generateContent(prompt)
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
                Log.e(TAG, "Error evaluando Reto Feynman histórico con Gemini", e)
            } finally {
                _isEvaluatingFeynman.value = false
            }
        }
    }

    private fun resetInterviewChat(profile: HistoricalInterviewProfile) {
        _interviewMessages.value = listOf(
            InterviewChatMessage(
                id = "hist_welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = "🏛️ ${profile.welcomeMonologue}\n\nEstoy listo para tus preguntas en esta entrevista en vivo (tono **${profile.toneStyle}**). ¿Qué deseas preguntarme sobre mi vida, mis errores o mi método de pensamiento?"
            )
        )
    }

    private fun buildOfflineCharacterReply(profile: HistoricalInterviewProfile, question: String): String {
        val models = profile.mentalModels.joinToString("\n") { "• $it" }
        return "Me preguntas sobre «$question». Desde mi experiencia como **${profile.characterName}**, puedo decirte en primera persona:\n\n" +
            "${profile.welcomeMonologue}\n\n" +
            "Cuando enfrenté las mayores tormentas de mi época, me sostuvieron estos tres principios:\n$models\n\n" +
            "Te invito a ponerte en mis zapatos en la pestaña «⚖️ Dilemas de su Época» para ver qué habrías decidido tú en mi lugar."
    }

    private fun buildHistoryInterviewPrompt(
        targetCharacter: String,
        toneStyle: String,
        batchNumber: Int,
        avoidDilemmas: String = ""
    ): String {
        val avoidClause = if (avoidDilemmas.isNotBlank()) {
            "\n- Es una nueva serie de dilemas históricos (Serie #$batchNumber). NO repitas ninguno de estos dilemas previos: $avoidDilemmas"
        } else ""

        return """
            Eres un historiador experto y dramaturgo biográfico capaz de encarnar con rigor histórico a "$targetCharacter".
            El usuario quiere entrevistar y vivir los dilemas reales de: "$targetCharacter"
            Tono elegido para la conversación: "$toneStyle" (Serie #$batchNumber).

            REGLAS OBLIGATORIAS:
            1. PRIMERA PERSONA SIEMPRE: El personaje debe hablar SIEMPRE en primera persona ("Yo...", "En mi época...", "Cuando estuve en...") manteniendo rigor histórico, fechas, obras reales y su estilo auténtico de pensamiento.
            2. CONTEXTO INDUCTIVO PREVIO ("historicalContext"):
               - En cada uno de los dilemas reales de su vida ("eraDilemmas"), redacta primero una cápsula "📜 Contexto de mi Época: Observa y Deduce" con 2 hechos o presiones reales que el personaje enfrentaba para que el usuario deduzca qué decisión era coherente con su filosofía.
            3. REFLEXIÓN EN PRIMERA PERSONA ("characterReflection"):
               - Tras elegir una opción, el personaje explica en primera persona qué decidió realmente en la historia y por qué.$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "characterName": "Nombre completo, años/época y rol histórico",
              "welcomeMonologue": "Saludo inmersivo en primera persona presentando su mayor obsesión o descubrimiento con una analogía comprensible hoy",
              "mentalModels": [
                "Modelo mental 1 en primera persona sobre cómo pensaba",
                "Modelo mental 2 en primera persona sobre su método",
                "Modelo mental 3 en primera persona sobre su filosofía de vida"
              ],
              "eraDilemmas": [
                {
                  "dilemmaTitle": "Dilema Histórico 1: Nombre del episodio real",
                  "historicalContext": "📜 Contexto de mi Época (Observa y Deduce): Hecho histórico 1 + Presión real 2 que enfrenté en ese momento.",
                  "dilemmaQuestion": "Pregunta directa en primera persona: ¿Qué habrías hecho tú en mi lugar?",
                  "options": [
                    "Decisión A",
                    "Decisión B",
                    "Decisión C",
                    "Decisión D"
                  ],
                  "correctIndex": 0,
                  "characterReflection": "Explicación en primera persona de lo que decidí realmente en la historia, por qué lo hice y qué legado dejó."
                }
              ],
              "feynmanChallenge": {
                "promptQuestion": "Resume con tus propias palabras cuál fue el mayor aporte de $targetCharacter y cómo puedes aplicar su forma de pensar hoy.",
                "guidingHint": "Menciona su descubrimiento o principio central y una situación actual donde su método es útil.",
                "keyConcepts": ["Concepto 1", "Concepto 2", "Concepto 3", "Concepto 4"],
                "modelHistoricalSummary": "Síntesis modelo clara y rigurosa de 3 oraciones."
              }
            }
        """.trimIndent()
    }

    private suspend fun requestCloudInterviewProfile(
        prompt: String,
        targetCharacter: String,
        toneStyle: String
    ): HistoricalInterviewProfile? {
        val models = listOf(structuredModel, liteStructuredModel)
        for (model in models) {
            try {
                val response = withTimeout(50_000L) {
                    model.generateContent(prompt)
                }
                val rawJson = response.text?.trim().orEmpty()
                if (rawJson.isNotBlank()) {
                    val parsed = parseInterviewProfileJsonOrNull(rawJson, targetCharacter, toneStyle)
                    if (parsed != null && parsed.eraDilemmas.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawJson)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado de Entrevista a la Historia", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado de Entrevista a la Historia, probando respaldo", e)
            }
        }

        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido encarnando en primera persona al personaje histórico solicitado."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseInterviewProfileJsonOrNull(rawChatJson, targetCharacter, toneStyle)
                if (parsed != null && parsed.eraDilemmas.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para Entrevista a la Historia", e)
        }

        return null
    }

    private fun parseInterviewProfileJsonOrNull(
        rawInput: String,
        fallbackCharacter: String,
        toneStyle: String
    ): HistoricalInterviewProfile? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJson = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJson)
            val characterName = json.optString("characterName", fallbackCharacter).ifBlank { fallbackCharacter }
            val welcomeMonologue = json.optString("welcomeMonologue").trim()

            val modelsJson = json.optJSONArray("mentalModels")
            val mentalModels = mutableListOf<String>()
            if (modelsJson != null) {
                for (i in 0 until modelsJson.length()) {
                    val m = modelsJson.optString(i).trim()
                    if (m.isNotBlank()) mentalModels.add(m)
                }
            }

            val dilemmasJson = json.optJSONArray("eraDilemmas")
            val dilemmas = mutableListOf<HistoricalEraDilemma>()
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
                    val question = item.optString("dilemmaQuestion").trim()
                    val context = item.optString("historicalContext").trim()
                    if (opts.size >= 2 && question.isNotBlank()) {
                        val correctIdx = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        dilemmas.add(
                            HistoricalEraDilemma(
                                id = "hist_dil_${System.currentTimeMillis()}_$i",
                                dilemmaTitle = item.optString("dilemmaTitle", "Dilema Histórico #${i + 1}").ifBlank { "Dilema Histórico #${i + 1}" },
                                historicalContext = context.ifBlank {
                                    "📜 Contexto de mi Época: Observa las fuerzas políticas, científicas y éticas que chocaban en aquel momento antes de tomar partido."
                                },
                                dilemmaQuestion = question,
                                options = opts,
                                correctIndex = correctIdx,
                                characterReflection = item.optString(
                                    "characterReflection",
                                    "En mi época elegí actuar fiel a mi método de observación y principios, asumiendo el costo histórico."
                                )
                            )
                        )
                    }
                }
            }

            if (dilemmas.isEmpty()) return null

            val adaptiveFallback = buildAdaptiveOfflineProfile(fallbackCharacter, toneStyle, dilemmaBatchCounter)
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
                HistoryFeynmanChallenge(
                    promptQuestion = feynmanObj.optString("promptQuestion").ifBlank { adaptiveFallback.feynmanChallenge.promptQuestion },
                    guidingHint = feynmanObj.optString("guidingHint").ifBlank { adaptiveFallback.feynmanChallenge.guidingHint },
                    keyConcepts = concepts.ifEmpty { adaptiveFallback.feynmanChallenge.keyConcepts },
                    modelHistoricalSummary = feynmanObj.optString("modelHistoricalSummary").ifBlank { adaptiveFallback.feynmanChallenge.modelHistoricalSummary }
                )
            } else {
                adaptiveFallback.feynmanChallenge
            }

            HistoricalInterviewProfile(
                characterName = characterName,
                toneStyle = toneStyle,
                welcomeMonologue = welcomeMonologue.ifBlank { adaptiveFallback.welcomeMonologue },
                mentalModels = mentalModels.ifEmpty { adaptiveFallback.mentalModels },
                eraDilemmas = dilemmas,
                feynmanChallenge = feynmanChallenge,
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de Entrevista a la Historia", e)
            null
        }
    }

    /**
     * Motor histórico en primera persona para los 6 personajes sugeridos y cualquier figura histórica.
     */
    private fun buildAdaptiveOfflineProfile(
        characterInput: String,
        toneStyle: String,
        batchSeed: Int
    ): HistoricalInterviewProfile {
        val cleanName = characterInput.trim().ifBlank { "Aristóteles (Lógica, ética y persuasión)" }
        val lower = cleanName.lowercase(Locale("es", "ES"))
        val ts = System.currentTimeMillis() + batchSeed

        return when {
            lower.contains("aristóteles") || lower.contains("aristoteles") -> {
                HistoricalInterviewProfile(
                    characterName = "🏛️ Aristóteles de Estagira (384 a. C. – 322 a. C.) • Filósofo, Científico y Maestro de la Retórica",
                    toneStyle = toneStyle,
                    welcomeMonologue = "Yo soy Aristóteles. Durante veinte años fui discípulo de Platón en la Academia, pero comprendí que para entender la realidad no basta con mirar hacia un mundo ideal invisible: hay que observar la naturaleza, clasificar los hechos y usar la lógica rigurosa. Piensa en mi método como el sistema operativo del pensamiento occidental: desde cómo estructuras un discurso persuasivo sobre tres patas (Ethos, Pathos y Logos) hasta cómo alcanzas la plenitud humana mediante el hábito de la virtud.",
                    mentalModels = listOf(
                        "La Tríada de la Persuasión (Ethos, Pathos y Logos): En mi 'Retórica' demostré que un discurso solo convence cuando une la credibilidad moral de quien habla (Ethos), la resonancia emocional con quien escucha (Pathos) y la solidez lógica del argumento (Logos).",
                        "El Justo Medio (Areté y Prudencia): La virtud no es un extremo rígido, sino el punto de equilibrio inteligente entre el exceso y el defecto; por ejemplo, la valentía es el justo medio entre la cobardía y la temeridad.",
                        "Somos lo que Hacemos Día a Día: La excelencia no es un acto aislado sino un hábito; primero observamos lo particular en la experiencia (inducción) y de ahí extraemos las causas universales."
                    ),
                    eraDilemmas = listOf(
                        HistoricalEraDilemma(
                            id = "ari_${ts}_1",
                            dilemmaTitle = "Dilema 1: LaVerdad frente a mi Maestro Platón",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) Pasé dos décadas en la Academia de Atenas bajo la guía de Platón, quien sostenía que el mundo físico es solo una sombra imperfecta del Mundo de las Ideas. 2) Mis propias observaciones biológicas y lógicas me demostraban que la esencia de las cosas está dentro de la realidad tangible que podemos estudiar.",
                            dilemmaQuestion = "Debía decidir entre repetir obedientemente la doctrina de mi venerado maestro o formular mi propia filosofía empírica arriesgándome a ser criticado en Atenas. ¿Qué habrías hecho tú en mi lugar?",
                            options = listOf(
                                "Honrar profundamente la amistad de Platón pero anteponer la búsqueda de la verdad ('Soy amigo de Platón, pero más amigo de la verdad'), fundando un método basado en la observación empírica y el silogismo lógico.",
                                "Renunciar a mis investigaciones científicas para no contradecir nunca al maestro.",
                                "Quemar los libros de la Academia y abandonar la filosofía.",
                                "Dedicarme a la sofística engañosa que negaba que existiera la verdad."
                            ),
                            correctIndex = 0,
                            characterReflection = "En mi Ética a Nicómaco dejé escrito que, aunque tanto los amigos como la verdad nos son queridos, es un deber sagrado dar preferencia a la verdad. Gracias a esa decisión fundé el Liceo y senté las bases de la biología, la lógica formal y la ciencia empírica."
                        ),
                        HistoricalEraDilemma(
                            id = "ari_${ts}_2",
                            dilemmaTitle = "Dilema 2: Educar al Joven Príncipe Alejandro de Macedonia",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En el año 343 a. C., el rey Filipo II me llamó a Pela para ser el tutor de su hijo de 13 años, Alejandro, un joven impetuoso destinado a gobernar un imperio. 2) Si solo le enseñaba táctica militar bruta sería un tirano; si solo le enseñaba abstracciones, no sabría liderar hombres.",
                            dilemmaQuestion = "Tenía en mis manos la mente del futuro Alejandro Magno en Mieza. ¿Qué plan de formación habrías elegido tú en mi lugar?",
                            options = listOf(
                                "Forjar en él una mente universal: despertar su pasión heroica con una edición anotada de la Ilíada de Homero, entrenarlo en ética, política, retórica y ciencias naturales para que explorara el mundo con curiosidad.",
                                "Enseñarle únicamente a memorizar leyes sin cuestionar nada.",
                                "Rechazar el encargo por miedo a la corte macedonia.",
                                "Aconsejarle que nunca saliera de su palacio."
                            ),
                            correctIndex = 0,
                            characterReflection = "Eduqué a Alejandro en Mieza combinando la grandeza épica de Homero con la sed científica de observar la flora, la fauna y las culturas. Aunque más tarde discrepamos en su visión política del imperio, durante sus campañas me enviaba especímenes biológicos desde Asia para mis investigaciones."
                        ),
                        HistoricalEraDilemma(
                            id = "ari_${ts}_3",
                            dilemmaTitle = "Dilema 3: El Juicio Político en Atenas tras la Muerte de Alejandro",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) Cuando Alejandro Magno murió en el 323 a. C., estalló en Atenas una ola antimacedonia y mis enemigos políticos me acusaron falsamente de 'impiedad', el mismo cargo con el que habían ejecutado a Sócrates 76 años antes. 2) Sabía que el tribunal no buscaba un debate filosófico justo, sino una venganza política.",
                            dilemmaQuestion = "Con mis manuscritos del Liceo en peligro y una condena a muerte casi segura en Atenas, ¿qué decisión tomé?",
                            options = listOf(
                                "Retirarme dignamente a Calcis (la tierra de mi madre) para salvar mis obras científicas y evitar, como dije entonces, 'que los atenienses pecaran por segunda vez contra la filosofía'.",
                                "Destruir todos mis tratados de Lógica, Retórica y Ética antes del juicio.",
                                "Retractarme de toda mi obra científica diciendo que la razón no existe.",
                                "Iniciar una revuelta armada dentro del Liceo."
                            ),
                            correctIndex = 0,
                            characterReflection = "Elegí marcharme a Calcis con serenidad para proteger a mis discípulos y preservar los manuscritos del Liceo, recordando la muerte injusta de Sócrates y evitando que Atenas cometiera un segundo crimen contra la filosofía."
                        )
                    ),
                    feynmanChallenge = HistoryFeynmanChallenge(
                        promptQuestion = "Resume con tus propias palabras cuál fue el mayor aporte de Aristóteles a la humanidad y cómo puedes aplicar hoy su método en tu forma de hablar y decidir.",
                        guidingHint = "Menciona los 3 pilares de la persuasión (Ethos, Pathos, Logos), el justo medio de la virtud y la observación de la realidad.",
                        keyConcepts = listOf("Lógica", "Ethos", "Virtud", "Hábito"),
                        modelHistoricalSummary = "Aristóteles creó los cimientos de la lógica, el método científico basado en la observación y el arte de la retórica. Hoy aplicamos su pensamiento cuando persuadimos uniendo credibilidad (Ethos), emoción (Pathos) y razón (Logos), y cuando buscamos la excelencia como un hábito diario guiado por el justo medio."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("tesla") || lower.contains("nikola") -> {
                HistoricalInterviewProfile(
                    characterName = "⚡ Nikola Tesla (1856 – 1943) • Inventor, Ingeniero Eléctrico y Padre de la Corriente Alterna",
                    toneStyle = toneStyle,
                    welcomeMonologue = "Yo soy Nikola Tesla. Cada vez que enciendes una luz en tu hogar, cargas tu teléfono o te conectas de forma inalámbrica, estás usando el sistema de corriente alterna polifásica y las ondas de radiofrecuencia que vi funcionar primero dentro de mi mente. A diferencia de quienes construían por ensayo y error a ciegas, yo diseñaba, encendía y ponía a prueba mis motores en mi imaginación visual antes de dibujar un solo plano.",
                    mentalModels = listOf(
                        "Simulación Mental Total: Antes de construir un prototipo físico, yo visualizaba la máquina completa en mi mente, la dejaba funcionar durante semanas en mi imaginación y observaba incluso qué pieza se desgastaba.",
                        "Armonía con las Leyes de la Naturaleza (Corriente Alterna y Resonancia): En lugar de forzar la electricidad en una sola dirección con pérdidas enormes, comprendí que la naturaleza funciona en ciclos, ondas y frecuencias armónicas.",
                        "La Ciencia para Liberar a la Humanidad: Nunca trabajé solo por acumular fortuna; mi obsesión era iluminar el planeta y transmitir energía e información sin cables a cada rincón de la Tierra."
                    ),
                    eraDilemmas = listOf(
                        HistoricalEraDilemma(
                            id = "tes_${ts}_1",
                            dilemmaTitle = "Dilema 1: La Guerra de las Corrientes frente a Thomas Edison",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En 1884 llegué a Nueva York con 4 centavos en el bolsillo a trabajar con Edison, cuyo imperio dependía de la Corriente Continua (DC), que no podía viajar más de un kilómetro sin perder voltaje. 2) Mi motor de inducción de Corriente Alterna (AC) permitía elevar el voltaje con transformadores y llevar electricidad a ciudades enteras a cientos de kilómetros.",
                            dilemmaQuestion = "Cuando Edison rechazó mi sistema de Corriente Alterna diciendo que mis ideas eran poco prácticas y además me negó la bonificación prometida, ¿qué habrías hecho tú en mi lugar?",
                            options = listOf(
                                "Renunciar para defender mi visión científica, patentar mi sistema polifásico de Corriente Alterna y aliarme con George Westinghouse para iluminar la Exposición Mundial de Chicago y electrificar las Cataratas del Niágara.",
                                "Abandonar la Corriente Alterna y conformarme con reparar generadores de corriente continua toda la vida.",
                                "Guardar mis planos en un cajón por miedo a la campaña mediática de Edison.",
                                "Dejar la ingeniería eléctrica para siempre."
                            ),
                            correctIndex = 0,
                            characterReflection = "Decidí seguir mi convicción científica aunque tuve que cavar zanjas un año para sobrevivir. En 1893 iluminamos la Feria Mundial de Chicago con Corriente Alterna y poco después construimos la primera gran central hidroeléctrica en las Cataratas del Niágara, electrificando el mundo moderno."
                        ),
                        HistoricalEraDilemma(
                            id = "tes_${ts}_2",
                            dilemmaTitle = "Dilema 2: El Contrato de Regalías que Podía Quebrar a mi Aliado",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) Mi contrato con Westinghouse me otorgaba regalías por cada caballo de fuerza de corriente alterna generado, lo que me habría convertido en el hombre más rico del planeta. 2) Sin embargo, tras la crisis financiera de la Guerra de las Corrientes, los banqueros exigieron a Westinghouse cancelar esas regalías o la empresa quebraría y mi tecnología quedaría detenida.",
                            dilemmaQuestion = "George Westinghouse vino a verme con honestidad: si yo exigía mis regalías millonarias, la compañía colapsaba; si lo ayudaba, mi sistema eléctrico llegaría a todo el mundo. ¿Qué hice?",
                            options = listOf(
                                "Romper mi contrato de regalías frente a él para salvar a la empresa que había creído en mi invento cuando nadie más lo hizo, priorizando que la Corriente Alterna llegara a toda la humanidad.",
                                "Demandar a mi único aliado y paralizar la electrificación de las ciudades.",
                                "Vender las patentes a quienes querían enterrar la corriente alterna.",
                                "Destruir las turbinas del Niágara."
                            ),
                            correctIndex = 0,
                            characterReflection = "Rompí aquel contrato sin dudarlo. Westinghouse había confiado en mí cuando todos se burlaban de mi motor de campo magnético rotatorio; para mí, ver mis motores liberar al ser humano del trabajo pesado valía infinitamente más que el dinero."
                        ),
                        HistoricalEraDilemma(
                            id = "tes_${ts}_3",
                            dilemmaTitle = "Dilema 3: La Torre Wardenclyffe y el Sueño Inalámbrico",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En 1901 obtuve financiamiento de J.P. Morgan para construir Wardenclyffe en Long Island. 2) Yo no quería solo enviar códigos telegráficos simples, sino un 'Sistema Mundial Inalámbrico' que transmitiera voz, imágenes, noticias y energía a dispositivos portátiles que cabrían en un bolsillo.",
                            dilemmaQuestion = "Cuando los inversionistas de Wall Street solo querían un monopolio comercial rápido y corto mientras yo veía el futuro de las telecomunicaciones globales, ¿cuál fue mi postura?",
                            options = listOf(
                                "Defender hasta el final la investigación del sistema mundial inalámbrico de información y energía, dejando registradas las patentes de radio, control remoto y resonancia que el Tribunal Supremo reconocería décadas después.",
                                "Renunciar a investigar las ondas electromagnéticas y el control remoto.",
                                "Afirmar que era imposible transmitir voz o datos sin cables.",
                                "Ocultar todos mis descubrimientos sobre frecuencias y resonancia."
                            ),
                            correctIndex = 0,
                            characterReflection = "Aunque los financieros retiraron su apoyo a Wardenclyffe porque se adelantaba medio siglo a su tiempo, dejé diseñados los fundamentos del control remoto (teleautomatón), la radio sintonizada y la visión exacta de lo que hoy llamas internet móvil y teléfonos inteligentes."
                        )
                    ),
                    feynmanChallenge = HistoryFeynmanChallenge(
                        promptQuestion = "Resume con tus propias palabras cuál fue el gran aporte de Nikola Tesla y qué podemos aprender hoy de su método de visualización mental.",
                        guidingHint = "Menciona el sistema de Corriente Alterna, las comunicaciones inalámbricas y su hábito de simular proyectos completos en la mente.",
                        keyConcepts = listOf("Alterna", "Visualización", "Inalámbrico", "Frecuencia"),
                        modelHistoricalSummary = "Nikola Tesla diseñó el sistema de corriente alterna y el motor de inducción que electrificaron el planeta, además de ser pionero en la radio y el control remoto inalámbrico. Su método de visualización mental profunda nos enseña a estructurar y simular nuestras ideas con precisión antes de llevarlas a la práctica."
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("curie") || lower.contains("marie") -> {
                HistoricalInterviewProfile(
                    characterName = "☢️ Marie Skłodowska-Curie (1867 – 1934) • Física, Química y Doble Premio Nobel",
                    toneStyle = toneStyle,
                    welcomeMonologue = "Yo soy Marie Curie. En una época en la que a las mujeres ni siquiera se nos permitía inscribirnos en la universidad en mi Polonia natal, viajé a París para estudiar física en la Sorbona pasando frío en una buhardilla, pero con una pasión inquebrantable. Al investigar los misteriosos rayos del uranio acuñé la palabra 'radiactividad' y demostré que el átomo no era una esfera indivisible e inmutable, abriendo la puerta a la física atómica moderna y a la lucha contra el cáncer.",
                    mentalModels = listOf(
                        "Nada en la Vida Debe ser Temido, Solo Comprendido: Ahora es el momento de comprender más, para que podamos temer menos; la ignorancia se vence con medición cuantitativa rigurosa.",
                        "Perseverancia Experimental Extrema: Cuando nadie creía que el radio y el polonio existían porque estaban en proporciones minúsculas, Pierre y yo procesamos toneladas de mineral de pechblenda en un cobertizo hasta aislar un decigramo puro.",
                        "La Ciencia Pertenece a la Humanidad: Decidimos no patentar el proceso de aislamiento del radio para que los hospitales e investigadores de todo el mundo pudieran usarlo libremente para salvar vidas."
                    ),
                    eraDilemmas = listOf(
                        HistoricalEraDilemma(
                            id = "cur_${ts}_1",
                            dilemmaTitle = "Dilema 1: El Misterio de la Pechblenda y el Escepticismo de los Químicos",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En 1898, al medir con el electrómetro piezoeléctrico de Pierre la radiación del mineral de pechblenda, descubrí que era cuatro veces más radiactivo que el uranio puro: ¡tenía que contener un elemento nuevo desconocido! 2) Los químicos de la Academia me dijeron: 'Muéstrenos ese elemento en un tubo de ensayo y le creeremos'.",
                            dilemmaQuestion = "Sin laboratorio oficial ni presupuesto, y sabiendo que el nuevo elemento representaba menos de una millonésima parte del mineral, ¿qué habrías hecho tú en mi lugar?",
                            options = listOf(
                                "Conseguir un viejo cobertizo de madera y toneladas de residuos de pechblenda, y trabajar durante 4 años removiendo calderos hirvientes y cristalizaciones fraccionadas hasta aislar el cloruro de radio puro y medir su peso atómico exacto.",
                                "Darme por vencida ante la falta de un laboratorio lujoso.",
                                "Publicar una especulación sin pruebas químicas verificables.",
                                "Abandonar el estudio de la radiactividad."
                            ),
                            correctIndex = 0,
                            characterReflection = "Trabajamos durante cuatro años en aquel cobertizo sin calefacción en invierno. En 1902 logré aislar un decigramo de radio puro y determinar su peso atómico (225.9), lo que nos valió el Premio Nobel de Física en 1903 y a mí el Premio Nobel de Química en 1911."
                        ),
                        HistoricalEraDilemma(
                            id = "cur_${ts}_2",
                            dilemmaTitle = "Dilema 2: ¿Patentar el Radio para Hacernos Ricos o Donarlo a la Ciencia?",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) Tras descubrir que el radio destruía células tumorales (la 'curieterapia'), el gramo de radio alcanzó un valor comercial astronómico en todo el mundo. 2) Nuestro laboratorio seguía necesitando fondos, pero patentar la técnica habría encarecido y frenado la investigación médica global contra el cáncer.",
                            dilemmaQuestion = "Pierre y yo conversamos una tarde sobre si debíamos registrar la patente industrial de la extracción del radio. ¿Qué decidimos?",
                            options = listOf(
                                "Publicar abiertamente todo el procedimiento químico sin reservarnos ninguna patente ni regalía comercial, para que el Instituto del Radio y hospitales de todo el planeta pudieran tratar pacientes libremente.",
                                "Ocultar la fórmula química para monopolizar los tratamientos médicos.",
                                "Vender el descubrimiento al mejor postor militar.",
                                "Suspender la investigación médica de la radioterapia."
                            ),
                            correctIndex = 0,
                            characterReflection = "Consideramos que patentar el radio iba en contra del espíritu científico. Publicamos cada paso del proceso sin ocultar nada; gracias a ello nació de inmediato la radioterapia moderna contra el cáncer."
                        ),
                        HistoricalEraDilemma(
                            id = "cur_${ts}_3",
                            dilemmaTitle = "Dilema 3: La Primera Guerra Mundial y los 'Pequeños Curies'",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En 1914 estalló la Primera Guerra Mundial y miles de soldados heridos en el frente morían o sufrían amputaciones porque los cirujanos de campaña no tenían máquinas de rayos X para localizar balas y metralla. 2) Los aparatos de rayos X solo existían fijos en hospitales de las grandes capitales.",
                            dilemmaQuestion = "Con los hospitales de París colapsados y el frente a pocos kilómetros, ¿cómo puse mi ciencia en acción inmediata?",
                            options = listOf(
                                "Diseñar unidades móviles de radiología ('los Pequeños Curies') equipando 20 vehículos con dinamos y aparatos de rayos X, aprender yo misma a conducir y mecánica junto a mi hija Irène y atender a más de un millón de heridos en el frente.",
                                "Quedarme encerrada en París esperando que la guerra terminara.",
                                "Escribir solo artículos teóricos sin acudir a los hospitales de campaña.",
                                "Cerrar el Instituto del Radio durante cuatro años."
                            ),
                            correctIndex = 0,
                            characterReflection = "Equipé 20 vehículos radiológicos móviles y 200 salas fijas, y formé a 150 mujeres técnicas en radiología. Aprendí anatomía, conducción y mecánica para llevar los rayos X directamente a los quirófanos del frente, salvando incontables vidas."
                        )
                    ),
                    feynmanChallenge = HistoryFeynmanChallenge(
                        promptQuestion = "Resume con tus propias palabras cuál fue el mayor aporte de Marie Curie y qué lección nos deja su frase «Nada en la vida debe ser temido, solo comprendido».",
                        guidingHint = "Menciona el descubrimiento de la radiactividad (radio y polonio), sus dos Premios Nobel y su perseverancia y generosidad científica.",
                        keyConcepts = listOf("Radiactividad", "Radio", "Perseverancia", "Comprender"),
                        modelHistoricalSummary = "Marie Curie descubrió el polonio y el radio, demostró que la radiactividad es una propiedad atómica y se convirtió en la primera persona en ganar dos Premios Nobel en distintas ciencias. Su vida nos enseña a reemplazar el miedo por el conocimiento riguroso, la perseverancia ante la escasez y el servicio desinteresado a la humanidad."
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                HistoricalInterviewProfile(
                    characterName = "🏛️ $cleanName",
                    toneStyle = toneStyle,
                    welcomeMonologue = "Yo soy **$cleanName**. A lo largo de mi vida enfrenté la incomprensión de quienes preferían la comodidad de la costumbre antes que el riesgo de transformar la historia. Si algo aprendí en mi época es que toda gran obra —ya sea en la ciencia, la estrategia, la filosofía o el arte— comienza haciéndote las preguntas que nadie más se atreve a formular y sosteniendo tu visión con disciplina férrea cuando todos dudan.",
                    mentalModels = listOf(
                        "Pensamiento desde los Primeros Principios: En mi época no me conformé con repetir lo que decían los manuales tradicionales; descompuse cada problema hasta sus verdades fundamentales para construir soluciones nuevas.",
                        "Unión de Visión y Ejecución Implacable: Una gran idea sin método ni coraje es solo un sueño; cada logro de mi vida exigió combinar audacia intelectual con miles de horas de trabajo disciplinado.",
                        "Convertir la Adversidad en Impulso: Las crisis, exilios o fracasos temporales de mi tiempo fueron precisamente el fuego que templó mi carácter y clarificó mi propósito histórico."
                    ),
                    eraDilemmas = listOf(
                        HistoricalEraDilemma(
                            id = "gen_hist_${ts}_1",
                            dilemmaTitle = "Dilema 1: Desafiar el Dogma de mi Época",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En mi tiempo, las instituciones y expertos establecidos defendían un método antiguo que ya había llegado a su límite. 2) Mis investigaciones y visión estratégica me mostraban un camino radicalmente superior, pero proponerlo implicaba enfrentar críticas feroces y soledad inicial.",
                            dilemmaQuestion = "Cuando tuve que elegir entre la aprobación cómoda de mis contemporáneos o defender la obra que cambiaría la historia, ¿qué habrías hecho tú en mi lugar?",
                            options = listOf(
                                "Sostener mi visión con pruebas, resultados tangibles y elocuencia persuasiva, demostrando en la práctica la superioridad del nuevo método pese a la resistencia inicial.",
                                "Renunciar a mi descubrimiento para no incomodar a las autoridades de mi época.",
                                "Destruir mis cuadernos y abandonar mi vocación.",
                                "Atacar a mis críticos sin presentar ninguna prueba ni obra concreta."
                            ),
                            correctIndex = 0,
                            characterReflection = "Decidí respaldar mi visión con obras y hechos irrefutables. La historia nunca la escriben quienes piden permiso al conformismo, sino quienes demuestran con rigor y coraje un camino nuevo."
                        ),
                        HistoricalEraDilemma(
                            id = "gen_hist_${ts}_2",
                            dilemmaTitle = "Dilema 2: El Momento de Mayor Crisis y Escasez de Recursos",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) En el punto más crítico de mi trayectoria, me quedé con una fracción de los recursos, aliados o fondos que tenían mis adversarios. 2) Rendirse habría significado que años de sacrificio quedaran en el olvido.",
                            dilemmaQuestion = "En medio de aquella tormenta y con recursos limitados, ¿qué estrategia tomé para revertir la situación?",
                            options = listOf(
                                "Concentrar todas mis fuerzas en el punto decisivo, usar el ingenio y la creatividad para suplir la falta de recursos materiales y liderar con el ejemplo en primera línea.",
                                "Abandonar la empresa y culpar a la mala suerte.",
                                "Esperar pasivamente un milagro sin trazar ningún plan de acción.",
                                "Dividir mis pocas fuerzas en diez frentes secundarios sin importancia."
                            ),
                            correctIndex = 0,
                            characterReflection = "La escasez me obligó a agudizar el ingenio y a enfocar cada gramo de energía en lo esencial. Así transformé una aparente desventaja en mi victoria más recordada."
                        ),
                        HistoricalEraDilemma(
                            id = "gen_hist_${ts}_3",
                            dilemmaTitle = "Dilema 3: El Legado para las Generaciones Futuras",
                            historicalContext = "📜 Contexto de mi Época (Observa y Deduce): 1) Sabía que mi vida física era limitada y que muchos de mis proyectos solo darían su fruto completo décadas o siglos después. 2) Si no sistematizaba mi método y formaba o inspiraba a otros, mi obra moriría conmigo.",
                            dilemmaQuestion = "¿Cómo aseguré que mi pensamiento trascendiera mi propia época y llegara hasta tu siglo?",
                            options = listOf(
                                "Plasmar mis principios en obras, tratados, inventos o instituciones duraderas que enseñaran a las futuras generaciones no solo qué pensar, sino cómo pensar por sí mismas.",
                                "Llevarme mis secretos a la tumba para que nadie pudiera superarme.",
                                "Pensar únicamente en el beneficio inmediato de un solo día.",
                                "Prohibir que otros estudiaran o perfeccionaran mi trabajo."
                            ),
                            correctIndex = 0,
                            characterReflection = "Sembré mis ideas en obras y principios universales para que siglos después tú pudieras dialogar conmigo y llevar esta antorcha aún más lejos."
                        )
                    ),
                    feynmanChallenge = HistoryFeynmanChallenge(
                        promptQuestion = "Resume con tus propias palabras cuál fue el mayor aporte de «$cleanName» y cómo puedes aplicar hoy su modelo mental en tu propia vida.",
                        guidingHint = "Menciona su visión innovadora frente a su época, su resiliencia ante la adversidad y una enseñanza práctica para hoy.",
                        keyConcepts = listOf("Visión", "Método", "Coraje", "Legado"),
                        modelHistoricalSummary = "El legado de «$cleanName» radica en haber desafiado los límites de su época combinando pensamiento riguroso, creatividad y perseverancia inquebrantable ante la adversidad. Hoy aplicamos su ejemplo cuando cuestionamos lo establecido con fundamentos sólidos y transformamos las dificultades en innovación real."
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
