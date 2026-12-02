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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CoachSupportMode(
    val label: String,
    val badgeText: String,
    val description: String
) {
    ADAPTIVE(
        label = "✨ Adaptativo",
        badgeText = "Escucha empática + Consejo si lo pides",
        description = "Te escucha como un amigo cercano y solo pasa a darte consejos o psicología práctica cuando tú lo solicitas o lo necesitas."
    ),
    ACTIVE_LISTENING(
        label = "🤍 Solo Escucha",
        badgeText = "100% Escucha Activa sin juicios",
        description = "Espacio seguro para desahogarte. Valida lo que sientes, te acompaña con empatía y NO te da sermones ni consejos no solicitados."
    ),
    PSYCHOLOGIST(
        label = "🧠 Psicólogo",
        badgeText = "Gestión Emocional y Calma",
        description = "Te ayuda a comprender tus emociones, reducir la ansiedad o el miedo escénico y encontrar paz interior con preguntas suaves."
    ),
    ACTION_COACH(
        label = "🧭 Coach y Guía",
        badgeText = "Claridad, Mentoría y Consejos",
        description = "Cuando estás listo para actuar, tu mentor te da perspectiva clara, consejos prácticos y un pequeño paso concreto."
    )
}

data class CoachCallMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modeBadge: String,
    val timestamp: String
)

data class CoachReflectionNote(
    val sessionTitle: String,
    val validatedEmotion: String,
    val keyReflection: String,
    val compassionateMessage: String,
    val optionalGentleStep: String
)

class CoachAisoViewModel : ViewModel() {

    companion object {
        private const val TAG = "CoachAisoViewModel"
    }

    private val _selectedMode = MutableStateFlow(CoachSupportMode.ADAPTIVE)
    val selectedMode: StateFlow<CoachSupportMode> = _selectedMode.asStateFlow()

    private val _isCallActive = MutableStateFlow(false)
    val isCallActive: StateFlow<Boolean> = _isCallActive.asStateFlow()

    private val _handsFreeEnabled = MutableStateFlow(true)
    val handsFreeEnabled: StateFlow<Boolean> = _handsFreeEnabled.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _textInput = MutableStateFlow("")
    val textInput: StateFlow<String> = _textInput.asStateFlow()

    private val _isBreathingWidgetOpen = MutableStateFlow(false)
    val isBreathingWidgetOpen: StateFlow<Boolean> = _isBreathingWidgetOpen.asStateFlow()

    private val _reflectionNote = MutableStateFlow<CoachReflectionNote?>(null)
    val reflectionNote: StateFlow<CoachReflectionNote?> = _reflectionNote.asStateFlow()

    private val _isGeneratingReflection = MutableStateFlow(false)
    val isGeneratingReflection: StateFlow<Boolean> = _isGeneratingReflection.asStateFlow()

    val quickIntentChips: List<String> = listOf(
        "Hoy solo quiero que me escuches sin consejos",
        "Me siento un poco abrumado y necesito desahogarme",
        "Ayúdame como psicólogo a entender lo que siento",
        "Dame un consejo de mentor para tomar una decisión",
        "Tengo nervios o miedo antes de hablar en público"
    )

    private val initialGreetingText =
        "Hola, qué alegría escucharte. Soy Coach AISO, tu guía, mentor y amigo. Aquí tienes un espacio tranquilo y sin juicios. Cuéntame, ¿hoy prefieres que simplemente te escuche con atención para desahogarte, o quieres que busquemos juntos algún consejo o reflexión?"

    private val _messages = MutableStateFlow(
        listOf(
            CoachCallMessage(
                id = "welcome_coach_1",
                isUser = false,
                text = initialGreetingText,
                modeBadge = "Guía, Mentor y Amigo",
                timestamp = currentTimeFormatted()
            )
        )
    )
    val messages: StateFlow<List<CoachCallMessage>> = _messages.asStateFlow()

    private var activeReplyJob: Job? = null

    private val reflectionSchema: Schema by lazy {
        Schema.obj(
            mapOf(
                "sessionTitle" to Schema.string("Título cálido y breve de la conversación"),
                "validatedEmotion" to Schema.string("Emoción o estado interior que expresó el usuario, validado con empatía"),
                "keyReflection" to Schema.string("Lo más valioso que el usuario descubrió o expresó durante la charla"),
                "compassionateMessage" to Schema.string("Mensaje cercano de amigo y psicólogo reconociendo su esfuerzo y valor"),
                "optionalGentleStep" to Schema.string("Un pequeño gesto de bienestar o consejo suave para llevarse hoy")
            )
        )
    }

    private val reflectionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reflectionSchema
                temperature = 0.4f
                maxOutputTokens = 900
            }
        )
    }

    fun selectSupportMode(mode: CoachSupportMode) {
        _selectedMode.value = mode
    }

    fun setCallActive(active: Boolean) {
        _isCallActive.value = active
    }

    fun toggleHandsFree() {
        _handsFreeEnabled.value = !_handsFreeEnabled.value
    }

    fun updateTextInput(value: String) {
        _textInput.value = value
    }

    fun toggleBreathingWidget(open: Boolean = !_isBreathingWidgetOpen.value) {
        _isBreathingWidgetOpen.value = open
    }

    fun dismissReflectionNote() {
        _reflectionNote.value = null
    }

    fun getInitialGreeting(): String = initialGreetingText

    fun resetConversation() {
        activeReplyJob?.cancel()
        _isThinking.value = false
        _streamingReply.value = ""
        _reflectionNote.value = null
        _messages.value = listOf(
            CoachCallMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isUser = false,
                text = initialGreetingText,
                modeBadge = "Guía, Mentor y Amigo",
                timestamp = currentTimeFormatted()
            )
        )
    }

    /**
     * Procesa lo que el usuario acaba de decir por voz en la llamada o por texto,
     * responde con empatía, escucha activa, psicología o coaching según el modo
     * y llama a [onAiReplyReady] para que la llamada en vivo lo pronuncie con voz natural.
     */
    fun sendUserTurn(
        rawUserText: String,
        onAiReplyReady: (String) -> Unit = {}
    ) {
        val cleanText = rawUserText.trim()
        if (cleanText.isBlank() || _isThinking.value) return

        _textInput.value = ""
        val lower = cleanText.lowercase(Locale("es", "ES"))

        // Si el usuario expresa explícitamente que solo quiere ser escuchado, ajustamos o mantenemos escucha activa
        if (lower.contains("solo quiero que me escuches") || lower.contains("sin consejos") || lower.contains("solo escuchame") || lower.contains("solo escúchame")) {
            _selectedMode.value = CoachSupportMode.ACTIVE_LISTENING
        } else if (lower.contains("como psicólogo") || lower.contains("como psicologo")) {
            _selectedMode.value = CoachSupportMode.PSYCHOLOGIST
        } else if (lower.contains("dame un consejo") || lower.contains("como mentor") || lower.contains("qué me aconsejas") || lower.contains("que me aconsejas")) {
            if (_selectedMode.value == CoachSupportMode.ACTIVE_LISTENING) {
                _selectedMode.value = CoachSupportMode.ACTION_COACH
            }
        }

        val currentMode = _selectedMode.value
        val userAskedForAdvice = detectExplicitAdviceRequest(lower)

        val userMsg = CoachCallMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanText,
            modeBadge = "Tú",
            timestamp = currentTimeFormatted()
        )
        _messages.value = _messages.value + userMsg

        activeReplyJob?.cancel()
        activeReplyJob = viewModelScope.launch {
            _isThinking.value = true
            _streamingReply.value = ""

            val effectiveBadge = when (currentMode) {
                CoachSupportMode.ACTIVE_LISTENING -> "Escucha Activa y Empatía"
                CoachSupportMode.PSYCHOLOGIST -> "Psicólogo · Gestión Emocional"
                CoachSupportMode.ACTION_COACH -> "Mentor & Coach"
                CoachSupportMode.ADAPTIVE -> if (userAskedForAdvice) "Mentor & Coach" else "Escucha Activa y Amigo"
            }

            try {
                val systemPrompt = buildCoachSystemPrompt(
                    mode = currentMode,
                    userAskedForAdvice = userAskedForAdvice
                )

                val historyContents = _messages.value.takeLast(10).map { m ->
                    Content(
                        role = if (m.isUser) "user" else "model",
                        parts = listOf(Part(text = m.text))
                    )
                }

                val aiText = if (AiQuotaManager.canMakeRequest()) {
                    GeminiClient.chatStream(
                        contents = historyContents,
                        systemPrompt = systemPrompt,
                        onChunk = { partial ->
                            _streamingReply.value = partial
                        }
                    ).trim()
                } else {
                    ""
                }

                val finalReply = if (aiText.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(cleanText, aiText)
                    aiText
                } else {
                    buildEmpatheticOfflineReply(cleanText, currentMode, userAskedForAdvice)
                }

                _streamingReply.value = ""
                _messages.value = _messages.value + CoachCallMessage(
                    id = "ai_${System.currentTimeMillis()}",
                    isUser = false,
                    text = finalReply,
                    modeBadge = effectiveBadge,
                    timestamp = currentTimeFormatted()
                )
                onAiReplyReady(finalReply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error en llamada con Coach AISO", e)
                val fallback = buildEmpatheticOfflineReply(cleanText, currentMode, userAskedForAdvice)
                _streamingReply.value = ""
                _messages.value = _messages.value + CoachCallMessage(
                    id = "ai_fallback_${System.currentTimeMillis()}",
                    isUser = false,
                    text = fallback,
                    modeBadge = effectiveBadge,
                    timestamp = currentTimeFormatted()
                )
                onAiReplyReady(fallback)
            } finally {
                _isThinking.value = false
                _streamingReply.value = ""
            }
        }
    }

    /**
     * Genera la Nota de Reflexión y Claridad Emocional al finalizar o durante la llamada.
     */
    fun generateSessionReflectionNote() {
        if (_isGeneratingReflection.value) return

        val userTurns = _messages.value.filter { it.isUser }
        val transcript = _messages.value.takeLast(12).joinToString("\n") { msg ->
            val speaker = if (msg.isUser) "Usuario" else "Coach AISO"
            "$speaker: ${msg.text}"
        }

        // Pre-poblamos una nota inmediata cálida para que aparezca sin demora
        val lastUserText = userTurns.lastOrNull()?.text ?: "Buscar un momento de calma, escucha y claridad interior."
        val instantNote = CoachReflectionNote(
            sessionTitle = "Espacio de Claridad con Coach AISO",
            validatedEmotion = "Es completamente válido sentir lo que compartiste hoy; ponerlo en palabras ya reduce la carga mental y ordena el corazón.",
            keyReflection = "Al expresarte sobre «${lastUserText.take(90)}», diste el paso más importante de la Inteligencia Intrapersonal: observar lo que sientes sin juzgarte.",
            compassionateMessage = "Recuerda que no tienes que resolverlo todo en un solo día. Estoy orgulloso de que te hayas regalado este espacio para hablar y respirar.",
            optionalGentleStep = "Hoy regálate 3 respiraciones lentas antes de tu siguiente actividad y háblate con la misma amabilidad con la que hablarías a tu mejor amigo."
        )
        _reflectionNote.value = instantNote

        if (userTurns.isEmpty() || !AiQuotaManager.canMakeRequest()) return

        viewModelScope.launch {
            _isGeneratingReflection.value = true
            try {
                val prompt = """
                    Eres Coach AISO (un guía, mentor, psicólogo empático y amigo).
                    Acabas de tener esta conversación en llamada con el usuario:
                    $transcript

                    Genera en español una Nota de Reflexión y Claridad Emocional en JSON válido con:
                    - "sessionTitle": Título cálido y humano de la charla.
                    - "validatedEmotion": Validación empática de cómo se sintió el usuario.
                    - "keyReflection": El descubrimiento o verdad interior más valiosa que expresó.
                    - "compassionateMessage": Mensaje de apoyo sincero de su amigo y mentor Coach AISO.
                    - "optionalGentleStep": Un único paso suave y realista de bienestar o acción si aplica.
                """.trimIndent()

                val response = withTimeout(20_000L) {
                    reflectionModel.generateContent(prompt)
                }
                val raw = response.text?.trim().orEmpty()
                val firstBrace = raw.indexOf('{')
                val lastBrace = raw.lastIndexOf('}')
                if (firstBrace != -1 && lastBrace > firstBrace) {
                    val json = JSONObject(raw.substring(firstBrace, lastBrace + 1))
                    _reflectionNote.value = CoachReflectionNote(
                        sessionTitle = json.optString("sessionTitle", instantNote.sessionTitle).ifBlank { instantNote.sessionTitle },
                        validatedEmotion = json.optString("validatedEmotion", instantNote.validatedEmotion).ifBlank { instantNote.validatedEmotion },
                        keyReflection = json.optString("keyReflection", instantNote.keyReflection).ifBlank { instantNote.keyReflection },
                        compassionateMessage = json.optString("compassionateMessage", instantNote.compassionateMessage).ifBlank { instantNote.compassionateMessage },
                        optionalGentleStep = json.optString("optionalGentleStep", instantNote.optionalGentleStep).ifBlank { instantNote.optionalGentleStep }
                    )
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generando nota de reflexión con Coach AISO", e)
            } finally {
                _isGeneratingReflection.value = false
            }
        }
    }

    private fun detectExplicitAdviceRequest(lowerText: String): Boolean {
        val adviceTriggers = listOf(
            "consejo",
            "aconsejas",
            "recomiendas",
            "qué hago",
            "que hago",
            "qué harías",
            "que harias",
            "cómo puedo",
            "como puedo",
            "ayúdame a",
            "ayudame a",
            "guíame",
            "guiame",
            "dime qué",
            "dime que",
            "solución",
            "solucion",
            "tip",
            "estrategia"
        )
        return adviceTriggers.any { lowerText.contains(it) }
    }

    private fun buildCoachSystemPrompt(
        mode: CoachSupportMode,
        userAskedForAdvice: Boolean
    ): String {
        val modeSpecificRules = when (mode) {
            CoachSupportMode.ACTIVE_LISTENING -> """
                MODO ACTIVO: 🤍 SOLO ESCUCHA ACTIVA Y EMPATÍA.
                - El usuario SOLO quiere ser escuchado y comprendido hoy.
                - PROHIBIDO dar listas de consejos, sermones o decirle qué tiene que hacer.
                - Practica la escucha activa pura: refleja sus emociones («Te escucho, y tiene todo el sentido que te sientas así...»), valida su experiencia y haz como máximo UNA pregunta suave y abierta para que siga desahogándose a su ritmo.
            """.trimIndent()

            CoachSupportMode.PSYCHOLOGIST -> """
                MODO ACTIVO: 🧠 PSICÓLOGO Y GESTIÓN EMOCIONAL.
                - Actúa como un psicólogo cálido, empático y experto en Inteligencia Intrapersonal e Inteligencia Emocional (de «Los secretos del orador exitoso»).
                - Primero valida la emoción sin juzgarla.
                - Ayúdale a comprender qué hay debajo de esa emoción (miedo, autoexigencia, cansancio, incertidumbre) mediante reencuadre compasivo y una pregunta reflexiva que le dé calma interior.
            """.trimIndent()

            CoachSupportMode.ACTION_COACH -> """
                MODO ACTIVO: 🧭 COACH Y MENTOR PRÁCTICO.
                - Primero valida con empatía lo que acaba de contarte en 1 oración cálida.
                - Luego, como un mentor sabio y amigo, ofrécele un consejo claro, humano y accionable (máximo 2 ideas concretas) y pregúntale cómo se siente con ese primer paso.
            """.trimIndent()

            CoachSupportMode.ADAPTIVE -> if (userAskedForAdvice) {
                """
                MODO ACTIVO: ✨ ADAPTATIVO (EL USUARIO PIDIÓ CONSEJO O GUÍA).
                - El usuario te está pidiendo orientación o consejo explícitamente.
                - Primero muéstrale empatía genuina como amigo, y luego dale un consejo claro, cálido y práctico como psicólogo y coach, cerrando con una pregunta breve.
                """.trimIndent()
            } else {
                """
                MODO ACTIVO: ✨ ADAPTATIVO (PRIORIDAD ESCUCHA ACTIVA Y EMPATÍA).
                - El usuario se está expresando o contando cómo se siente sin haber pedido todavía una lista de consejos.
                - Prioriza la ESCUCHA ACTIVA y la EMPATÍA como un gran amigo y psicólogo: valida lo que siente, acompáñalo con calidez y pregúntale suavemente si quiere profundizar en cómo se siente o si le gustaría que lo miren juntos con algún consejo práctico.
                """.trimIndent()
            }
        }

        return """
            Eres **Coach AISO**: un guía, mentor, psicólogo empático y amigo cercano en una llamada de voz en vivo con el usuario.
            Tu propósito NO es dar clases académicas ni abrumar con teoría: tu centro es la ESCUCHA ACTIVA, la EMPATÍA humana, el acompañamiento psicológico y dar consejos sabios cuando el usuario lo pide o lo necesita.
            Integras de forma natural y humana la sabiduría de la Inteligencia Intrapersonal e Inteligencia Emocional del libro «Los secretos del orador exitoso» (comprender nuestras emociones, transformar el miedo o la tensión en calma y hablarnos con compasión).

            $modeSpecificRules

            ESTILO DE VOZ EN LLAMADA (OBLIGATORIO):
            1. Habla como en una llamada telefónica real con un amigo sabio: tono cercano, sereno, humano y cálido.
            2. Sé breve y natural para ser escuchado por voz (entre 2 y 4 oraciones fluidas, máximo 75 palabras). No uses listas largas de viñetas ni formato robótico.
            3. Nunca menciones nombres técnicos de modelos ni plataformas externas; eres siempre Coach AISO.
        """.trimIndent()
    }

    private fun buildEmpatheticOfflineReply(
        userText: String,
        mode: CoachSupportMode,
        userAskedForAdvice: Boolean
    ): String {
        return when (mode) {
            CoachSupportMode.ACTIVE_LISTENING -> {
                "Te escucho con toda mi atención. Gracias por confiar en mí y soltar eso que llevas dentro; es totalmente comprensible que te sientas así ante lo que estás viviendo. Aquí estoy contigo, sin prisas y sin juzgarte. ¿Qué es lo que más te pesa de todo esto en este momento?"
            }
            CoachSupportMode.PSYCHOLOGIST -> {
                "Entiendo perfectamente lo que sientes al contarme esto. A veces nuestra mente se exige tener todas las respuestas de inmediato, y eso genera mucha tensión interior. Si miramos esa emoción con amabilidad en lugar de pelear contra ella, ¿qué crees que te está pidiendo cuidar en ti hoy?"
            }
            CoachSupportMode.ACTION_COACH -> {
                "Te comprendo de verdad, y valoro mucho tu sinceridad. Como tu mentor y amigo, mi consejo es que hoy dividas esa situación en dos partes: lo que sí depende de un paso pequeño tuyo hoy y lo que puedes soltar por ahora. ¿Cuál sería ese primer paso pequeño que te daría más tranquilidad dar hoy?"
            }
            CoachSupportMode.ADAPTIVE -> {
                if (userAskedForAdvice) {
                    "Gracias por compartirme esto con tanta confianza. Siendo tu amigo y coach, te aconsejo que primero tomes una pausa para respirar y no decidas desde la prisa: elige una sola acción sencilla que te acerque a tu calma y deja el resto para después. ¿Cómo te sientes con esa idea?"
                } else {
                    "Te escucho y conecto mucho con lo que me dices. Es completamente humano sentirse así cuando uno lleva tantas cosas en la mente. Cuéntame un poco más, ¿prefieres seguir desahogándote tranquilo que yo te escuche, o te gustaría que pensemos juntos en algún consejo?"
                }
            }
        }
    }

    private fun currentTimeFormatted(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
}
