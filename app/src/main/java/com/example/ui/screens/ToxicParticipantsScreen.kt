package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.rememberInAppSpeechController
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

data class ToxicQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctAnswerIndex: Int
)

data class ToxicParticipant(
    val archetypeTitle: String,
    val emoji: String,
    val badgeLabel: String,
    val name: String,
    val description: String,
    val action: String,
    val openingAttack: String,
    val scenarios: List<ToxicQuizQuestion>
)

val toxicParticipantsList = listOf(
    ToxicParticipant(
        archetypeTitle = "Ernesto el Erudito",
        emoji = "🎓",
        badgeLabel = "Hiper-Técnico",
        name = "Ernesto el Erudito (Quien corrige o añade detalles constantemente)",
        description = "Interrumpe para matizar términos técnicos, citar excepciones o agregar datos secundarios con el fin de exhibir conocimiento y desviar el ritmo de tu explicación principal.",
        action = "Aplicar el Capote Verbal A.V.R. (Agradecer, Valorar y Redirigir) y la secuencia Observa → Comprueba → Responde → Limita y continúa. Reconoce el matiz sin discutir por tener la razón y ofrece revisar detalles específicos al finalizar.",
        openingAttack = "Disculpa que te interrumpa, pero esa cifra que acabas de dar ignora por completo las tres excepciones metodológicas del último informe técnico. Si no precisas eso, tu conclusión carece de rigor.",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Estás explicando un concepto clave y Ernesto el Erudito te interrumpe diciendo: 'En realidad, ese indicador tiene tres excepciones técnicas adicionales...'. ¿Cómo aplicas A.V.R.?",
                options = listOf(
                    "Debates con él frente a todos para demostrar que dominas las excepciones.",
                    "Agradeces el matiz, valoras su precisión y rediriges: 'Gracias por señalar ese detalle técnico; para el propósito general de hoy nos enfocaremos en la base común y al cierre revisamos esas excepciones'.",
                    "Le dices que si quiere puede pasar al frente a dar la sesión."
                ),
                correctAnswerIndex = 1
            ),
            ToxicQuizQuestion(
                question = "Minutos después vuelve a levantar la mano para agregar otro tecnicismo menor. ¿Qué haces?",
                options = listOf(
                    "Acuerdas con serenidad reunir las precisiones adicionales al final para cuidar el tiempo de todo el grupo.",
                    "Ignoras su mano el resto de la presentación.",
                    "Detienes el tema principal para discutir cada detalle."
                ),
                correctAnswerIndex = 0
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Susana la Sniper",
        emoji = "🎯",
        badgeLabel = "Francotiradora Verbal",
        name = "Susana la Sniper (Comentarios hirientes, sarcasmo o tono elevado)",
        description = "Lanza un comentario sarcástico, ataque directo a tu credibilidad o eleva el volumen buscando provocar una reacción emocional defensiva frente al auditorio.",
        action = "Activar el Escudo de la Serenidad y el Termostato Emocional: hacer una Pausa Estratégica de 2 segundos, no tomar la crítica como ataque personal, bajar la intensidad, reformular hacia hechos verificables y establecer límites claros.",
        openingAttack = "Todo eso suena muy bonito en tus diapositivas, pero se nota que jamás has tenido que resolver este problema en la vida real bajo presión.",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Susana la Sniper dice con sarcasmo: 'Lo que propones suena muy bonito en teoría, pero se nota que no conoces el trabajo real'. ¿Cómo respondes?",
                options = listOf(
                    "Confrontas su comentario enumerando todos tus títulos y años de experiencia.",
                    "Haces una pausa de 2 segundos, mantienes el tono sereno y reformulas hacia el hecho: 'Entiendo que te preocupa cómo aplicarlo bajo la carga diaria de trabajo. Veamos un caso concreto de implementación paso a paso'.",
                    "Le ordenas que se calme inmediatamente."
                ),
                correctAnswerIndex = 1
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Nicanor el Negativo",
        emoji = "🌧️",
        badgeLabel = "Escéptico Crónico",
        name = "Nicanor el Negativo (Quien repite «aquí eso nunca funciona»)",
        description = "Reitera objeciones cerradas basadas en fracasos pasados, contagia pesimismo y frena el avance hacia las soluciones prácticas.",
        action = "Validar la preocupación histórica antes de responder, convertir la objeción en información útil y abrir al grupo preguntando qué condición concreta sí permitiría dar un primer paso realizable hoy.",
        openingAttack = "Mira, no perdamos el tiempo: eso mismo ya lo intentamos hace tres años aquí y fue un fracaso total. En esta organización nadie va a cambiar.",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Propones una mejora en la comunicación del equipo y Nicanor afirma: 'Eso ya se intentó hace años y nunca funcionó'. ¿Cuál es tu mejor decisión?",
                options = listOf(
                    "Decirle que tiene una mentalidad negativa.",
                    "Validar y redirigir: 'Gracias por mencionarlo; conocer qué dificultó aquel intento es muy útil. ¿Qué ajuste concreto creen ustedes que haría viable probar hoy una versión más sencilla?'",
                    "Cambiar de tema sin responder."
                ),
                correctAnswerIndex = 1
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Carlos el Cotorro",
        emoji = "🗣️",
        badgeLabel = "Acaparador de Turno",
        name = "Carlos el Cotorro (Quien encadena preguntas o prolonga su turno)",
        description = "Formula tres o cuatro preguntas seguidas sin dejar responder, o convierte su turno de pregunta en un monólogo extenso que consume el tiempo del auditorio.",
        action = "Cuidar los turnos del grupo: escuchar con atención, aprovechar su primera pausa respiratoria, resumir su idea central y pedir con amabilidad que elija la pregunta prioritaria en una sola oración.",
        openingAttack = "Tengo tres preguntas rápidas pero antes déjame contarte lo que me pasó en 2018 cuando dirigía otro departamento, porque resulta que allá teníamos cinco procesos distintos y además...",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Carlos toma la palabra y lleva dos minutos contando su experiencia personal sin formular ninguna pregunta. ¿Cuál es la respuesta AISO?",
                options = listOf(
                    "Cortarlo con brusquedad: 'Ya hablaste demasiado, siguiente turno'.",
                    "Intervenir cuando tome aire: 'Gracias por compartir ese contexto. Para que podamos responder con claridad y escuchar a más personas, ¿cuál sería tu pregunta principal en una frase?'",
                    "Mirar el reloj con gesto de impaciencia sin decir nada."
                ),
                correctAnswerIndex = 1
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Pedro el Susurrador",
        emoji = "🤫",
        badgeLabel = "Ruido Paralelo",
        name = "Pedro el Susurrador (Conversaciones paralelas o interrupciones virtuales)",
        description = "Conversa en voz baja con su fila distrayendo al entorno, o abre el micrófono repetidamente en una sesión virtual sin respetar acuerdos.",
        action = "En presencial: silencio estratégico (pausa breve) y desplazamiento sereno hacia su zona mientras sigues hablando sin exhibirlo. En virtual: recordar con cortesía el acuerdo de participación.",
        openingAttack = "(Murmura en voz alta con la persona de al lado mientras hablas: 'Esto que está explicando no tiene nada que ver con nuestra área, qué pérdida de tarde...')",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Mientras explicas el concepto central, dos personas conversan en voz baja distrayendo a su fila. ¿Qué es lo más recomendable?",
                options = listOf(
                    "Gritar desde el escenario para imponer silencio.",
                    "Hacer una pausa breve (silencio estratégico) o desplazarte con serenidad hacia ese sector mientras continúas explicando para recuperar la atención sin humillar a nadie.",
                    "Señalarlos con el dedo frente a toda la sala."
                ),
                correctAnswerIndex = 1
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Beto el Burlón",
        emoji = "🃏",
        badgeLabel = "Burlas y Rumores",
        name = "Beto el Burlón (Ridiculizar a otro o afirmar datos no verificados)",
        description = "Se burla de la pregunta de un compañero para intimidar al grupo, o presenta como hecho absoluto un rumor o cifra sin fuente comprobada.",
        action = "Ante una burla: poner un límite inmediato, firme y sereno para proteger la seguridad psicológica del grupo. Ante un dato no verificado: distinguir con cortesía entre evidencia con fuente y una suposición.",
        openingAttack = "¡Jaja! ¿De verdad alguien acaba de preguntar eso tan básico? Además, todo el mundo sabe por redes sociales que el 90% de estos proyectos fracasan al segundo mes.",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Un participante hace una pregunta básica y Beto se ríe diciendo que eso es obvio. ¿Qué debe hacer el orador AISO?",
                options = listOf(
                    "Dejar pasar la burla para evitar momentos incómodos.",
                    "Intervenir de inmediato con serenidad y firmeza: 'En este espacio todas las preguntas son valiosas y nos tratamos con respeto. Gracias por plantear la duda, vamos a responderla con claridad'.",
                    "Reírse también para caer bien."
                ),
                correctAnswerIndex = 1
            )
        )
    ),
    ToxicParticipant(
        archetypeTitle = "Elena la Escéptica",
        emoji = "⚖️",
        badgeLabel = "Discrepancia Firme",
        name = "Elena la Escéptica (Discrepancia firme y respetuosa)",
        description = "Expresa un desacuerdo sólido con argumentos y respeto (¡no es conducta tóxica, sino pensamiento crítico valioso!).",
        action = "Escuchar con genuina apertura, reconocer el punto válido que aporta y responder con datos verificables sin convertir el desacuerdo en disputa personal.",
        openingAttack = "Con mucho respeto hacia tu propuesta, nuestros datos del trimestre pasado muestran que ese modelo aumentó los tiempos de entrega un 15%. ¿Cómo evitaríamos ese cuello de botella?",
        scenarios = listOf(
            ToxicQuizQuestion(
                question = "Elena levanta la mano y presenta con respeto un argumento sólido que difiere de tu propuesta. ¿Cómo actúas?",
                options = listOf(
                    "La tratas como un participante hostil y cortas su intervención.",
                    "Escuchas su argumento completo, reconoces el punto válido que aporta y explicas con datos verificables tu postura sin convertir el desacuerdo en disputa personal.",
                    "Cedes por completo aunque tus datos digan lo contrario."
                ),
                correctAnswerIndex = 1
            )
        )
    )
)

private data class ToxicSparringEval(
    val emotionalThermostatScore: Int,
    val avrTechniqueScore: Int,
    val sereneAuthorityScore: Int,
    val mentorDiagnosis: String,
    val masterCapoteExample: String,
    val nextToxicFollowUp: String
)

private val AvrQuickPrompts = listOf(
    "1. Agradecer" to "Agradezco que plantees esa inquietud con franqueza, ",
    "2. Valorar" to "valoro mucho tu preocupación por el resultado práctico del equipo; ",
    "3. Redirigir" to "para aprovechar el tiempo de todos hoy, veamos el paso concreto que sí podemos ejecutar ahora: ",
    "Límite Sereno" to "En este espacio valoramos cada perspectiva siempre que mantengamos el respeto mutuo. Enfoquémonos en los hechos verificables: "
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToxicParticipantsScreen(
    onBack: () -> Unit,
    onOpenVideoArena: (() -> Unit)? = null
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sparring IA en Vivo, 1 = Manual & Casos Quiz
    var participantIndex by remember { mutableIntStateOf(0) }

    // Quiz State (Tab 1)
    var scenarioIndex by remember { mutableIntStateOf(-1) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var showFeedback by remember { mutableStateOf(false) }

    // Live AI Sparring State (Tab 0)
    val currentArchetype = toxicParticipantsList[participantIndex.coerceIn(0, toxicParticipantsList.lastIndex)]
    var currentAttackText by remember(participantIndex) { mutableStateOf(currentArchetype.openingAttack) }
    var userDefenseInput by remember { mutableStateOf("") }
    var baseDefenseBeforeMic by remember { mutableStateOf("") }
    var isEvaluatingSparring by remember { mutableStateOf(false) }
    var isGeneratingNewAttack by remember { mutableStateOf(false) }
    var sparringEval by remember(participantIndex) { mutableStateOf<ToxicSparringEval?>(null) }
    var ttsEnabled by remember { mutableStateOf(true) }

    // TTS Setup
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("es", "ES")
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    val speechController = rememberInAppSpeechController(
        language = "es-ES",
        continuous = true,
        onTranscriptChanged = { liveSpoken ->
            if (liveSpoken.isNotBlank()) {
                userDefenseInput = if (baseDefenseBeforeMic.isBlank()) liveSpoken else "$baseDefenseBeforeMic $liveSpoken"
            }
        }
    )

    // Gemini 3.8 Flash Model for Toxic Audience Sparring
    val sparringSchema = remember {
        Schema.obj(
            properties = mapOf(
                "emotionalThermostatScore" to Schema.integer(
                    description = "Puntaje de 0 a 100 del Termostato Emocional (serenidad, no caer en provocación ni agresividad)."
                ),
                "avrTechniqueScore" to Schema.integer(
                    description = "Puntaje de 0 a 100 en la aplicación del Capote Verbal A.V.R. (Agradecer, Valorar y Redirigir)."
                ),
                "sereneAuthorityScore" to Schema.integer(
                    description = "Puntaje de 0 a 100 en Autoridad Serena y liderazgo del escenario."
                ),
                "mentorDiagnosis" to Schema.string(
                    description = "Diagnóstico claro y directo del mentor AISO sobre cómo respondió el orador al participante tóxico."
                ),
                "masterCapoteExample" to Schema.string(
                    description = "La respuesta maestra exacta usando A.V.R. y el Escudo de la Serenidad que desarma por completo este ataque."
                ),
                "nextToxicFollowUp" to Schema.string(
                    description = "Nueva réplica o nuevo ataque en primera persona del mismo arquetipo tóxico para seguir entrenando."
                )
            )
        )
    }

    val sparringAiModel = remember {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sparringSchema
            }
        )
    }

    fun evaluateUserDefenseWithAi() {
        if (userDefenseInput.isBlank() || isEvaluatingSparring) return
        if (speechController.isListening) {
            speechController.stopAndFinish()
        }
        isEvaluatingSparring = true
        val defenseToEvaluate = userDefenseInput.trim()

        coroutineScope.launch {
            try {
                val prompt = """
                    Eres AISO IA, maestro en Tauromaquia Verbal y manejo de público difícil del libro "Los secretos del orador exitoso".
                    - Arquetipo difícil en escena: ${currentArchetype.archetypeTitle} (${currentArchetype.description})
                    - Estrategia recomendada por el libro: ${currentArchetype.action}
                    - Ataque lanzado por el participante: "$currentAttackText"
                    - Respuesta del orador: "$defenseToEvaluate"

                    Evalúa con realismo de 0 a 100:
                    1) emotionalThermostatScore (si el orador fue agresivo, sarcástico o inseguro, bájalo; si mantuvo calma y empatía firme, súbelo).
                    2) avrTechniqueScore (si aplicó Agradecer, Valorar y Redirigir o límite sereno).
                    3) sereneAuthorityScore (si mantuvo el control del grupo y redirigió al propósito).
                    4) En "mentorDiagnosis", explica qué hizo bien y qué debe ajustar.
                    5) En "masterCapoteExample", redacta la respuesta ideal de un Maestro Orador AISO para este ataque.
                    6) En "nextToxicFollowUp", genera un nuevo ataque realista de ${currentArchetype.archetypeTitle} por si el usuario quiere otra ronda.
                """.trimIndent()

                val response = withTimeout(35_000L) {
                    sparringAiModel.generateContent(prompt)
                }
                val rawJson = response.text ?: throw IllegalStateException("Empty sparring AI response")
                val json = JSONObject(rawJson)

                val eval = ToxicSparringEval(
                    emotionalThermostatScore = json.optInt("emotionalThermostatScore", 82).coerceIn(0, 100),
                    avrTechniqueScore = json.optInt("avrTechniqueScore", 78).coerceIn(0, 100),
                    sereneAuthorityScore = json.optInt("sereneAuthorityScore", 84).coerceIn(0, 100),
                    mentorDiagnosis = json.optString("mentorDiagnosis", "Buena respuesta inicial. Recuerda siempre agradecer el matiz antes de redirigir al objetivo común."),
                    masterCapoteExample = json.optString("masterCapoteExample", ""),
                    nextToxicFollowUp = json.optString("nextToxicFollowUp", currentArchetype.openingAttack)
                )
                sparringEval = eval
                if (ttsEnabled) {
                    tts?.speak(eval.mentorDiagnosis, TextToSpeech.QUEUE_FLUSH, null, "toxic_eval_tts")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val hasAvrKeywords = defenseToEvaluate.contains("gracias", true) ||
                    defenseToEvaluate.contains("agradezco", true) ||
                    defenseToEvaluate.contains("entiendo", true) ||
                    defenseToEvaluate.contains("valoro", true)
                val baseScore = if (hasAvrKeywords) 88 else 72
                sparringEval = ToxicSparringEval(
                    emotionalThermostatScore = baseScore,
                    avrTechniqueScore = if (hasAvrKeywords) 90 else 68,
                    sereneAuthorityScore = baseScore,
                    mentorDiagnosis = if (hasAvrKeywords) {
                        "¡Excelente aplicación del Capote Verbal! Validaste al interlocutor sin perder el timón de la sesión."
                    } else {
                        "Mantuviste la postura, pero recuerda iniciar con un puente A.V.R. (Agradecer y Valorar) antes de redirigir al tema central."
                    },
                    masterCapoteExample = "«Gracias por plantear ese punto; valoro tu interés en que esto funcione en la práctica. Para cuidar el tiempo de todos hoy, veamos el primer paso verificable y al cierre revisamos casos particulares.»",
                    nextToxicFollowUp = currentArchetype.openingAttack
                )
            } finally {
                isEvaluatingSparring = false
            }
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060B19), Color(0xFF140C1C), Color(0xFF060B19))
    )

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Público Tóxico & Tauromaquia IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            "Técnica del Capote A.V.R. y Escudo de Serenidad",
                            fontSize = 11.sp,
                            color = Color(0xFFF87171),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            tts?.stop()
                            onBack()
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (onOpenVideoArena != null) {
                        IconButton(
                            onClick = {
                                speechController.cancel()
                                tts?.stop()
                                onOpenVideoArena()
                            }
                        ) {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = "Simulador en Cámara",
                                tint = Color(0xFF38BDF8)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            ttsEnabled = !ttsEnabled
                            if (!ttsEnabled) tts?.stop()
                        }
                    ) {
                        Icon(
                            imageVector = if (ttsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voz",
                            tint = if (ttsEnabled) Color(0xFF10B981) else Color(0xFF94A3B8)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A1128)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(paddingValues)
        ) {
            // Top Mode Tabs: Sparring IA en Vivo vs. Manual y Casos Tácticos
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF0A1128),
                contentColor = Color(0xFFF87171)
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "🔥 Sparring IA en Vivo",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = if (selectedTab == 0) Color(0xFFF87171) else Color(0xFF94A3B8)
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            "🛡️ 7 Perfiles & Casos",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = if (selectedTab == 1) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                        )
                    }
                )
            }

            // Carousel Selector of the 7 Book Archetypes (shared across both tabs!)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(toxicParticipantsList) { index, item ->
                    val isSelected = participantIndex == index
                    Surface(
                        color = if (isSelected) Color(0xFF450A0A) else Color(0xFF0F172A),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) Color(0xFFF87171) else Color(0xFF1E293B)
                        ),
                        modifier = Modifier.clickable {
                            participantIndex = index
                            scenarioIndex = -1
                            selectedOption = null
                            showFeedback = false
                            userDefenseInput = ""
                            baseDefenseBeforeMic = ""
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(item.emoji, fontSize = 18.sp)
                            Column {
                                Text(
                                    text = item.archetypeTitle,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = item.badgeLabel,
                                    color = if (isSelected) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                // =============================================================
                // TAB 0: SPARRING IA EN VIVO (TAUROMAQUIA VERBAL)
                // =============================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Optional Banner to open Live Camera Arena
                    if (onOpenVideoArena != null) {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    speechController.cancel()
                                    tts?.stop()
                                    onOpenVideoArena()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            "¿Quieres practicar viéndote en Cámara en Vivo?",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            "Abre el Simulador de Audiencia Hostil con cámara y micrófono",
                                            color = Color(0xFF93C5FD),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                                Text(
                                    "Abrir →",
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // 1. Tarjeta del Ataque del Participante Tóxico
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A0F14)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF7F1D1D),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(currentArchetype.emoji, fontSize = 18.sp)
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = currentArchetype.archetypeTitle,
                                            color = Color(0xFFFCA5A5),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "Interrupción en vivo • ${currentArchetype.badgeLabel}",
                                            color = Color(0xFFF87171),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    // Speak attack out loud
                                    IconButton(
                                        onClick = {
                                            tts?.speak(
                                                currentAttackText,
                                                TextToSpeech.QUEUE_FLUSH,
                                                null,
                                                "toxic_attack_tts"
                                            )
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Escuchar ataque",
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    // Generate new AI attack for this profile
                                    IconButton(
                                        onClick = {
                                            val next = sparringEval?.nextToxicFollowUp
                                            if (!next.isNullOrBlank() && next != currentAttackText) {
                                                currentAttackText = next
                                                sparringEval = null
                                                userDefenseInput = ""
                                                if (ttsEnabled) {
                                                    tts?.speak(next, TextToSpeech.QUEUE_FLUSH, null, "toxic_next")
                                                }
                                            } else if (!isGeneratingNewAttack) {
                                                isGeneratingNewAttack = true
                                                coroutineScope.launch {
                                                    try {
                                                        val resp = withTimeout(25_000L) {
                                                            Firebase.ai.generativeModel("gemini-3.8-flash")
                                                                .generateContent(
                                                                    "Actúa como ${currentArchetype.archetypeTitle} (${currentArchetype.description}) del libro 'Los secretos del orador exitoso'. Lanza UNA interrupción u objeción breve, realista y desafiante en primera persona (máximo 25 palabras) contra un orador en plena conferencia. Sin comillas."
                                                                )
                                                        }
                                                        val generated = resp.text?.trim()?.removeSurrounding("\"")
                                                        if (!generated.isNullOrBlank()) {
                                                            currentAttackText = generated
                                                            sparringEval = null
                                                            userDefenseInput = ""
                                                            if (ttsEnabled) {
                                                                tts?.speak(generated, TextToSpeech.QUEUE_FLUSH, null, "toxic_gen")
                                                            }
                                                        }
                                                    } catch (_: Exception) {
                                                    } finally {
                                                        isGeneratingNewAttack = false
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        if (isGeneratingNewAttack) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = Color(0xFFFCA5A5),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = "Nueva objeción IA",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "«$currentAttackText»",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 20.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Capote Clue Strip
                            Surface(
                                color = Color(0xFF1A090D),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Fórmula AISO: ${currentArchetype.action}",
                                        color = Color(0xFFFDE68A),
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }

                    // 2. Tu Respuesta de Capote Verbal (A.V.R.) con Micrófono o Teclado
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "🛡️ Tu Capote Verbal A.V.R. (Agradecer • Valorar • Redirigir):",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            // Quick A.V.R. Building Blocks
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(AvrQuickPrompts) { _, (label, phrase) ->
                                    AssistChip(
                                        onClick = {
                                            userDefenseInput = if (userDefenseInput.isBlank()) phrase else "$userDefenseInput $phrase"
                                        },
                                        label = {
                                            Text(
                                                label,
                                                fontSize = 11.sp,
                                                color = Color(0xFFE2E8F0),
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = Color(0xFF1E293B)
                                        ),
                                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f))
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = userDefenseInput,
                                onValueChange = { userDefenseInput = it },
                                placeholder = {
                                    Text(
                                        "Habla con el micrófono o escribe cómo desarmarías a ${currentArchetype.archetypeTitle} con serenidad...",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.5.sp
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toxic_defense_input"),
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF38BDF8),
                                    unfocusedBorderColor = Color(0xFF334155),
                                    focusedContainerColor = Color(0xFF0A1128),
                                    unfocusedContainerColor = Color(0xFF0A1128)
                                )
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Voice Dictation Button
                                OutlinedButton(
                                    onClick = {
                                        if (speechController.isListening) {
                                            speechController.stopAndFinish()
                                        } else {
                                            tts?.stop()
                                            baseDefenseBeforeMic = userDefenseInput.trim()
                                            speechController.start(resetText = true)
                                        }
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (speechController.isListening) Color(0xFFEF4444) else Color(0xFF38BDF8)
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (speechController.isListening) Color(0xFF7F1D1D) else Color.Transparent,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (speechController.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                        contentDescription = "Responder por voz",
                                        tint = if (speechController.isListening) Color.White else Color(0xFF38BDF8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (speechController.isListening) "Detener Voz" else "Hablar",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
                                    )
                                }

                                // Evaluate with Gemini 3.8 Flash
                                Button(
                                    onClick = { evaluateUserDefenseWithAi() },
                                    enabled = !isEvaluatingSparring && userDefenseInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF10B981),
                                        contentColor = Color(0xFF042F2E)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("evaluate_toxic_defense_button")
                                ) {
                                    if (isEvaluatingSparring) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color(0xFF042F2E),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Evaluando Temple...", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                                    } else {
                                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Aplicar Capote IA", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Resultado de la Evaluación IA del Capote Verbal
                    AnimatedVisibility(visible = sparringEval != null) {
                        sparringEval?.let { eval ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.5.dp, Color(0xFF10B981).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "📊 Telemetría de Tauromaquia Verbal IA",
                                        color = Color(0xFF6EE7B7),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ScoreBadge(label = "Termostato", score = eval.emotionalThermostatScore)
                                        ScoreBadge(label = "Capote A.V.R.", score = eval.avrTechniqueScore)
                                        ScoreBadge(label = "Autoridad", score = eval.sereneAuthorityScore)
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = eval.mentorDiagnosis,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )

                                    if (eval.masterCapoteExample.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = Color(0xFF064E3B).copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, Color(0xFF10B981))
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFBBF24),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = "Respuesta Maestra AISO (Ejemplo de Capote Perfecto):",
                                                        color = Color(0xFFA7F3D0),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.5.sp
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = eval.masterCapoteExample,
                                                    color = Color.White,
                                                    fontSize = 12.5.sp,
                                                    fontStyle = FontStyle.Italic,
                                                    lineHeight = 17.sp
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedButton(
                                        onClick = {
                                            currentAttackText = eval.nextToxicFollowUp
                                            userDefenseInput = ""
                                            sparringEval = null
                                            if (ttsEnabled) {
                                                tts?.speak(
                                                    currentAttackText,
                                                    TextToSpeech.QUEUE_FLUSH,
                                                    null,
                                                    "toxic_followup"
                                                )
                                            }
                                        },
                                        border = BorderStroke(1.dp, Color(0xFFF87171)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Recibir Contraataque de ${currentArchetype.archetypeTitle}", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                }
            } else {
                // =============================================================
                // TAB 1: MANUAL TÁCTICO Y SIMULADOR DE CASOS (QUIZ 7 PERFILES)
                // =============================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (participantIndex < toxicParticipantsList.size) {
                        val participant = toxicParticipantsList[participantIndex]

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Arquetipo ${participantIndex + 1} de ${toxicParticipantsList.size}",
                                color = Color(0xFF38BDF8),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${participant.emoji} ${participant.badgeLabel}",
                                color = Color(0xFFFBBF24),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (participantIndex + 1).toFloat() / toxicParticipantsList.size },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFF38BDF8),
                            trackColor = Color(0xFF1E293B)
                        )

                        if (scenarioIndex == -1) {
                            Text(
                                text = "${participant.emoji} ${participant.name}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, Color(0xFF334155))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "🔍 Cómo identificarlo en el escenario:",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFF87171),
                                        fontSize = 13.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = participant.description,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Text(
                                        "🛡️ Qué hacer (Técnica AISO del Capote Verbal):",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF10B981),
                                        fontSize = 13.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = participant.action,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp
                                    )
                                }
                            }

                            Button(
                                onClick = { scenarioIndex = 0 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Practicar Escenarios de Decisión", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            val question = participant.scenarios[scenarioIndex]

                            Text(
                                text = "${participant.archetypeTitle} • Escenario ${scenarioIndex + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFBBF24)
                            )

                            Text(
                                text = question.question,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )

                            question.options.forEachIndexed { index, option ->
                                val isSelected = selectedOption == index
                                val isCorrect = index == question.correctAnswerIndex

                                val backgroundColor = when {
                                    !showFeedback && isSelected -> Color(0xFF1E3A8A)
                                    showFeedback && isCorrect -> Color(0xFF064E3B)
                                    showFeedback && isSelected && !isCorrect -> Color(0xFF7F1D1D)
                                    else -> Color(0xFF0F172A)
                                }

                                val borderColor = when {
                                    showFeedback && isCorrect -> Color(0xFF10B981)
                                    showFeedback && isSelected && !isCorrect -> Color(0xFFEF4444)
                                    isSelected -> Color(0xFF38BDF8)
                                    else -> Color(0xFF1E293B)
                                }

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .selectable(
                                            selected = isSelected,
                                            onClick = {
                                                if (!showFeedback) selectedOption = index
                                            }
                                        ),
                                    colors = CardDefaults.cardColors(containerColor = backgroundColor),
                                    border = BorderStroke(1.5.dp, borderColor),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = null,
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = Color.White,
                                                unselectedColor = Color(0xFF94A3B8)
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = option,
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.sp
                                        )
                                    }
                                }
                            }

                            if (showFeedback) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selectedOption == question.correctAnswerIndex) Color(0xFF064E3B) else Color(0xFF450A0A)
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = if (selectedOption == question.correctAnswerIndex) {
                                            "¡Correcto! Aplicaste el Escudo de la Serenidad y la técnica A.V.R. sin perder autoridad."
                                        } else {
                                            "Recuerda: el orador exitoso nunca engancha su ego ni humilla al asistente; valida con serenidad y redirige al propósito común."
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (!showFeedback) {
                                        showFeedback = true
                                    } else {
                                        showFeedback = false
                                        selectedOption = null
                                        if (scenarioIndex < participant.scenarios.size - 1) {
                                            scenarioIndex++
                                        } else {
                                            if (participantIndex < toxicParticipantsList.size - 1) {
                                                participantIndex++
                                                scenarioIndex = -1
                                            } else {
                                                participantIndex = 0
                                                scenarioIndex = -1
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                enabled = selectedOption != null,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                            ) {
                                Text(
                                    text = if (!showFeedback) "Comprobar Respuesta" else "Siguiente Caso →",
                                    color = Color(0xFF042F2E),
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
