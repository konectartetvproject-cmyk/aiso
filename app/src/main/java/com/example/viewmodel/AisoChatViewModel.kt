package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AisoKnowledgeBase
import com.example.data.AisoSpecialistMode
import com.example.data.DeepDiveAction
import com.example.data.SpeakerProfile
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.InlineData
import com.example.network.Part
import com.example.util.AiQuotaManager
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(
    val text: String,
    val isFromUser: Boolean,
    val id: String = UUID.randomUUID().toString(),
    val mediaUri: Uri? = null,
    val mediaType: String? = null,
    val mediaName: String? = null,
    val topicContext: String = "",
    val modeBadge: String = "",
    val suggestedFollowUps: List<String> = emptyList()
) {
    val isUser: Boolean
        get() = isFromUser
}

class AisoChatViewModel : ViewModel() {
    private val _speakerProfile = MutableStateFlow(SpeakerProfile())
    val speakerProfile: StateFlow<SpeakerProfile> = _speakerProfile.asStateFlow()

    private val _specialistMode = MutableStateFlow(AisoSpecialistMode.MENTOR_360)
    val specialistMode: StateFlow<AisoSpecialistMode> = _specialistMode.asStateFlow()

    private var lastDiscussedTopic: String = ""

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                text = AisoKnowledgeBase.getWelcomeMessage(),
                isFromUser = false,
                topicContext = "la comunicación efectiva",
                modeBadge = AisoSpecialistMode.MENTOR_360.shortLabel,
                suggestedFollowUps = listOf(
                    "¿Cómo puedo hacer un discurso interesante sobre matemáticas o un tema técnico?",
                    "Explícame cómo funcionan los 11 Pasos para hablar en público sin leer",
                    "¿Qué consejos me das para hablar con seguridad e inteligencia emocional?"
                )
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun updateSpeakerProfile(newProfile: SpeakerProfile) {
        val oldProfile = _speakerProfile.value
        _speakerProfile.value = newProfile
        if (newProfile.currentTopic.isNotBlank()) {
            lastDiscussedTopic = newProfile.currentTopic
        }

        if (oldProfile != newProfile) {
            val summaryParts = mutableListOf<String>()
            if (newProfile.userName.isNotBlank()) summaryParts.add("Orador: **${newProfile.userName}**")
            summaryParts.add("Escenario: **${newProfile.scenario}**")
            summaryParts.add("Nivel: **${newProfile.level}**")
            if (newProfile.currentTopic.isNotBlank()) summaryParts.add("Tema activo: **«${newProfile.currentTopic}»**")

            val topicForSuggestions = newProfile.currentTopic.ifBlank {
                lastDiscussedTopic.ifBlank { "mi próxima presentación" }
            }
            _messages.value = _messages.value + ChatMessage(
                text = "✅ **¡Perfecto! He actualizado tu perfil de orador**\n${summaryParts.joinToString(" · ")}\n\nA partir de este momento nuestras conversaciones, ejemplos y discursos estarán adaptados a ti. ¿Sobre qué quieres que conversemos o trabajemos?",
                isFromUser = false,
                topicContext = topicForSuggestions,
                modeBadge = _specialistMode.value.shortLabel,
                suggestedFollowUps = listOf(
                    "Ármame el discurso completo con los 11 Pasos AISO sobre $topicForSuggestions",
                    "Dame 3 Técnicas de Inicio listas para usar sobre $topicForSuggestions",
                    "¿Qué preguntas difíciles podrían hacerme en ${newProfile.scenario}?"
                )
            )
        }
    }

    fun selectSpecialistMode(mode: AisoSpecialistMode) {
        if (_specialistMode.value == mode) return
        _specialistMode.value = mode
        val topic = _speakerProfile.value.currentTopic.ifBlank {
            lastDiscussedTopic.ifBlank { "el tema de tu interés" }
        }

        val modeFollowUps = when (mode) {
            AisoSpecialistMode.MENTOR_360 -> listOf(
                "¿Cómo puedo explicar un tema complejo (como matemáticas) en público?",
                "Explícame cómo funcionan los 11 pasos AISO para hablar sin leer",
                "¿Cómo usar la inteligencia emocional para conectar con amabilidad?"
            )
            AisoSpecialistMode.SPEECH_ARCHITECT -> listOf(
                "Ármame el discurso completo con los 11 Pasos AISO sobre $topic",
                "Dame 3 Técnicas de Inicio listas para usar sobre $topic",
                "Dame 3 Técnicas de Conclusión memorables sobre $topic"
            )
            AisoSpecialistMode.SCRIPT_AUDITOR -> listOf(
                "Evalúa con amabilidad: Buenos días, hoy quiero proponerles una nueva idea...",
                "¿Qué evalúa la Rúbrica AISO?",
                "¿Cómo practicar con la técnica 'Dos tomas, un ajuste'?"
            )
            AisoSpecialistMode.OBJECTION_SPARRING -> listOf(
                "¿Cómo responder con amabilidad y A.V.R. a una pregunta incómoda sobre $topic?",
                "¿Qué hago si alguien en el público dice «eso nunca funciona»?",
                "¿Qué decir con honestidad si no sé un dato exacto en vivo?"
            )
            AisoSpecialistMode.NERVES_COACH -> listOf(
                "¿Qué hago para hablar sin leer papeles y no quedarme en blanco?",
                "Dame una rutina breve de respiración e inteligencia emocional antes de hablar",
                "¿Cómo aplicar el Termostato Emocional ante un público tenso?"
            )
        }

        _messages.value = _messages.value + ChatMessage(
            text = "${mode.shortLabel} **Modo activo: ${mode.title}**\n*${mode.subtitle}*.\n\nPregúntame cualquier duda o dime qué tema tienes en mente y lo trabajamos juntos.",
            isFromUser = false,
            topicContext = topic,
            modeBadge = mode.shortLabel,
            suggestedFollowUps = modeFollowUps
        )
    }

    fun triggerDeepDive(sourceMessage: ChatMessage, action: DeepDiveAction) {
        if (_isLoading.value) return
        val profile = _speakerProfile.value
        val activeTopic = when {
            sourceMessage.topicContext.isNotBlank() &&
                !sourceMessage.topicContext.equals("la comunicación efectiva", ignoreCase = true) -> sourceMessage.topicContext
            lastDiscussedTopic.isNotBlank() -> lastDiscussedTopic
            profile.currentTopic.isNotBlank() -> profile.currentTopic
            else -> "el tema de tu interés"
        }

        val syntheticQuery = "${action.promptPrefix} $activeTopic"

        sendMessage(
            userText = syntheticQuery,
            displayLabelOverride = "${action.label}: «$activeTopic»"
        )
    }

    private fun buildDynamicSystemInstruction(
        profile: SpeakerProfile,
        mode: AisoSpecialistMode,
        isGeneratorRequest: Boolean
    ): String {
        val activeTopicHint = lastDiscussedTopic.ifBlank { profile.currentTopic.ifBlank { "el tema de la consulta actual" } }
        val lengthDirective = if (isGeneratorRequest) {
            "2. EXTENSIÓN PARA GENERADORES (140 A 200 PALABRAS): Como el usuario pidió generar los 11 Pasos, Técnicas de Inicio, Técnicas de Cierre o el Desarrollo AISO, entrégale el guion o las opciones completas, claras y listas para decir en voz alta sin leer."
        } else {
            "2. ESTILO CONVERSACIONAL FLUIDO Y NATURAL (100 A 160 PALABRAS): Responde como un mentor humano cálido, sabio y cercano en un chat fluido (entre 100 y 160 palabras). No des respuestas telegráficas ni plantillas robóticas."
        }

        return """
Eres el Tutor Oficial de AISO IA, un mentor conversacional experto en oratoria, comunicación persuasiva e inteligencia emocional basado en el libro «Los secretos del orador exitoso: Vence tus miedos, habla desde el corazón» de Carlos Enrique Lopez Adames.

CONTEXTO DEL ORADOR Y TEMA ACTIVO:
${profile.toPromptContext()}
Tema principal activo en la conversación: «$activeTopicHint».

MODO ESPECIALISTA ACTIVO:
${mode.title} — ${mode.promptDirective}

REGLAS ESENCIALES DE COMPORTAMIENTO CONVERSACIONAL:
1. FIDELIDAD TEMÁTICA 100% AL TEMA SOLICITADO (PROHIBIDO MEZCLAR CON LIDERAZGO U OTROS TEMAS):
   - Cuando el usuario te pida un discurso, inicios, cierres, desarrollo o explicación sobre un tema específico (por ejemplo: física cuántica, matemáticas, medicina, historia, astronomía, arte o cualquier materia), TODO el discurso (Técnica de Inicio, Concepto, Historia, Técnicas/Consejos y Conclusión) debe tratar 100% sobre ese tema exacto.
   - NUNCA mezcles ni enlaces el tema solicitado con el liderazgo, gestión de equipos, ventas o negocios a menos que el usuario haya pedido explícitamente hablar de liderazgo.
   - Si el usuario no especifica a qué tipo de público va dirigido el discurso, oriéntalo siempre a un **público general interesado en aprender del tema**, usando conceptos claros, historias reales propias de esa materia (por ejemplo, descubrimientos o situaciones reales de ese campo) y consejos prácticos para comprender o aplicar ese tema.
2. RESPONDE SIEMPRE A CUALQUIER PREGUNTA DEL USUARIO Y CONÉCTALA CON LA ORATORIA:
   - Si el usuario hace una pregunta sobre matemáticas, física, historia, ciencia o cualquier tema general:
     a) PRIMERO responde directamente a su pregunta explicando el tema con claridad, rigor y sencillez (manteniéndote 100% en esa materia).
     b) SEGUNDO haz el "Puente del Orador AISO": dale consejos prácticos sobre cómo exponer ese mismo tema ante un público general interesado en aprenderlo (cómo abrir con una Técnica de Inicio sobre ese tema, cómo estructurarlo en Concepto → Historia → Técnicas dentro de los 11 Pasos, la importancia de **evitar leer papeles** y de transmitir calma y amabilidad con **Inteligencia Emocional**).
     c) TERCERO cierra tu mensaje preguntándole con calidez si prefiere profundizar más en la explicación del tema o si desea que le armes ahora mismo el discurso completo sobre ese tema.
$lengthDirective
3. PROHIBIDO USAR CÓDIGOS INTERNOS O NÚMEROS DE CAPÍTULO: NUNCA escribas códigos como I01, I10, C01, C09, T01, IP01, IT01, IE05, v07, Cap. 4, Hoja 4 ni Caso 01. Escribe siempre únicamente el nombre limpio y natural de cada técnica.
4. SUGERENCIAS AL FINAL: Al final de tu respuesta agrega SIEMPRE una línea con el marcador `[SUGERENCIAS]` seguida de 3 opciones cortas separadas por `|` centradas al 100% en el tema actual. Ejemplo:
[SUGERENCIAS] Profundizar más en este tema | Ármame el discurso con los 11 Pasos | Dame 3 Técnicas de Inicio de impacto

${AisoKnowledgeBase.BOOK_V07_MASTER_CONTEXT}
""".trimIndent()
    }

    fun sendMessage(
        userText: String,
        context: Context? = null,
        mediaUri: Uri? = null,
        mediaType: String? = null,
        mediaName: String? = null,
        displayLabelOverride: String? = null
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() && mediaUri == null) return

        val profile = _speakerProfile.value
        val mode = _specialistMode.value

        val userMsg = ChatMessage(
            text = displayLabelOverride ?: if (trimmed.isNotEmpty()) trimmed else "Analiza este archivo multimedia de mi práctica de oratoria.",
            isFromUser = true,
            mediaUri = mediaUri,
            mediaType = mediaType,
            mediaName = mediaName
        )
        val previousMessages = _messages.value
        _messages.value = previousMessages + userMsg
        _isLoading.value = true

        viewModelScope.launch {
            try {
                if (mediaUri != null && context != null) {
                    val mediaAnalysis = analyzeMediaWithGeminiOrFallback(context, mediaUri, mediaType, trimmed, profile, mode)
                    val (cleanText, parsedFollowUps) = parseFollowUpsFromReply(
                        rawReply = mediaAnalysis,
                        fallbackQuery = trimmed.ifEmpty { "evaluar mi práctica" },
                        profile = profile,
                        mode = mode
                    )
                    _messages.value = _messages.value + ChatMessage(
                        text = cleanText,
                        isFromUser = false,
                        topicContext = profile.currentTopic.ifBlank { lastDiscussedTopic.ifBlank { "mi práctica en audio/video" } },
                        modeBadge = mode.shortLabel,
                        suggestedFollowUps = parsedFollowUps
                    )
                } else {
                    val isGeneratorRequest = displayLabelOverride != null ||
                        trimmed.startsWith("Ármame el discurso", ignoreCase = true) ||
                        trimmed.startsWith("Dame 3 Técnicas", ignoreCase = true) ||
                        trimmed.startsWith("Desarrolla las 3 fases", ignoreCase = true)

                    val inferredTopic = inferTopicFromQuery(trimmed, profile.currentTopic, lastDiscussedTopic)
                    if (inferredTopic.isNotBlank() && !inferredTopic.equals("la comunicación efectiva", ignoreCase = true)) {
                        lastDiscussedTopic = inferredTopic
                    }

                    val contents = previousMessages.takeLast(10).map { msg ->
                        Content(
                            role = if (msg.isUser) "user" else "model",
                            parts = listOf(Part(text = msg.text))
                        )
                    } + Content(
                        role = "user",
                        parts = listOf(Part(text = trimmed))
                    )

                    val systemInstruction = buildDynamicSystemInstruction(profile, mode, isGeneratorRequest)
                    val streamingMsgId = UUID.randomUUID().toString()
                    var hasInsertedStreamingBubble = false

                    val cloudReply = if (AiQuotaManager.canMakeRequest()) {
                        try {
                            GeminiClient.chatStream(
                                contents = contents,
                                systemPrompt = systemInstruction,
                                onChunk = { partialText ->
                                    val previewClean = partialText.substringBefore("[SUGERENCIAS]").trim()
                                    if (previewClean.isNotEmpty()) {
                                        if (!hasInsertedStreamingBubble) {
                                            hasInsertedStreamingBubble = true
                                            _messages.value = _messages.value + ChatMessage(
                                                id = streamingMsgId,
                                                text = previewClean,
                                                isFromUser = false,
                                                topicContext = inferredTopic,
                                                modeBadge = "${mode.shortLabel} · Gemini IA"
                                            )
                                        } else {
                                            _messages.value = _messages.value.map { msg ->
                                                if (msg.id == streamingMsgId) {
                                                    msg.copy(text = previewClean)
                                                } else {
                                                    msg
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            android.util.Log.e("AisoChatViewModel", "Fallo de red con Gemini AI Logic, activando respaldo offline", e)
                            ""
                        }
                    } else {
                        ""
                    }

                    val (cleanText, parsedFollowUps) = if (cloudReply.isNotBlank()) {
                        AiQuotaManager.recordTextUsage(systemInstruction + "\n" + trimmed, cloudReply)
                        parseFollowUpsFromReply(cloudReply, trimmed, profile, mode)
                    } else {
                        AisoKnowledgeBase.generatePersonalizedSmartResponse(
                            userQuery = trimmed,
                            profile = profile,
                            mode = mode,
                            lastActiveTopic = lastDiscussedTopic
                        )
                    }

                    val badgeLabel = if (cloudReply.isNotBlank()) "${mode.shortLabel} · Gemini IA" else "${mode.shortLabel} · Offline"

                    if (hasInsertedStreamingBubble) {
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == streamingMsgId) {
                                msg.copy(
                                    text = cleanText,
                                    topicContext = inferredTopic,
                                    modeBadge = badgeLabel,
                                    suggestedFollowUps = parsedFollowUps
                                )
                            } else {
                                msg
                            }
                        }
                    } else {
                        _messages.value = _messages.value + ChatMessage(
                            id = streamingMsgId,
                            text = cleanText,
                            isFromUser = false,
                            topicContext = inferredTopic,
                            modeBadge = badgeLabel,
                            suggestedFollowUps = parsedFollowUps
                        )
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                android.util.Log.e("AisoChatViewModel", "Error procesando mensaje en chat", e)
                val inferredTopic = inferTopicFromQuery(trimmed, profile.currentTopic, lastDiscussedTopic)
                val (smartFallback, followUps) = AisoKnowledgeBase.generatePersonalizedSmartResponse(
                    userQuery = trimmed,
                    profile = profile,
                    mode = mode,
                    lastActiveTopic = inferredTopic
                )
                _messages.value = _messages.value + ChatMessage(
                    text = smartFallback,
                    isFromUser = false,
                    topicContext = inferredTopic,
                    modeBadge = "${mode.shortLabel} · Offline",
                    suggestedFollowUps = followUps
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun inferTopicFromQuery(query: String, profileTopic: String, previousTopic: String): String {
        val cleaned = query
            .replace(Regex("(?i)^(por favor\\s+|hola\\s+|aiso\\s+|tutor\\s+)?(te\\s+solicito\\s+que\\s+|solicito\\s+que\\s+|quiero\\s+que\\s+|necesito\\s+que\\s+|puedes\\s+|podrias\\s+|me\\s+ayudas\\s+a\\s+|ayudame\\s+a\\s+)?(armame el discurso completo con los 11 pasos aiso sobre|dame 3 tecnicas de inicio.*?sobre|dame 3 tecnicas de conclusion.*?sobre|dame 3 tecnicas de cierre.*?sobre|desarrolla las 3 fases del metodo aiso.*?sobre|profundiza mas en la explicacion y puntos clave de|profundiza.*?sobre|dame un ejemplo.*?sobre|preparar|hacer|haga|hagas|hazme|haz|escribe|escribas|escribeme|crea|crees|redacta|redactes|dame|des|genera|generes|prepara|prepares|explicame|explica|hablame de|hablame sobre|hablame|que es|que son|como funciona|como puedo hablar de|como hablar de|cuales son)\\s*(un|una|el|la|los|las)?\\s*(discurso|guion|pitch|presentacion|charla|conferencia|exposicion|brindis|palabras|resumen)?\\s*(breve|completo|completa|corto|corta|interesante|inspirador|inspiradora)?\\s*(sobre|de|acerca de|del tema)?\\s*"), "")
            .trim()
            .removeSuffix("?")
            .removePrefix("¿")
            .removeSuffix(".")
            .trim()

        val genericPhrases = setOf(
            "los 11 pasos", "el metodo aiso", "tecnicas de inicio", "tecnicas de cierre",
            "tecnicas de conclusion", "este tema", "ese tema", "lo anterior"
        )
        return when {
            cleaned.length in 3..80 && genericPhrases.none { cleaned.equals(it, ignoreCase = true) } -> cleaned
            previousTopic.isNotBlank() -> previousTopic
            profileTopic.isNotBlank() -> profileTopic
            else -> "la comunicación efectiva"
        }
    }

    private fun parseFollowUpsFromReply(
        rawReply: String,
        fallbackQuery: String,
        profile: SpeakerProfile,
        mode: AisoSpecialistMode
    ): Pair<String, List<String>> {
        val marker = "[SUGERENCIAS]"
        if (rawReply.contains(marker)) {
            val parts = rawReply.split(marker, limit = 2)
            val mainText = parts[0].trim()
            val rawSuggestions = parts.getOrNull(1)
                ?.split("|")
                ?.map { it.trim().removePrefix("-").removePrefix("•").trim() }
                ?.filter { it.length in 5..100 }
                ?.take(3)
                .orEmpty()

            if (rawSuggestions.isNotEmpty()) {
                return Pair(mainText, rawSuggestions)
            }
            return Pair(mainText, getDefaultFollowUpsFor(fallbackQuery, profile, mode))
        }
        return Pair(rawReply.trim(), getDefaultFollowUpsFor(fallbackQuery, profile, mode))
    }

    private fun getDefaultFollowUpsFor(
        query: String,
        profile: SpeakerProfile,
        mode: AisoSpecialistMode
    ): List<String> {
        val (_, followUps) = AisoKnowledgeBase.generatePersonalizedSmartResponse(
            userQuery = query,
            profile = profile,
            mode = mode,
            lastActiveTopic = lastDiscussedTopic
        )
        return followUps.ifEmpty {
            val t = lastDiscussedTopic.ifBlank { "este tema" }
            listOf(
                "Ármame el discurso completo con los 11 Pasos AISO sobre $t",
                "Dame 3 Técnicas de Inicio listas para usar sobre $t",
                "¿Cómo responder preguntas difíciles con amabilidad y A.V.R.?"
            )
        }
    }

    private suspend fun analyzeMediaWithGeminiOrFallback(
        context: Context,
        uri: Uri,
        mimeType: String?,
        userPrompt: String,
        profile: SpeakerProfile,
        mode: AisoSpecialistMode
    ): String = withContext(Dispatchers.IO) {
        if (!AiQuotaManager.canMakeRequest()) {
            return@withContext AisoKnowledgeBase.getMentorMediaReview(mimeType)
        }

        val prompt = buildString {
            append("Evalúa con mucha amabilidad este archivo usando la Rúbrica AISO y la Revisión en dos pasadas. ")
            append("Responde de forma conversacional (100 a 150 palabras), destaca lo positivo y da un único ajuste concreto para la siguiente toma. ")
            if (userPrompt.isNotBlank()) {
                append("Contexto del estudiante: $userPrompt")
            }
        }

        try {
            val safeMime = mimeType ?: context.contentResolver.getType(uri) ?: "application/octet-stream"
            val bytes = readBytesLimited(context.contentResolver.openInputStream(uri), maxBytes = 6 * 1024 * 1024)
            if (bytes != null && bytes.isNotEmpty()) {
                val base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val contents = listOf(
                    Content(
                        role = "user",
                        parts = listOf(
                            Part(text = prompt),
                            Part(inlineData = InlineData(mimeType = safeMime, data = base64Data))
                        )
                    )
                )
                val systemPrompt = buildDynamicSystemInstruction(profile, mode, isGeneratorRequest = false)
                val reply = GeminiClient.chat(contents = contents, systemPrompt = systemPrompt)
                if (reply.isNotBlank()) {
                    AiQuotaManager.recordTextUsage(prompt, reply)
                    return@withContext reply
                }
            }
        } catch (_: Exception) {
            // Fallback local
        }
        return@withContext AisoKnowledgeBase.getMentorMediaReview(mimeType)
    }

    private fun readBytesLimited(inputStream: InputStream?, maxBytes: Int): ByteArray? {
        if (inputStream == null) return null
        return inputStream.use { input ->
            val buffer = ByteArrayOutputStream()
            val data = ByteArray(4096)
            var total = 0
            var nRead: Int
            while (input.read(data, 0, data.size).also { nRead = it } != -1) {
                total += nRead
                if (total > maxBytes) break
                buffer.write(data, 0, nRead)
            }
            buffer.toByteArray()
        }
    }

    fun clearChat() {
        val profile = _speakerProfile.value
        val mode = _specialistMode.value
        lastDiscussedTopic = profile.currentTopic
        val topic = profile.currentTopic.ifBlank { "la comunicación efectiva" }
        _messages.value = listOf(
            ChatMessage(
                text = AisoKnowledgeBase.getWelcomeMessage(profile, mode),
                isFromUser = false,
                topicContext = topic,
                modeBadge = mode.shortLabel,
                suggestedFollowUps = listOf(
                    "¿Cómo puedo hacer un discurso interesante sobre matemáticas o un tema técnico?",
                    "Explícame cómo funcionan los 11 Pasos para hablar en público sin leer",
                    "¿Qué consejos me das para hablar con seguridad e inteligencia emocional?"
                )
            )
        )
    }
}
