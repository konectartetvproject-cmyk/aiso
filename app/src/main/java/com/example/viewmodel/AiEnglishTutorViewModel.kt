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

private const val TAG = "AiEnglishTutorVM"

data class AiEnglishVocabItem(
    val english: String,
    val phonetics: String,
    val spanish: String,
    val exampleEn: String,
    val exampleEs: String,
    val tipEs: String
)

data class AiEnglishExerciseItem(
    val id: String,
    val questionEs: String,
    val sentenceEn: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationEs: String
)

data class AiEnglishPronunciationChallenge(
    val targetEn: String,
    val phonetics: String,
    val spanishMeaning: String,
    val focusTipEs: String
)

data class AiEnglishLesson(
    val topic: String,
    val level: String,
    val tutorGreetingEs: String,
    val vocabItems: List<AiEnglishVocabItem>,
    val exercises: List<AiEnglishExerciseItem>,
    val pronunciationChallenges: List<AiEnglishPronunciationChallenge>,
    val isFromCloudAi: Boolean = true
)

data class PronunciationEvaluationResult(
    val targetSentence: String,
    val spokenSentence: String,
    val accuracyPercent: Int,
    val matchedWords: List<Pair<String, Boolean>>,
    val aiCoachFeedbackEs: String
)

class AiEnglishTutorViewModel : ViewModel() {

    val quickTopicSuggestions = listOf(
        "✈️ Viajes y Aeropuerto",
        "💼 Entrevista de Trabajo",
        "🍽️ Pedir en un Restaurante",
        "🗣️ Conversación Cotidiana",
        "📊 Reuniones y Negocios",
        "🧩 Phrasal Verbs Esenciales",
        "⏳ Pasado, Presente y Futuro",
        "🎤 Hablar en Público en Inglés"
    )

    val levels = listOf("Básico", "Intermedio", "Avanzado")

    private val _selectedLevel = MutableStateFlow("Intermedio")
    val selectedLevel: StateFlow<String> = _selectedLevel.asStateFlow()

    private val _topicQuery = MutableStateFlow("Viajes y Aeropuerto")
    val topicQuery: StateFlow<String> = _topicQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isGeneratingExercises = MutableStateFlow(false)
    val isGeneratingExercises: StateFlow<Boolean> = _isGeneratingExercises.asStateFlow()

    private val _isEvaluatingSpeech = MutableStateFlow(false)
    val isEvaluatingSpeech: StateFlow<Boolean> = _isEvaluatingSpeech.asStateFlow()

    private val _currentLesson = MutableStateFlow(
        buildTopicAdaptiveOfflineLesson("Viajes y Aeropuerto", "Intermedio", batchSeed = 0)
    )
    val currentLesson: StateFlow<AiEnglishLesson> = _currentLesson.asStateFlow()

    private val _selectedAnswers = MutableStateFlow<Map<String, Int>>(emptyMap())
    val selectedAnswers: StateFlow<Map<String, Int>> = _selectedAnswers.asStateFlow()

    private val _pronunciationResult = MutableStateFlow<PronunciationEvaluationResult?>(null)
    val pronunciationResult: StateFlow<PronunciationEvaluationResult?> = _pronunciationResult.asStateFlow()

    private var exerciseBatchCounter = 0

    // Schema JSON estructurado con Schema.obj según las guías de Firebase AI Logic
    private val lessonSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "topicTitle" to Schema.string("Título del tema solicitado"),
                "tutorGreetingEs" to Schema.string("Saludo breve del tutor en español sobre el tema exacto pedido"),
                "vocabItems" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "english" to Schema.string("Frase o expresión clave en inglés sobre el tema"),
                            "phonetics" to Schema.string("Pronunciación figurada para hispanohablantes entre barras, ej: /ai uud laik.../"),
                            "spanish" to Schema.string("Traducción al español"),
                            "exampleEn" to Schema.string("Oración de ejemplo en inglés sobre el tema"),
                            "exampleEs" to Schema.string("Traducción del ejemplo al español"),
                            "tipEs" to Schema.string("Consejo breve de pronunciación o uso en español")
                        )
                    ),
                    description = "4 expresiones clave en inglés exclusivas del tema pedido"
                ),
                "exercises" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "questionEs" to Schema.string("Pregunta o instrucción clara en español sobre el tema"),
                            "sentenceEn" to Schema.string("Oración en inglés del tema con ___ para completar o frase sobre la que se pregunta"),
                            "options" to Schema.array(
                                items = Schema.string("Opción de respuesta"),
                                description = "4 opciones de respuesta"
                            ),
                            "correctIndex" to Schema.integer("Índice de la respuesta correcta entre 0 y 3"),
                            "explanationEs" to Schema.string("Explicación en español de por qué es la respuesta correcta")
                        )
                    ),
                    description = "4 ejercicios interactivos con respuesta 100% sobre el tema pedido"
                ),
                "pronunciationChallenges" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "targetEn" to Schema.string("Oración en inglés sobre el tema para pronunciar con micrófono"),
                            "phonetics" to Schema.string("Pronunciación figurada para hispanohablantes"),
                            "spanishMeaning" to Schema.string("Traducción al español"),
                            "focusTipEs" to Schema.string("Consejo fonético en español")
                        )
                    ),
                    description = "3 frases en inglés sobre el tema para practicar pronunciación"
                )
            )
        )
    }

    private val structuredLessonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = lessonSchema
            }
        )
    }

    private val liteStructuredLessonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                temperature = 0.7f
                responseMimeType = "application/json"
                responseSchema = lessonSchema
            }
        )
    }

    private val coachTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.6f
            }
        )
    }

    fun selectLevel(level: String) {
        _selectedLevel.value = level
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

    fun clearPronunciationResult() {
        _pronunciationResult.value = null
    }

    fun generateLessonForTopic(customTopic: String? = null) {
        val rawTopic = (customTopic ?: _topicQuery.value).trim()
            .replace(Regex("^[✈️💼🍽️🗣️📊🧩⏳🎤]+\\s*"), "")
            .trim()
        val targetTopic = rawTopic.ifBlank { "Viajes y Aeropuerto" }
        _topicQuery.value = targetTopic
        val level = _selectedLevel.value
        exerciseBatchCounter = 0

        _isLoading.value = true
        _selectedAnswers.value = emptyMap()
        _pronunciationResult.value = null

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    _currentLesson.value = buildTopicAdaptiveOfflineLesson(targetTopic, level, exerciseBatchCounter)
                    return@launch
                }

                val prompt = buildStrictTopicJsonPrompt(targetTopic, level, variationNumber = 1)
                val parsedLesson = requestCloudLessonWithFallbacks(prompt, targetTopic, level)
                if (parsedLesson != null) {
                    _currentLesson.value = parsedLesson
                } else {
                    _currentLesson.value = buildTopicAdaptiveOfflineLesson(targetTopic, level, exerciseBatchCounter)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Timeout generando lección de inglés con IA", e)
                    _currentLesson.value = buildTopicAdaptiveOfflineLesson(targetTopic, level, exerciseBatchCounter)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando lección de inglés con Gemini, usando lección adaptada al tema", e)
                _currentLesson.value = buildTopicAdaptiveOfflineLesson(targetTopic, level, exerciseBatchCounter)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun generateMoreExercisesForCurrentTopic() {
        if (_isGeneratingExercises.value || _isLoading.value) return
        val current = _currentLesson.value
        _isGeneratingExercises.value = true
        exerciseBatchCounter += 1

        viewModelScope.launch {
            try {
                if (!AiQuotaManager.canMakeRequest()) {
                    val offlineNext = buildTopicAdaptiveOfflineLesson(current.topic, current.level, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                    return@launch
                }

                val previousSentences = current.exercises.joinToString(" | ") { it.sentenceEn }
                val prompt = buildStrictTopicJsonPrompt(
                    targetTopic = current.topic,
                    level = current.level,
                    variationNumber = exerciseBatchCounter + 1,
                    avoidSentences = previousSentences
                )

                val newLesson = requestCloudLessonWithFallbacks(prompt, current.topic, current.level)
                if (newLesson != null && newLesson.exercises.isNotEmpty()) {
                    _currentLesson.value = current.copy(
                        exercises = newLesson.exercises,
                        vocabItems = if (newLesson.vocabItems.isNotEmpty()) newLesson.vocabItems else current.vocabItems,
                        pronunciationChallenges = if (newLesson.pronunciationChallenges.isNotEmpty()) newLesson.pronunciationChallenges else current.pronunciationChallenges
                    )
                    _selectedAnswers.value = emptyMap()
                } else {
                    val offlineNext = buildTopicAdaptiveOfflineLesson(current.topic, current.level, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val offlineNext = buildTopicAdaptiveOfflineLesson(current.topic, current.level, exerciseBatchCounter)
                    _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                    _selectedAnswers.value = emptyMap()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error generando nuevos ejercicios", e)
                val offlineNext = buildTopicAdaptiveOfflineLesson(current.topic, current.level, exerciseBatchCounter)
                _currentLesson.value = current.copy(exercises = offlineNext.exercises)
                _selectedAnswers.value = emptyMap()
            } finally {
                _isGeneratingExercises.value = false
            }
        }
    }

    private fun buildStrictTopicJsonPrompt(
        targetTopic: String,
        level: String,
        variationNumber: Int,
        avoidSentences: String = ""
    ): String {
        val avoidClause = if (avoidSentences.isNotBlank()) {
            "\n- NO repitas ninguna de estas oraciones anteriores: $avoidSentences"
        } else ""

        return """
            Eres un profesor experto de inglés para hispanohablantes.
            El estudiante escribió que hoy quiere aprender y practicar EXACTAMENTE este tema: "$targetTopic" (Nivel: $level, Serie #$variationNumber).

            REGLA OBLIGATORIA DE FIDELIDAD AL TEMA:
            - ABSOLUTAMENTE TODOS los 4 ejercicios ("exercises"), las 4 expresiones ("vocabItems") y los 3 retos de voz ("pronunciationChallenges") DEBEN tratar 100% sobre "$targetTopic".
            - Prohibido usar frases genéricas como "I would like to learn more about this topic" o "step by step". Usa vocabulario real, situaciones concretas y términos en inglés propios de "$targetTopic".$avoidClause

            Devuelve un objeto JSON válido con esta estructura exacta:
            {
              "topicTitle": "$targetTopic",
              "tutorGreetingEs": "Saludo motivador en español explicando qué practicaremos hoy sobre $targetTopic",
              "vocabItems": [
                {
                  "english": "Expresión o frase en inglés sobre $targetTopic",
                  "phonetics": "/pronunciación figurada para hispanohablantes/",
                  "spanish": "Traducción al español",
                  "exampleEn": "Oración de ejemplo en inglés sobre $targetTopic",
                  "exampleEs": "Traducción del ejemplo al español",
                  "tipEs": "Consejo de pronunciación o gramática en español"
                }
              ],
              "exercises": [
                {
                  "questionEs": "Pregunta o instrucción en español sobre una situación real de $targetTopic",
                  "sentenceEn": "Oración en inglés sobre $targetTopic con ___ para completar",
                  "options": ["Opción 1", "Opción 2", "Opción 3", "Opción 4"],
                  "correctIndex": 0,
                  "explanationEs": "Explicación clara en español de por qué es correcta y qué significa la frase completa"
                }
              ],
              "pronunciationChallenges": [
                {
                  "targetEn": "Oración completa en inglés sobre $targetTopic para pronunciar",
                  "phonetics": "/pronunciación figurada/",
                  "spanishMeaning": "Significado en español",
                  "focusTipEs": "Consejo fonético en español"
                }
              ]
            }
        """.trimIndent()
    }

    private suspend fun requestCloudLessonWithFallbacks(
        prompt: String,
        targetTopic: String,
        level: String
    ): AiEnglishLesson? {
        val structuredModels = listOf(structuredLessonModel, liteStructuredLessonModel)
        for (model in structuredModels) {
            try {
                val response = withTimeout(45_000L) {
                    model.generateContent(prompt)
                }
                val rawText = response.text?.trim().orEmpty()
                if (rawText.isNotBlank()) {
                    val parsed = parseLessonJsonOrNull(rawText, targetTopic, level)
                    if (parsed != null && parsed.exercises.isNotEmpty()) {
                        AiQuotaManager.recordTextUsage(prompt, rawText)
                        return parsed
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                Log.e(TAG, "Timeout en modelo estructurado de inglés", e)
            } catch (e: Exception) {
                Log.e(TAG, "Fallo en modelo estructurado de inglés, intentando siguiente modelo", e)
            }
        }

        // Respaldo adicional con GeminiClient.chat (texto JSON libre sin restricción de schema)
        try {
            val rawChatJson = GeminiClient.chat(
                contents = listOf(Content(role = "user", parts = listOf(Part(text = prompt)))),
                systemPrompt = "Responde ÚNICAMENTE con un objeto JSON válido sin bloques markdown sobre el tema de inglés solicitado."
            )
            if (rawChatJson.isNotBlank()) {
                val parsed = parseLessonJsonOrNull(rawChatJson, targetTopic, level)
                if (parsed != null && parsed.exercises.isNotEmpty()) {
                    AiQuotaManager.recordTextUsage(prompt, rawChatJson)
                    return parsed
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
        } catch (e: Exception) {
            Log.e(TAG, "Fallo en respaldo GeminiClient.chat para lección de inglés", e)
        }

        return null
    }

    fun evaluatePronunciation(targetSentenceEn: String, spokenTranscriptEn: String) {
        val cleanTargetWords = targetSentenceEn
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val normalizedSpokenTokens = spokenTranscriptEn
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9'\\s]"), "")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val wordComparison = cleanTargetWords.map { rawWord ->
            val cleanWord = rawWord.lowercase(Locale.US).replace(Regex("[^a-z0-9']"), "")
            val isMatched = cleanWord.isNotEmpty() && normalizedSpokenTokens.any { token ->
                token == cleanWord ||
                    (cleanWord.length >= 4 && (token.startsWith(cleanWord.take(3)) || levenshtein(token, cleanWord) <= 1))
            }
            rawWord to isMatched
        }

        val matchedCount = wordComparison.count { it.second }
        val accuracy = if (cleanTargetWords.isNotEmpty()) {
            ((matchedCount.toFloat() / cleanTargetWords.size) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val missedWords = wordComparison.filter { !it.second }.map { it.first }
        val instantFeedback = when {
            accuracy >= 90 -> "¡Excelente pronunciación! Se entendió con total claridad y ritmo natural en inglés."
            accuracy >= 70 -> "¡Muy buen trabajo! Tu pronunciación es muy clara. Toca las palabras resaltadas en ámbar para escuchar su sonido exacto y pulirlas."
            else -> "¡Buen intento! Escucha primero la oración con el botón Tortuga (velocidad lenta), toca cada palabra para oír su sonido y vuelve a intentarlo con calma."
        }

        _pronunciationResult.value = PronunciationEvaluationResult(
            targetSentence = targetSentenceEn,
            spokenSentence = spokenTranscriptEn,
            accuracyPercent = accuracy,
            matchedWords = wordComparison,
            aiCoachFeedbackEs = instantFeedback
        )

        if (!AiQuotaManager.canMakeRequest()) return

        _isEvaluatingSpeech.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un coach de pronunciación en inglés para hispanohablantes.
                    Frase objetivo en inglés: "$targetSentenceEn"
                    Lo que el micrófono captó del estudiante: "$spokenTranscriptEn"
                    Precisión calculada: $accuracy%.
                    ${if (missedWords.isNotEmpty()) "Palabras que costaron un poco: ${missedWords.joinToString(", ")}" else "Pronunció todas las palabras clave correctamente."}

                    Dale una retroalimentación en español muy amable, motivadora y práctica (máximo 55 palabras): felicítalo por su esfuerzo y dale un consejo fonético concreto (con pronunciación figurada entre barras /.../) para sonar aún más natural.
                """.trimIndent()

                val response = withTimeout(30_000L) {
                    coachTextModel.generateContent(prompt)
                }
                val aiAdvice = response.text?.trim().orEmpty()
                if (aiAdvice.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, aiAdvice)
                    _pronunciationResult.value = _pronunciationResult.value?.copy(
                        aiCoachFeedbackEs = aiAdvice
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error obteniendo consejo fonético de Gemini", e)
            } finally {
                _isEvaluatingSpeech.value = false
            }
        }
    }

    private fun parseLessonJsonOrNull(
        rawInput: String,
        fallbackTopic: String,
        level: String
    ): AiEnglishLesson? {
        return try {
            val firstBrace = rawInput.indexOf('{')
            val lastBrace = rawInput.lastIndexOf('}')
            if (firstBrace == -1 || lastBrace <= firstBrace) return null
            val cleanJsonString = rawInput.substring(firstBrace, lastBrace + 1)

            val json = JSONObject(cleanJsonString)
            val topicTitle = json.optString("topicTitle", fallbackTopic).ifBlank { fallbackTopic }
            val greeting = json.optString(
                "tutorGreetingEs",
                "¡Excelente elección! Aquí tienes tus ejercicios interactivos con respuesta y práctica de sonido sobre «$fallbackTopic»."
            )

            val vocabArray = json.optJSONArray("vocabItems")
            val vocabList = mutableListOf<AiEnglishVocabItem>()
            if (vocabArray != null) {
                for (i in 0 until vocabArray.length()) {
                    val item = vocabArray.optJSONObject(i) ?: continue
                    val en = item.optString("english").trim()
                    if (en.isBlank()) continue
                    vocabList.add(
                        AiEnglishVocabItem(
                            english = en,
                            phonetics = item.optString("phonetics", "/.../"),
                            spanish = item.optString("spanish"),
                            exampleEn = item.optString("exampleEn", en),
                            exampleEs = item.optString("exampleEs"),
                            tipEs = item.optString("tipEs")
                        )
                    )
                }
            }

            val exercisesArray = json.optJSONArray("exercises")
            val exercisesList = mutableListOf<AiEnglishExerciseItem>()
            if (exercisesArray != null) {
                for (i in 0 until exercisesArray.length()) {
                    val item = exercisesArray.optJSONObject(i) ?: continue
                    val optsJson = item.optJSONArray("options")
                    val opts = mutableListOf<String>()
                    if (optsJson != null) {
                        for (j in 0 until optsJson.length()) {
                            val optText = optsJson.optString(j).trim()
                            if (optText.isNotBlank()) opts.add(optText)
                        }
                    }
                    val sentenceEn = item.optString("sentenceEn").trim()
                    if (opts.size >= 2 && sentenceEn.isNotBlank()) {
                        val safeCorrect = item.optInt("correctIndex", 0).coerceIn(0, opts.size - 1)
                        exercisesList.add(
                            AiEnglishExerciseItem(
                                id = "ex_${System.currentTimeMillis()}_$i",
                                questionEs = item.optString("questionEs", "Completa la oración correctamente:"),
                                sentenceEn = sentenceEn,
                                options = opts,
                                correctIndex = safeCorrect,
                                explanationEs = item.optString("explanationEs", "¡Respuesta verificada!")
                            )
                        )
                    }
                }
            }

            val pronArray = json.optJSONArray("pronunciationChallenges")
            val pronList = mutableListOf<AiEnglishPronunciationChallenge>()
            if (pronArray != null) {
                for (i in 0 until pronArray.length()) {
                    val item = pronArray.optJSONObject(i) ?: continue
                    val targetEn = item.optString("targetEn").trim()
                    if (targetEn.isBlank()) continue
                    pronList.add(
                        AiEnglishPronunciationChallenge(
                            targetEn = targetEn,
                            phonetics = item.optString("phonetics", "/.../"),
                            spanishMeaning = item.optString("spanishMeaning"),
                            focusTipEs = item.optString("focusTipEs")
                        )
                    )
                }
            }

            if (exercisesList.isEmpty()) return null

            val adaptiveFallback = buildTopicAdaptiveOfflineLesson(fallbackTopic, level, exerciseBatchCounter)
            AiEnglishLesson(
                topic = topicTitle,
                level = level,
                tutorGreetingEs = greeting,
                vocabItems = vocabList.ifEmpty { adaptiveFallback.vocabItems },
                exercises = exercisesList,
                pronunciationChallenges = pronList.ifEmpty { adaptiveFallback.pronunciationChallenges },
                isFromCloudAi = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando JSON de lección de inglés", e)
            null
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }

    /**
     * Generador local adaptativo por tema para que, incluso sin conexión a internet,
     * el estudiante reciba ejercicios con respuesta, vocabulario y pronunciación
     * adaptados específicamente al tema que pidió.
     */
    private fun buildTopicAdaptiveOfflineLesson(
        topic: String,
        level: String,
        batchSeed: Int
    ): AiEnglishLesson {
        val cleanTopic = topic.trim().ifBlank { "Viajes y Aeropuerto" }
        val lower = cleanTopic.lowercase(Locale("es", "ES"))
        val ts = System.currentTimeMillis() + batchSeed

        return when {
            lower.contains("viaj") || lower.contains("aeropuerto") || lower.contains("vuelo") || lower.contains("hotel") || lower.contains("turism") -> {
                AiEnglishLesson(
                    topic = cleanTopic,
                    level = level,
                    tutorGreetingEs = "¡Prepárate para viajar! He elaborado tus ejercicios con respuesta y guía de sonido sobre «$cleanTopic» (Nivel $level). Resuelve los ejercicios abajo y toca cualquier palabra en inglés para escucharla.",
                    vocabItems = listOf(
                        AiEnglishVocabItem(
                            english = "Where is the boarding gate for flight 402?",
                            phonetics = "/uer is de bór-ding gueit for flait for-ou-tu/",
                            spanish = "¿Dónde está la puerta de embarque para el vuelo 402?",
                            exampleEn = "Excuse me, where is the boarding gate for flight 402 to London?",
                            exampleEs = "Disculpe, ¿dónde está la puerta de embarque para el vuelo 402 a Londres?",
                            tipEs = "'Boarding gate' (/bór-ding gueit/) es puerta de embarque y 'Flight' se pronuncia /flait/."
                        ),
                        AiEnglishVocabItem(
                            english = "I would like a window seat, please.",
                            phonetics = "/ai uud laik a uín-dou sit plis/",
                            spanish = "Me gustaría un asiento de ventanilla, por favor.",
                            exampleEn = "If possible, I would like a window seat instead of an aisle seat.",
                            exampleEs = "Si es posible, me gustaría un asiento de ventanilla en lugar de pasillo.",
                            tipEs = "'Aisle seat' (/áil sit/, la 'S' es muda) significa asiento de pasillo."
                        ),
                        AiEnglishVocabItem(
                            english = "I only have this carry-on bag.",
                            phonetics = "/ai ón-li jav dis ká-ri-on bag/",
                            spanish = "Solo tengo este equipaje de mano.",
                            exampleEn = "I don't need to check any luggage; I only have this carry-on bag.",
                            exampleEs = "No necesito facturar equipaje; solo tengo este equipaje de mano.",
                            tipEs = "'Carry-on' (/ká-ri-on/) es el equipaje que sube contigo a la cabina del avión."
                        ),
                        AiEnglishVocabItem(
                            english = "I have a reservation under my last name.",
                            phonetics = "/ai jav a re-ser-véi-shon án-der mai last neim/",
                            spanish = "Tengo una reservación a nombre de mi apellido.",
                            exampleEn = "Good evening! I have a reservation under my last name for three nights.",
                            exampleEs = "¡Buenas noches! Tengo una reservación bajo mi apellido por tres noches.",
                            tipEs = "En hoteles y vuelos en inglés siempre se usa 'under the name of...' para decir 'a nombre de...'."
                        )
                    ),
                    exercises = listOf(
                        AiEnglishExerciseItem(
                            id = "tr_ex_${ts}_1",
                            questionEs = "1. En el aeropuerto quieres preguntar por tu puerta de embarque. Completa la frase:",
                            sentenceEn = "Excuse me, could you tell me where the ___ gate is?",
                            options = listOf("boarding", "kitchen", "homework", "ticket"),
                            correctIndex = 0,
                            explanationEs = "¡Correcto! 'Boarding gate' (/bór-ding gueit/) significa 'puerta de embarque' en cualquier aeropuerto internacional."
                        ),
                        AiEnglishExerciseItem(
                            id = "tr_ex_${ts}_2",
                            questionEs = "2. En el mostrador te preguntan si prefieres ventanilla o pasillo. ¿Cómo se dice 'asiento de pasillo'?",
                            sentenceEn = "I prefer an ___ seat so I can stretch my legs during the flight.",
                            options = listOf("aisle", "island", "alley", "roof"),
                            correctIndex = 0,
                            explanationEs = "¡Exacto! 'Aisle seat' (/áil sit/) es asiento de pasillo. Recuerda que la letra 's' en 'aisle' no suena."
                        ),
                        AiEnglishExerciseItem(
                            id = "tr_ex_${ts}_3",
                            questionEs = "3. Quieres decirle al agente que solo llevas equipaje de mano. Elige la opción correcta:",
                            sentenceEn = "I don't have suitcases to check; I only have a ___ bag.",
                            options = listOf("carry-on", "walk-in", "drive-by", "look-out"),
                            correctIndex = 0,
                            explanationEs = "¡Muy bien! 'Carry-on bag' (/ká-ri-on bag/) es el equipaje de mano que llevas contigo en cabina."
                        ),
                        AiEnglishExerciseItem(
                            id = "tr_ex_${ts}_4",
                            questionEs = "4. Al llegar al control de migración te preguntan el motivo de tu viaje. ¿Cuál es la respuesta adecuada?",
                            sentenceEn = "Officer: 'What is the purpose of your trip?' — You: 'I am here on ___ for one week.'",
                            options = listOf("vacation", "airport", "passport", "customs"),
                            correctIndex = 0,
                            explanationEs = "¡Excelente! 'I am here on vacation' (/on va-kéi-shon/) o 'on business' (/on bís-nes/) es la respuesta estándar en migración."
                        )
                    ),
                    pronunciationChallenges = listOf(
                        AiEnglishPronunciationChallenge(
                            targetEn = "Excuse me, where is the boarding gate for my flight?",
                            phonetics = "/eks-kiús mi uer is de bór-ding gueit for mai flait/",
                            spanishMeaning = "Disculpe, ¿dónde está la puerta de embarque para mi vuelo?",
                            focusTipEs = "En 'flight' (/flait/) las letras 'gh' son mudas; marca con fuerza la 'T' final."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "I would like a window seat and my boarding pass, please.",
                            phonetics = "/ai uud laik a uín-dou sit and mai bór-ding pas plis/",
                            spanishMeaning = "Me gustaría un asiento de ventanilla y mi tarjeta de embarque, por favor.",
                            focusTipEs = "Alarga ligeramente la 'i' de 'seat' (/siiit/) para distinguirla de 'sit'."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "I am traveling on vacation for ten days.",
                            phonetics = "/ai am trá-ve-ling on va-kéi-shon for ten deis/",
                            spanishMeaning = "Estoy viajando de vacaciones por diez días.",
                            focusTipEs = "Pronuncia la 'V' de 'traveling' y 'vacation' apoyando los dientes superiores sobre el labio inferior."
                        )
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("entrevista") || lower.contains("trabajo") || lower.contains("empleo") || lower.contains("cv") || lower.contains("curriculum") -> {
                AiEnglishLesson(
                    topic = cleanTopic,
                    level = level,
                    tutorGreetingEs = "¡Prepárate para destacar en tu entrevista! Aquí tienes ejercicios reales con respuesta y pronunciación para «$cleanTopic» (Nivel $level).",
                    vocabItems = listOf(
                        AiEnglishVocabItem(
                            english = "I have over five years of experience in this field.",
                            phonetics = "/ai jav óu-ver faiv íars ov eks-pí-riens in dis fild/",
                            spanish = "Tengo más de cinco años de experiencia en este campo.",
                            exampleEn = "I have over five years of experience in this field, leading cross-functional teams.",
                            exampleEs = "Tengo más de cinco años de experiencia en este campo, liderando equipos multidisciplinarios.",
                            tipEs = "Usa 'over' (/óu-ver/) antes de un número de años para decir 'más de...' con naturalidad ejecutiva."
                        ),
                        AiEnglishVocabItem(
                            english = "My greatest strength is solving complex problems.",
                            phonetics = "/mai gréi-test strengz is sól-ving kóm-pleks pró-blems/",
                            spanish = "Mi mayor fortaleza es resolver problemas complejos.",
                            exampleEn = "My greatest strength is solving complex problems under tight deadlines.",
                            exampleEs = "Mi mayor fortaleza es resolver problemas complejos bajo plazos ajustados.",
                            tipEs = "Después de 'is' o de una preposición, usa el verbo con '-ing' ('solving')."
                        ),
                        AiEnglishVocabItem(
                            english = "I am looking for a role where I can grow professionally.",
                            phonetics = "/ai am lú-king for a roul uer ai kan grou pro-fé-sho-na-li/",
                            spanish = "Estoy buscando un puesto donde pueda crecer profesionalmente.",
                            exampleEn = "I am looking for a role where I can grow professionally and add value.",
                            exampleEs = "Busco un rol donde pueda crecer profesionalmente y aportar valor.",
                            tipEs = "'Role' (/roul/) o 'Position' (/po-sí-shon/) suena mucho más profesional que 'job'."
                        ),
                        AiEnglishVocabItem(
                            english = "I thrive in collaborative and fast-paced environments.",
                            phonetics = "/ai zraiv in ko-lá-bo-ra-tiv and fast-peist en-vái-ron-ments/",
                            spanish = "Me desenvuelvo con éxito en entornos colaborativos y dinámicos.",
                            exampleEn = "Throughout my career, I have learned to thrive in fast-paced environments.",
                            exampleEs = "A lo largo de mi carrera, he aprendido a destacar en entornos dinámicos.",
                            tipEs = "'Thrive' (/zraiv/) es un verbo de alto impacto que significa prosperar o rendir al máximo."
                        )
                    ),
                    exercises = listOf(
                        AiEnglishExerciseItem(
                            id = "job_ex_${ts}_1",
                            questionEs = "1. El reclutador te pide hablar de tu experiencia laboral. Completa la frase:",
                            sentenceEn = "I have over four years of ___ managing projects and clients.",
                            options = listOf("experience", "experiment", "interview", "salary"),
                            correctIndex = 0,
                            explanationEs = "¡Correcto! 'Experience' (/eks-pí-riens/) seguido de un verbo terminado en '-ing' ('managing') es la estructura perfecta en entrevistas."
                        ),
                        AiEnglishExerciseItem(
                            id = "job_ex_${ts}_2",
                            questionEs = "2. Te preguntan: 'What is your greatest strength?' (¿Cuál es tu mayor fortaleza?). Elige la mejor estructura:",
                            sentenceEn = "My greatest ___ is communicating clearly with clients and teammates.",
                            options = listOf("strength", "strong", "force", "power"),
                            correctIndex = 0,
                            explanationEs = "¡Exacto! 'Strength' (/strengz/) es el sustantivo 'fortaleza', mientras que 'strong' es el adjetivo 'fuerte'."
                        ),
                        AiEnglishExerciseItem(
                            id = "job_ex_${ts}_3",
                            questionEs = "3. Quieres explicar por qué te interesa la vacante. Completa la oración:",
                            sentenceEn = "I am looking ___ a new challenge where I can contribute to your team.",
                            options = listOf("for", "at", "to", "with"),
                            correctIndex = 0,
                            explanationEs = "¡Muy bien! En inglés 'buscar' se dice siempre 'look for' (/luk for/)."
                        ),
                        AiEnglishExerciseItem(
                            id = "job_ex_${ts}_4",
                            questionEs = "4. Al final de la entrevista quieres agradecer la oportunidad. ¿Cuál es la frase más profesional?",
                            sentenceEn = "Thank you for considering my application; I look ___ to hearing from you.",
                            options = listOf("forward", "ahead", "after", "around"),
                            correctIndex = 0,
                            explanationEs = "¡Excelente! 'I look forward to hearing from you' significa 'Quedo atento a sus noticias con entusiasmo'."
                        )
                    ),
                    pronunciationChallenges = listOf(
                        AiEnglishPronunciationChallenge(
                            targetEn = "I have over five years of experience in this field.",
                            phonetics = "/ai jav óu-ver faiv íars ov eks-pí-riens in dis fild/",
                            spanishMeaning = "Tengo más de cinco años de experiencia en este campo.",
                            focusTipEs = "Pronuncia 'years' como /íars/ (suave) y no como /dchíars/."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "My greatest strength is solving complex problems.",
                            phonetics = "/mai gréi-test strengz is sól-ving kóm-pleks pró-blems/",
                            spanishMeaning = "Mi mayor fortaleza es resolver problemas complejos.",
                            focusTipEs = "Termina 'strength' con el sonido /z/ colocando la lengua entre los dientes."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "I look forward to working with your team.",
                            phonetics = "/ai luk fór-uard tu uór-king uiz ior tim/",
                            spanishMeaning = "Espero con entusiasmo trabajar con su equipo.",
                            focusTipEs = "Recuerda que después de 'look forward to' el verbo siempre lleva '-ing' ('working')."
                        )
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("restaurante") || lower.contains("comida") || lower.contains("cenar") || lower.contains("pedir") || lower.contains("menu") || lower.contains("menú") || lower.contains("cafe") || lower.contains("café") -> {
                AiEnglishLesson(
                    topic = cleanTopic,
                    level = level,
                    tutorGreetingEs = "¡Vamos a ordenar en inglés como un nativo! Aquí tienes tus ejercicios con respuesta y audio para «$cleanTopic» (Nivel $level).",
                    vocabItems = listOf(
                        AiEnglishVocabItem(
                            english = "Could we have a table for two, please?",
                            phonetics = "/kud ui jav a téi-bol for tu plis/",
                            spanish = "¿Nos podría dar una mesa para dos, por favor?",
                            exampleEn = "Good evening! Could we have a table for two near the window, please?",
                            exampleEs = "¡Buenas noches! ¿Podríamos tener una mesa para dos cerca de la ventana, por favor?",
                            tipEs = "Usa 'Could we have...?' para pedir mesa, menú o agua con total cortesía."
                        ),
                        AiEnglishVocabItem(
                            english = "I will have the grilled salmon with salad.",
                            phonetics = "/ai uil jav de grild sá-mon uiz sá-lad/",
                            spanish = "Voy a pedir el salmón a la parrilla con ensalada.",
                            exampleEn = "For the main course, I will have the grilled salmon with salad.",
                            exampleEs = "Como plato principal, pediré el salmón a la parrilla con ensalada.",
                            tipEs = "En inglés nunca se dice 'I take' para pedir comida; se dice 'I'll have...' o 'I would like...' y la 'L' de 'salmon' es muda (/sá-mon/)."
                        ),
                        AiEnglishVocabItem(
                            english = "What do you recommend from the menu today?",
                            phonetics = "/uat du iu re-ko-ménd from de mé-niu tu-déi/",
                            spanish = "¿Qué nos recomienda del menú hoy?",
                            exampleEn = "Everything looks delicious! What do you recommend from the menu today?",
                            exampleEs = "¡Todo se ve delicioso! ¿Qué nos recomienda del menú hoy?",
                            tipEs = "'Menu' en inglés se pronuncia '/mé-niu/' con acento en la primera sílaba."
                        ),
                        AiEnglishVocabItem(
                            english = "Could we get the check when you have a moment?",
                            phonetics = "/kud ui guet de chek uen iu jav a móu-ment/",
                            spanish = "¿Nos podría traer la cuenta cuando tenga un momento?",
                            exampleEn = "Everything was wonderful. Could we get the check when you have a moment?",
                            exampleEs = "Todo estuvo maravilloso. ¿Nos podría traer la cuenta cuando tenga un momento?",
                            tipEs = "'The check' (EE. UU.) o 'The bill' (Reino Unido) significa 'la cuenta' del restaurante."
                        )
                    ),
                    exercises = listOf(
                        AiEnglishExerciseItem(
                            id = "rest_ex_${ts}_1",
                            questionEs = "1. El mesero te pregunta qué deseas ordenar ('Are you ready to order?'). ¿Cuál es la forma natural de pedir tu plato?",
                            sentenceEn = "Yes, please. I ___ have the chicken pasta and a glass of water.",
                            options = listOf("will", "take", "making", "am"),
                            correctIndex = 0,
                            explanationEs = "¡Correcto! 'I will have...' (o 'I'll have...') es la expresión natural que usan los hablantes nativos para ordenar comida."
                        ),
                        AiEnglishExerciseItem(
                            id = "rest_ex_${ts}_2",
                            questionEs = "2. Terminaste de comer y quieres pedir la cuenta amablemente. Completa la frase:",
                            sentenceEn = "Excuse me, could we have the ___, please?",
                            options = listOf("check", "recipe", "ticket", "plate"),
                            correctIndex = 0,
                            explanationEs = "¡Exacto! En un restaurante la cuenta se pide diciendo 'the check' (/de chek/) o 'the bill' (/de bil/)."
                        ),
                        AiEnglishExerciseItem(
                            id = "rest_ex_${ts}_3",
                            questionEs = "3. Quieres pedir una mesa para cuatro personas al llegar al restaurante:",
                            sentenceEn = "Hi! Do you have a ___ for four people available?",
                            options = listOf("table", "chair", "desk", "dish"),
                            correctIndex = 0,
                            explanationEs = "¡Muy bien! 'A table for four' (/a téi-bol for for/) significa 'una mesa para cuatro'."
                        ),
                        AiEnglishExerciseItem(
                            id = "rest_ex_${ts}_4",
                            questionEs = "4. Quieres preguntar si el plato lleva algún ingrediente por alergia o preferencia:",
                            sentenceEn = "Does this dish ___ nuts or dairy?",
                            options = listOf("contain", "consist", "eating", "cooking"),
                            correctIndex = 0,
                            explanationEs = "¡Excelente! 'Does this dish contain...?' (/kon-téin/) significa '¿Este plato contiene...?'."
                        )
                    ),
                    pronunciationChallenges = listOf(
                        AiEnglishPronunciationChallenge(
                            targetEn = "Could we have a table for two near the window, please?",
                            phonetics = "/kud ui jav a téi-bol for tu níar de uín-dou plis/",
                            spanishMeaning = "¿Nos podría dar una mesa para dos cerca de la ventana, por favor?",
                            focusTipEs = "Recuerda que la 'L' en 'Could' es muda: di /kud/."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "I will have the grilled salmon with a side of vegetables.",
                            phonetics = "/ai uil jav de grild sá-mon uiz a said ov véch-ta-bols/",
                            spanishMeaning = "Pediré el salmón a la parrilla con acompañamiento de vegetales.",
                            focusTipEs = "Pronuncia 'salmon' sin la L (/sá-mon/) y 'vegetables' en 3 sílabas (/véch-ta-bols/)."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "Everything was delicious, could we have the check please?",
                            phonetics = "/é-vri-zing uas di-lí-shos kud ui jav de chek plis/",
                            spanishMeaning = "Todo estuvo delicioso, ¿nos podría traer la cuenta por favor?",
                            focusTipEs = "Pronuncia 'delicious' terminando en sonido suave '/di-lí-shos/'."
                        )
                    ),
                    isFromCloudAi = false
                )
            }

            lower.contains("negocio") || lower.contains("reunion") || lower.contains("reunión") || lower.contains("empresa") || lower.contains("oficina") -> {
                AiEnglishLesson(
                    topic = cleanTopic,
                    level = level,
                    tutorGreetingEs = "¡Domina el inglés ejecutivo! He preparado tus ejercicios con respuesta y práctica de voz sobre «$cleanTopic» (Nivel $level).",
                    vocabItems = listOf(
                        AiEnglishVocabItem(
                            english = "Let's get started with today's agenda.",
                            phonetics = "/lets guet stár-ted uiz tu-déis a-dchén-da/",
                            spanish = "Comencemos con la agenda de hoy.",
                            exampleEn = "Thank you all for joining. Let's get started with today's agenda.",
                            exampleEs = "Gracias a todos por unirse. Comencemos con la agenda de hoy.",
                            tipEs = "'Let's get started' es la frase más natural para abrir cualquier reunión de negocios."
                        ),
                        AiEnglishVocabItem(
                            english = "Could you share your thoughts on this proposal?",
                            phonetics = "/kud iu sher ior zots on dis pro-póu-sal/",
                            spanish = "¿Podrías compartir tu opinión sobre esta propuesta?",
                            exampleEn = "Before we decide, could you share your thoughts on this proposal?",
                            exampleEs = "Antes de decidir, ¿podrías compartir tu opinión sobre esta propuesta?",
                            tipEs = "En 'thoughts' (/zots/), las letras 'gh' no suenan."
                        ),
                        AiEnglishVocabItem(
                            english = "We are on track to meet our quarterly goals.",
                            phonetics = "/ui ar on trak tu mit áuar kuór-ter-li gouls/",
                            spanish = "Vamos por buen camino para cumplir nuestras metas trimestrales.",
                            exampleEn = "Thanks to the team's effort, we are on track to meet our quarterly goals.",
                            exampleEs = "Gracias al esfuerzo del equipo, vamos a tiempo para cumplir nuestras metas trimestrales.",
                            tipEs = "'On track' (/on trak/) significa 'en camino / a tiempo según lo planeado'."
                        ),
                        AiEnglishVocabItem(
                            english = "Let's summarize the next action items.",
                            phonetics = "/lets sá-ma-raiz de nekst ák-shon ái-tems/",
                            spanish = "Resumamos los próximos pasos de acción.",
                            exampleEn = "Before we wrap up, let's summarize the next action items.",
                            exampleEs = "Antes de cerrar la reunión, resumamos las próximas tareas de acción.",
                            tipEs = "'Wrap up' (/rap ap/) significa concluir o cerrar una reunión."
                        )
                    ),
                    exercises = listOf(
                        AiEnglishExerciseItem(
                            id = "biz_ex_${ts}_1",
                            questionEs = "1. Quieres indicar que el proyecto avanza según el cronograma planeado. Completa la frase:",
                            sentenceEn = "Our project is currently on ___ to launch next month.",
                            options = listOf("track", "train", "road", "floor"),
                            correctIndex = 0,
                            explanationEs = "¡Correcto! 'On track' (/on trak/) es la expresión de negocios para indicar que todo avanza según el plan."
                        ),
                        AiEnglishExerciseItem(
                            id = "biz_ex_${ts}_2",
                            questionEs = "2. Estás cerrando una reunión y quieres usar el phrasal verb ejecutivo para 'concluir'. Elige la opción correcta:",
                            sentenceEn = "We have five minutes left, so let's ___ up today's meeting.",
                            options = listOf("wrap", "walk", "sleep", "run"),
                            correctIndex = 0,
                            explanationEs = "¡Exacto! 'Wrap up' (/rap ap/) significa concluir o dar cierre a una reunión o presentación."
                        ),
                        AiEnglishExerciseItem(
                            id = "biz_ex_${ts}_3",
                            questionEs = "3. Quieres pedir la opinión de un colega sobre una propuesta:",
                            sentenceEn = "Sarah, what are your ___ on the new marketing strategy?",
                            options = listOf("thoughts", "thinks", "minds", "brains"),
                            correctIndex = 0,
                            explanationEs = "¡Muy bien! 'What are your thoughts on...?' significa '¿Cuál es tu opinión / qué piensas sobre...?'."
                        ),
                        AiEnglishExerciseItem(
                            id = "biz_ex_${ts}_4",
                            questionEs = "4. Necesitas reprogramar una llamada para otro día:",
                            sentenceEn = "Could we ___ our meeting for Thursday morning instead?",
                            options = listOf("reschedule", "repeat", "remove", "return"),
                            correctIndex = 0,
                            explanationEs = "¡Excelente! 'Reschedule' (/ri-ské-dchul/) significa reprogramar una cita o reunión."
                        )
                    ),
                    pronunciationChallenges = listOf(
                        AiEnglishPronunciationChallenge(
                            targetEn = "Thank you all for joining today's business meeting.",
                            phonetics = "/zank iu ol for dchói-ning tu-déis bís-nes mí-ting/",
                            spanishMeaning = "Gracias a todos por unirse a la reunión de negocios de hoy.",
                            focusTipEs = "Pronuncia 'business' en solo dos sílabas: '/bís-nes/'."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "We are on track to achieve our main objectives.",
                            phonetics = "/ui ar on trak tu a-chív áuar mein ob-dchék-tivs/",
                            spanishMeaning = "Vamos por buen camino para lograr nuestros objetivos principales.",
                            focusTipEs = "Marca la 'V' final en 'achieve' (/a-chív/) y 'objectives'."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "Let's wrap up and review our next action items.",
                            phonetics = "/lets rap ap and ri-viú áuar nekst ák-shon ái-tems/",
                            spanishMeaning = "Concluyamos y revisemos nuestros próximos pasos de acción.",
                            focusTipEs = "En 'wrap', la 'W' inicial es muda: se pronuncia '/rap/'."
                        )
                    ),
                    isFromCloudAi = false
                )
            }

            else -> {
                // Lección y ejercicios dinámicos adaptados directamente al tema personalizado escrito por el usuario
                AiEnglishLesson(
                    topic = cleanTopic,
                    level = level,
                    tutorGreetingEs = "¡Excelente elección! He preparado tus ejercicios interactivos con respuesta, vocabulario con audio y práctica de pronunciación sobre «$cleanTopic» (Nivel $level).",
                    vocabItems = listOf(
                        AiEnglishVocabItem(
                            english = "Let's talk about the most important aspects of $cleanTopic.",
                            phonetics = "/lets tok a-báut de moust im-pór-tant ás-pekts/",
                            spanish = "Hablemos sobre los aspectos más importantes de $cleanTopic.",
                            exampleEn = "Today we are going to focus on key vocabulary and real situations related to $cleanTopic.",
                            exampleEs = "Hoy nos enfocaremos en vocabulario clave y situaciones reales relacionadas con $cleanTopic.",
                            tipEs = "En 'talk' (/tok/), la letra 'L' es completamente muda."
                        ),
                        AiEnglishVocabItem(
                            english = "How does this apply in a real-life situation?",
                            phonetics = "/jau das dis a-plái in a ríal-laif si-chu-éi-shon/",
                            spanish = "¿Cómo se aplica esto en una situación de la vida real?",
                            exampleEn = "When studying $cleanTopic, always ask: how does this apply in a real-life situation?",
                            exampleEs = "Al estudiar $cleanTopic, pregunta siempre: ¿cómo se aplica esto en una situación real?",
                            tipEs = "'Apply' (/a-plái/) lleva el acento con fuerza en la segunda sílaba."
                        ),
                        AiEnglishVocabItem(
                            english = "I feel much more confident expressing my ideas in English.",
                            phonetics = "/ai fil mach mor kón-fi-dent eks-pré-sing mai ai-días in íng-glish/",
                            spanish = "Me siento mucho más seguro expresando mis ideas en inglés.",
                            exampleEn = "After practicing $cleanTopic aloud, I feel much more confident expressing my ideas in English.",
                            exampleEs = "Después de practicar $cleanTopic en voz alta, me siento mucho más seguro expresando mis ideas en inglés.",
                            tipEs = "'Ideas' en inglés se pronuncia '/ai-días/'."
                        ),
                        AiEnglishVocabItem(
                            english = "Could you give me a specific example about this?",
                            phonetics = "/kud iu guiv mi a spe-sí-fik eg-zám-pol a-báut dis/",
                            spanish = "¿Podrías darme un ejemplo específico sobre esto?",
                            exampleEn = "To master $cleanTopic, could you give me a specific example about this?",
                            exampleEs = "Para dominar $cleanTopic, ¿podrías darme un ejemplo específico sobre esto?",
                            tipEs = "En 'specific' (/spe-sí-fik/), empieza directo con la 'S' sin añadir una 'E' antes."
                        )
                    ),
                    exercises = listOf(
                        AiEnglishExerciseItem(
                            id = "dyn_ex_${ts}_1",
                            questionEs = "1. Quieres iniciar una conversación en inglés sobre «$cleanTopic». ¿Qué verbo completa correctamente la expresión 'Let's talk about...'?",
                            sentenceEn = "Let's ___ about the main concepts of $cleanTopic today.",
                            options = listOf("talk", "say", "tell", "telling"),
                            correctIndex = 0,
                            explanationEs = "¡Correcto! Con la preposición 'about' se usa 'talk about' (/tok a-báut/) o 'speak about' para decir 'hablar sobre «$cleanTopic»'."
                        ),
                        AiEnglishExerciseItem(
                            id = "dyn_ex_${ts}_2",
                            questionEs = "2. En una sesión sobre «$cleanTopic», quieres pedir un ejemplo práctico con cortesía. Completa la pregunta:",
                            sentenceEn = "___ you please give me a practical example related to $cleanTopic?",
                            options = listOf("Could", "Are", "Does", "Having"),
                            correctIndex = 0,
                            explanationEs = "¡Exacto! 'Could you please give me...?' (/kud iu plis guiv mi/) es la forma más natural y educada de pedir un ejemplo."
                        ),
                        AiEnglishExerciseItem(
                            id = "dyn_ex_${ts}_3",
                            questionEs = "3. Quieres expresar que estás interesado en profundizar en «$cleanTopic». Elige la preposición correcta después de 'interested':",
                            sentenceEn = "I am really interested ___ learning more vocabulary about $cleanTopic.",
                            options = listOf("in", "on", "at", "for"),
                            correctIndex = 0,
                            explanationEs = "¡Muy bien! En inglés siempre se dice 'interested in' seguido de un sustantivo o verbo terminado en '-ing' ('interested in learning')."
                        ),
                        AiEnglishExerciseItem(
                            id = "dyn_ex_${ts}_4",
                            questionEs = "4. Quieres decir que practicar en voz alta mejora tu fluidez en «$cleanTopic». Completa la oración:",
                            sentenceEn = "Practicing out loud every day helps me ___ my fluency and confidence.",
                            options = listOf("improve", "improving", "improved", "improves"),
                            correctIndex = 0,
                            explanationEs = "¡Excelente! Después de 'helps me' el verbo va en su forma base ('improve' /im-prúv/, mejorar)."
                        )
                    ),
                    pronunciationChallenges = listOf(
                        AiEnglishPronunciationChallenge(
                            targetEn = "I am practicing my English pronunciation every single day.",
                            phonetics = "/ai am prák-ti-sing mai íng-glish pro-nan-si-éi-shon é-vri sín-gol dei/",
                            spanishMeaning = "Estoy practicando mi pronunciación en inglés todos los días.",
                            focusTipEs = "Cuidado con 'pronunciation': se dice '/pro-nan-si-éi-shon/' (no 'pronounciation')."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "Could you give me a clear example in a real situation?",
                            phonetics = "/kud iu guiv mi a klíar eg-zám-pol in a ríal si-chu-éi-shon/",
                            spanishMeaning = "¿Podrías darme un ejemplo claro en una situación real?",
                            focusTipEs = "En 'situation' el sonido central es '/si-chu-éi-shon/'."
                        ),
                        AiEnglishPronunciationChallenge(
                            targetEn = "I feel confident speaking and sharing my ideas in English.",
                            phonetics = "/ai fil kón-fi-dent spí-king and shé-ring mai ai-días in íng-glish/",
                            spanishMeaning = "Me siento seguro hablando y compartiendo mis ideas en inglés.",
                            focusTipEs = "Empieza 'speaking' directo con el siseo '/ssspí-king/' sin agregar una 'E' al principio."
                        )
                    ),
                    isFromCloudAi = false
                )
            }
        }
    }
}
