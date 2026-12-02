package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch

data class OpeningClosingQuestion(
    val title: String,
    val example: String,
    val icon: ImageVector,
    val type: String, // "Inicio" o "Conclusión"
    val specificTechnique: String,
    val options: List<String>,
    val explanation: String
)

val openingClosingQuestions = listOf(
    OpeningClosingQuestion(
        title = "Impacto Cuantitativo",
        example = "¿Sabías que el 75% de los profesionales brillantes pierden ascensos por miedo a tomar el micrófono?",
        icon = Icons.Default.DataExploration,
        type = "Inicio",
        specificTechnique = "Dato Estadístico",
        options = listOf("Dato Estadístico", "Llamado a la Acción", "Resumen Tricolon", "Anécdota Personal"),
        explanation = "Un dato estadístico impactante rompe la inercia mental del público en los primeros 10 segundos."
    ),
    OpeningClosingQuestion(
        title = "Movilización Inmediata",
        example = "No esperen al próximo lunes. Hoy mismo, en su próxima reunión, pónganse de pie y compartan su idea.",
        icon = Icons.Default.Campaign,
        type = "Conclusión",
        specificTechnique = "Llamado a la Acción",
        options = listOf("Pregunta Retórica", "Llamado a la Acción", "Cita Célebre", "Objeto en Mano"),
        explanation = "El Llamado a la Acción cierra el discurso indicando un paso concreto e inmediato que la audiencia puede ejecutar."
    ),
    OpeningClosingQuestion(
        title = "Vulnerabilidad y Conexión",
        example = "Hace ocho años, mis manos temblaban tanto frente a 20 personas que se me cayó el micrófono al piso...",
        icon = Icons.Default.MenuBook,
        type = "Inicio",
        specificTechnique = "Anécdota Personal",
        options = listOf("Círculo Completo", "Anécdota Personal", "Resumen Tricolon", "Llamado a la Acción"),
        explanation = "Iniciar con una historia vivencial activa la empatía y la escucha emocional del auditorio."
    ),
    OpeningClosingQuestion(
        title = "Simetría Narrativa",
        example = "Y aquel joven al que se le cayó el micrófono hace ocho años hoy les dice: el miedo se vence hablando.",
        icon = Icons.Default.AllInclusive,
        type = "Conclusión",
        specificTechnique = "Círculo Completo",
        options = listOf("Anécdota Personal", "Dato Estadístico", "Círculo Completo", "Pregunta Retórica"),
        explanation = "El Círculo Completo retoma la historia del inicio al final para dar una sensación de perfección estructural."
    ),
    OpeningClosingQuestion(
        title = "Autoridad Inmortal",
        example = "Como escribió Maya Angelou: «La gente olvidará lo que dijiste, pero nunca cómo la hiciste sentir». Muchas gracias.",
        icon = Icons.Default.FormatQuote,
        type = "Conclusión",
        specificTechnique = "Cita Célebre",
        options = listOf("Llamado a la Acción", "Resumen Tricolon", "Dato Estadístico", "Cita Célebre"),
        explanation = "Cerrar con una frase célebre condensa la filosofía de tu mensaje en una sentencia memorable."
    ),
    OpeningClosingQuestion(
        title = "Activación Mental",
        example = "Imaginen por un instante: ¿Qué pasaría con sus ingresos si duplicaran su capacidad de persuadir?",
        icon = Icons.Default.PsychologyAlt,
        type = "Inicio",
        specificTechnique = "Pregunta Retórica",
        options = listOf("Resumen Tricolon", "Cita Célebre", "Pregunta Retórica", "Círculo Completo"),
        explanation = "La Interrogación Retórica e Imaginación de Escenarios obliga al cerebro del oyente a involucrarse."
    ),
    OpeningClosingQuestion(
        title = "Anclaje Visual",
        example = "Esta pequeña llave oxidada que sostengo en mi mano derecha abrió la primera oficina de nuestra empresa.",
        icon = Icons.Default.Key,
        type = "Inicio",
        specificTechnique = "Objeto en Mano",
        options = listOf("Objeto en Mano", "Llamado a la Acción", "Resumen Tricolon", "Cita Célebre"),
        explanation = "Mostrar un objeto físico al inicio concentra todas las miradas del público en un punto tangible."
    ),
    OpeningClosingQuestion(
        title = "Síntesis Rítmica",
        example = "Llévense hoy tres pilares: respiren con calma, miren con nobleza y hablen con verdad. ¡Hasta pronto!",
        icon = Icons.Default.Filter3,
        type = "Conclusión",
        specificTechnique = "Resumen Tricolon",
        options = listOf("Dato Estadístico", "Objeto en Mano", "Resumen Tricolon", "Anécdota Personal"),
        explanation = "El Resumen en 3 puntos (Tricolon) facilita que la audiencia recuerde la esencia del discurso al salir."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningClosingGameScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()
    var currentIndex by remember { mutableIntStateOf(0) }
    var customAiQuestion by remember { mutableStateOf<OpeningClosingQuestion?>(null) }
    var isGeneratingAi by remember { mutableStateOf(false) }

    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var currentPhase by remember { mutableIntStateOf(1) } // 1 = ¿Inicio o Conclusión?, 2 = ¿Qué Técnica?
    var selectedAnswer by remember { mutableStateOf<String?>(null) }
    var isAnswerCorrect by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }
    var isGameFinished by remember { mutableStateOf(false) }

    val currentQuestion = customAiQuestion ?: openingClosingQuestions.getOrNull(currentIndex)

    fun generateAiOpeningClosingCase() {
        if (isGeneratingAi) return
        isGeneratingAi = true
        scope.launch {
            try {
                val allSpecs = listOf(
                    "Inicio" to "Dato Estadístico",
                    "Inicio" to "Anécdota Personal",
                    "Inicio" to "Pregunta Retórica",
                    "Conclusión" to "Llamado a la Acción",
                    "Conclusión" to "Cita Célebre",
                    "Conclusión" to "Resumen Tricolon"
                )
                val chosen = allSpecs.random()
                val allTechNames = allSpecs.map { it.second }.distinct()
                val distractors = allTechNames.filter { it != chosen.second }.shuffled().take(3)
                val options = (distractors + chosen.second).shuffled()

                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Escribe un ejemplo realista y persuasivo de "${chosen.first}" de discurso utilizando la técnica "${chosen.second}" (máximo 24 palabras), y en una segunda línea explica por qué funciona según la regla 10-80-10.
                    Formato exacto:
                    EJEMPLO: <frase sin comillas>
                    EXPLICACION: <explicación breve>
                """.trimIndent()
                val resp = model.generateContent(prompt).text.orEmpty()
                val ex = resp.lines().firstOrNull { it.startsWith("EJEMPLO:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val exp = resp.lines().firstOrNull { it.startsWith("EXPLICACION:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                if (ex.isNotBlank()) {
                    customAiQuestion = OpeningClosingQuestion(
                        title = "✨ Caso Dinámico IA",
                        example = ex,
                        icon = Icons.Default.AutoAwesome,
                        type = chosen.first,
                        specificTechnique = chosen.second,
                        options = options,
                        explanation = exp.ifBlank { "Técnica ${chosen.second} aplicada con precisión según la Regla 10-80-10." }
                    )
                    currentPhase = 1
                    selectedAnswer = null
                    feedbackText = ""
                }
            } catch (_: Exception) {
                // fallback
            } finally {
                isGeneratingAi = false
            }
        }
    }

    fun advanceStep() {
        selectedAnswer = null
        feedbackText = ""
        if (currentPhase == 1) {
            currentPhase = 2
        } else {
            currentPhase = 1
            if (customAiQuestion != null) {
                customAiQuestion = null
                return
            }
            if (currentIndex < openingClosingQuestions.size - 1) {
                currentIndex++
            } else {
                isGameFinished = true
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Inicios y Cierres de Impacto",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Regla 10-80-10 • Paso $currentPhase de 2",
                            fontSize = 11.sp,
                            color = Color(0xFF0284C7)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás",
                            tint = Color(0xFF1E293B)
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { generateAiOpeningClosingCase() },
                        enabled = !isGeneratingAi
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Caso IA",
                            tint = Color(0xFF7C3AED),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isGeneratingAi) "IA..." else "+ Caso IA",
                            color = Color(0xFF7C3AED),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFEFF6FF)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFEFF6FF),
                            Color(0xFFDBEAFE),
                            Color(0xFFEEF2FF)
                        )
                    )
                )
        ) {
            if (!isGameFinished && currentQuestion != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // HUD Superior Luminoso
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(0xFFBFDBFE)),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🏆 Puntos: $score", fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E293B))
                                if (streak > 1) {
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            "🔥 Combo x$streak",
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFB45309),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (customAiQuestion != null) "✨ Caso IA" else "Caso ${currentIndex + 1} de ${openingClosingQuestions.size}",
                            color = Color(0xFF0369A1),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }

                    val progress = (currentIndex * 2 + currentPhase).toFloat() / (openingClosingQuestions.size * 2).toFloat()
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF0284C7),
                        trackColor = Color(0xFFBFDBFE)
                    )

                    // Tarjeta del Ejemplo de Discurso Blanca
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        border = BorderStroke(2.dp, Color(0xFF38BDF8))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(20.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .background(Color(0xFFE0F2FE), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = currentQuestion.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(38.dp),
                                    tint = Color(0xFF0284C7)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = currentQuestion.title,
                                color = Color(0xFF0284C7),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "«${currentQuestion.example}»",
                                color = Color(0xFF1E293B),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 24.sp
                            )
                        }
                    }

                    if (currentPhase == 1) {
                        Text(
                            text = "PASO 1: ¿En qué momento del discurso usarías esta frase?",
                            color = Color(0xFF1E293B),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            listOf("Inicio", "Conclusión").forEach { choice ->
                                val isAnswered = selectedAnswer != null
                                val isCorrectChoice = choice == currentQuestion.type
                                val isSelectedChoice = selectedAnswer == choice

                                Button(
                                    onClick = {
                                        if (!isAnswered) {
                                            selectedAnswer = choice
                                            if (isCorrectChoice) {
                                                isAnswerCorrect = true
                                                streak++
                                                if (streak > bestStreak) bestStreak = streak
                                                score += 10 + (streak * 2)
                                                feedbackText = "✅ ¡Correcto! Es un ${currentQuestion.type} de alto impacto. Ahora identifica cuál técnica exacta utiliza."
                                            } else {
                                                isAnswerCorrect = false
                                                streak = 0
                                                feedbackText = "❌ En realidad corresponde a: ${currentQuestion.type}. Pasemos a identificar la técnica."
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            !isAnswered -> Color(0xFF0284C7)
                                            isCorrectChoice -> Color(0xFF059669)
                                            isSelectedChoice -> Color(0xFFE11D48)
                                            else -> Color(0xFF94A3B8)
                                        }
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(60.dp)
                                ) {
                                    Text(
                                        text = if (choice == "Inicio") "🚀 Inicio" else "🏁 Conclusión",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "PASO 2: ¿Qué técnica específica del libro AISO está aplicando?",
                            color = Color(0xFF1E293B),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            currentQuestion.options.forEach { option ->
                                val isAnswered = selectedAnswer != null
                                val isCorrectOption = option == currentQuestion.specificTechnique
                                val isSelectedOption = selectedAnswer == option

                                Surface(
                                    onClick = {
                                        if (!isAnswered) {
                                            selectedAnswer = option
                                            if (isCorrectOption) {
                                                isAnswerCorrect = true
                                                streak++
                                                if (streak > bestStreak) bestStreak = streak
                                                score += 15 + (streak * 3)
                                                feedbackText = "✅ ¡Exacto! ${currentQuestion.explanation}"
                                            } else {
                                                isAnswerCorrect = false
                                                streak = 0
                                                feedbackText = "❌ Era «${currentQuestion.specificTechnique}». ${currentQuestion.explanation}"
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        !isAnswered -> Color.White
                                        isCorrectOption -> Color(0xFFD1FAE5)
                                        isSelectedOption -> Color(0xFFFFE4E6)
                                        else -> Color(0xFFF8FAFC)
                                    },
                                    border = BorderStroke(
                                        1.5.dp,
                                        when {
                                            !isAnswered -> Color(0xFF93C5FD)
                                            isCorrectOption -> Color(0xFF10B981)
                                            isSelectedOption -> Color(0xFFE11D48)
                                            else -> Color(0xFFE2E8F0)
                                        }
                                    ),
                                    shadowElevation = if (!isAnswered) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            option,
                                            color = when {
                                                !isAnswered -> Color(0xFF1E293B)
                                                isCorrectOption -> Color(0xFF065F46)
                                                isSelectedOption -> Color(0xFF9F1239)
                                                else -> Color(0xFF64748B)
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        if (isAnswered) {
                                            if (isCorrectOption) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669))
                                            } else if (isSelectedOption) {
                                                Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFE11D48))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tarjeta de Retroalimentación + Botón Inmediato
                    if (selectedAnswer != null) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAnswerCorrect) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
                            ),
                            border = BorderStroke(
                                1.5.dp,
                                if (isAnswerCorrect) Color(0xFF10B981) else Color(0xFFE11D48)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = feedbackText,
                                    color = if (isAnswerCorrect) Color(0xFF065F46) else Color(0xFF9F1239),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { advanceStep() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isAnswerCorrect) Color(0xFF059669) else Color(0xFF0284C7)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(
                                        if (currentPhase == 1) "Ir al Paso 2: Identificar Técnica" else "Siguiente Caso",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
                                }
                            }
                        }
                    }
                }
            } else {
                // Pantalla Final Luminosa
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(2.dp, Color(0xFF10B981)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🏁", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "¡Dominio de Aperturas y Cierres!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Puntuación Total: $score pts • Mejor Racha: 🔥 x$bestStreak",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0284C7),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    currentIndex = 0
                                    customAiQuestion = null
                                    score = 0
                                    streak = 0
                                    bestStreak = 0
                                    currentPhase = 1
                                    selectedAnswer = null
                                    isGameFinished = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Practicar de Nuevo", fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
