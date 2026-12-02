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

data class RhetoricalQuestion(
    val sentence: String,
    val icon: ImageVector? = null,
    val correctFigure: String,
    val options: List<String>,
    val explanation: String
)

val rhetoricalQuestionsLevel1 = listOf(
    RhetoricalQuestion(
        sentence = "Tus ojos son dos faros que guían a este equipo en la tormenta.",
        correctFigure = "Metáfora",
        options = listOf("Metáfora", "Símil", "Hipérbole", "Anáfora"),
        explanation = "Metáfora: Identifica un término real (ojos) con uno imaginario (faros) sin usar la palabra «como»."
    ),
    RhetoricalQuestion(
        sentence = "Lloré un océano entero antes de aprender a hablar sin miedo.",
        correctFigure = "Hipérbole",
        options = listOf("Metáfora", "Anáfora", "Hipérbole", "Símil"),
        explanation = "Hipérbole: Exageración intencionada («un océano entero») para multiplicar la fuerza dramática."
    ),
    RhetoricalQuestion(
        sentence = "Un orador preparado es firme como un roble ante las críticas.",
        correctFigure = "Símil",
        options = listOf("Símil", "Metáfora", "Pregunta Retórica", "Hipérbole"),
        explanation = "Símil: Compara dos elementos explícitamente utilizando el nexo comparativo «como»."
    ),
    RhetoricalQuestion(
        sentence = "Hoy luchamos por nuestra voz, hoy luchamos por nuestra gente, hoy luchamos por el futuro.",
        correctFigure = "Anáfora",
        options = listOf("Símil", "Anáfora", "Metáfora", "Hipérbole"),
        explanation = "Anáfora: Repetición rítmica de las mismas palabras al inicio de frases sucesivas («Hoy luchamos...»)."
    ),
    RhetoricalQuestion(
        sentence = "¿Acaso vamos a permitir que el miedo decida nuestro destino?",
        correctFigure = "Pregunta Retórica",
        options = listOf("Anáfora", "Hipérbole", "Metáfora", "Pregunta Retórica"),
        explanation = "Pregunta Retórica: No espera respuesta verbal, sino despertar la conciencia del público."
    ),
    RhetoricalQuestion(
        sentence = "No preguntes qué puede hacer tu país por ti, pregunta qué puedes hacer tú por tu país.",
        correctFigure = "Antítesis / Quiasmo",
        options = listOf("Antítesis / Quiasmo", "Hipérbole", "Símil", "Metáfora"),
        explanation = "Contrapone dos ideas invirtiendo el orden de las palabras para crear una frase inmortal (J.F. Kennedy)."
    ),
    RhetoricalQuestion(
        sentence = "Llegué, vi y vencí: preparación, coraje y acción.",
        correctFigure = "Tricolon",
        options = listOf("Tricolon", "Hipérbole", "Símil", "Pregunta Retórica"),
        explanation = "Tricolon: Serie de tres elementos o cláusulas paralelas que dan ritmo y contundencia."
    )
)

val rhetoricalQuestionsLevel2 = listOf(
    RhetoricalQuestion(
        sentence = "«El tiempo es oro en cada presentación ejecutiva»",
        icon = Icons.Default.AttachMoney,
        correctFigure = "Metáfora",
        options = listOf("Hipérbole", "Símil", "Metáfora", "Anáfora"),
        explanation = "Metáfora visual y verbal: equipara directamente el tiempo con el oro para resaltar su valor."
    ),
    RhetoricalQuestion(
        sentence = "«Lo he repetido un millón de veces en la junta»",
        icon = Icons.Default.Bolt,
        correctFigure = "Hipérbole",
        options = listOf("Símil", "Hipérbole", "Pregunta Retórica", "Metáfora"),
        explanation = "Hipérbole: Exageración numérica evidente para enfatizar la insistencia del mensaje."
    ),
    RhetoricalQuestion(
        sentence = "«Su voz resonó fuerte como un trueno en el auditorio»",
        icon = Icons.Default.Cloud,
        correctFigure = "Símil",
        options = listOf("Metáfora", "Anáfora", "Símil", "Hipérbole"),
        explanation = "Símil: Comparación directa mediante el conector «como»."
    ),
    RhetoricalQuestion(
        sentence = "«¿Quién no desea ser escuchado con respeto cuando toma la palabra?»",
        icon = Icons.Default.Psychology,
        correctFigure = "Pregunta Retórica",
        options = listOf("Pregunta Retórica", "Metáfora", "Símil", "Hipérbole"),
        explanation = "Pregunta Retórica: Conecta con un deseo universal del auditorio sin requerir respuesta en voz alta."
    ),
    RhetoricalQuestion(
        sentence = "«Cree en tu historia, cree en tu preparación, cree en tu impacto»",
        icon = Icons.Default.FormatQuote,
        correctFigure = "Anáfora",
        options = listOf("Hipérbole", "Símil", "Anáfora", "Metáfora"),
        explanation = "Anáfora combinada con ritmo ternario: repite «Cree en tu...» para grabar la idea en la memoria."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RhetoricalFiguresGameScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()
    val gameLevels = listOf(rhetoricalQuestionsLevel1, rhetoricalQuestionsLevel2)

    var currentLevelIndex by remember { mutableIntStateOf(0) }
    var currentQuestionIndex by remember { mutableIntStateOf(0) }
    var customAiQuestion by remember { mutableStateOf<RhetoricalQuestion?>(null) }
    var isGeneratingAi by remember { mutableStateOf(false) }

    var lives by remember { mutableIntStateOf(3) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<String?>(null) }
    var gameState by remember { mutableStateOf("playing") }

    val currentLevelQuestions = gameLevels.getOrNull(currentLevelIndex) ?: emptyList()
    val currentQuestion = customAiQuestion ?: currentLevelQuestions.getOrNull(currentQuestionIndex)

    fun generateAiRhetoricalChallenge() {
        if (isGeneratingAi) return
        isGeneratingAi = true
        scope.launch {
            try {
                val figures = listOf("Metáfora", "Símil", "Hipérbole", "Anáfora", "Pregunta Retórica", "Tricolon")
                val targetFigure = figures.random()
                val distractors = figures.filter { it != targetFigure }.shuffled().take(3)
                val allOptions = (distractors + targetFigure).shuffled()

                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Crea un ejemplo inspirador de oratoria (1 oración) que utilice la figura retórica "$targetFigure", y en la segunda línea explica brevemente por qué es "$targetFigure".
                    Formato exacto de 2 líneas:
                    FRASE: <oración sin comillas>
                    EXPLICACION: <explicación breve de 1 línea>
                """.trimIndent()
                val resp = model.generateContent(prompt).text.orEmpty()
                val fLine = resp.lines().firstOrNull { it.startsWith("FRASE:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val eLine = resp.lines().firstOrNull { it.startsWith("EXPLICACION:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                if (fLine.isNotBlank()) {
                    customAiQuestion = RhetoricalQuestion(
                        sentence = fLine,
                        icon = Icons.Default.AutoAwesome,
                        correctFigure = targetFigure,
                        options = allOptions,
                        explanation = eLine.ifBlank { "$targetFigure: Aplicada magistralmente para elevar el impacto persuasivo." }
                    )
                    selectedOption = null
                }
            } catch (_: Exception) {
                // ignore
            } finally {
                isGeneratingAi = false
            }
        }
    }

    fun nextQuestion() {
        selectedOption = null
        if (customAiQuestion != null) {
            customAiQuestion = null
            return
        }
        if (currentQuestionIndex < currentLevelQuestions.size - 1) {
            currentQuestionIndex++
        } else if (currentLevelIndex < gameLevels.size - 1) {
            currentLevelIndex++
            currentQuestionIndex = 0
            if (lives < 3) lives++
        } else {
            gameState = "won"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Figuras Retóricas",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            if (customAiQuestion != null) "✨ Reto Generado por IA"
                            else if (currentLevelIndex == 0) "Nivel 1: Maestría Verbal"
                            else "Nivel 2: Simbología y Ritmo",
                            fontSize = 11.sp,
                            color = Color(0xFF6D28D9)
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
                        onClick = { generateAiRhetoricalChallenge() },
                        enabled = !isGeneratingAi
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Reto IA",
                            tint = Color(0xFF7C3AED),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isGeneratingAi) "IA..." else "+ Reto IA",
                            color = Color(0xFF7C3AED),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFF5F3FF)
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
                            Color(0xFFF5F3FF),
                            Color(0xFFEDE9FE),
                            Color(0xFFFDF4FF)
                        )
                    )
                )
        ) {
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
                        border = BorderStroke(1.5.dp, Color(0xFFDDD6FE)),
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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (i in 1..3) {
                            Icon(
                                imageVector = if (i <= lives) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Vida",
                                tint = if (i <= lives) Color(0xFFE11D48) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(26.dp).padding(horizontal = 2.dp)
                            )
                        }
                    }
                }

                // Barra de Progreso
                val progress = if (currentLevelQuestions.isNotEmpty()) {
                    (currentQuestionIndex + 1).toFloat() / currentLevelQuestions.size.toFloat()
                } else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color(0xFF7C3AED),
                    trackColor = Color(0xFFDDD6FE)
                )

                if (currentQuestion != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        border = BorderStroke(2.dp, Color(0xFF8B5CF6))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(22.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (customAiQuestion != null) "✨ RETO DINÁMICO IA" else "PREGUNTA ${currentQuestionIndex + 1} DE ${currentLevelQuestions.size}",
                                color = Color(0xFF7C3AED),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (currentQuestion.icon != null) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(Color(0xFFEDE9FE), RoundedCornerShape(18.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = currentQuestion.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(40.dp),
                                        tint = Color(0xFF7C3AED)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }

                            Text(
                                text = "«${currentQuestion.sentence}»",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                textAlign = TextAlign.Center,
                                lineHeight = 28.sp
                            )
                        }
                    }

                    // Opciones Luminosas con coloración inmediata
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        currentQuestion.options.forEach { option ->
                            val isAnswered = selectedOption != null
                            val isThisSelected = selectedOption == option
                            val isCorrectOption = option == currentQuestion.correctFigure

                            val bgColor = when {
                                !isAnswered -> Color.White
                                isCorrectOption -> Color(0xFFD1FAE5)
                                isThisSelected -> Color(0xFFFFE4E6)
                                else -> Color(0xFFF8FAFC)
                            }
                            val borderColor = when {
                                !isAnswered -> Color(0xFFC4B5FD)
                                isCorrectOption -> Color(0xFF10B981)
                                isThisSelected -> Color(0xFFE11D48)
                                else -> Color(0xFFE2E8F0)
                            }
                            val textColor = when {
                                !isAnswered -> Color(0xFF1E293B)
                                isCorrectOption -> Color(0xFF065F46)
                                isThisSelected -> Color(0xFF9F1239)
                                else -> Color(0xFF64748B)
                            }

                            Surface(
                                onClick = {
                                    if (selectedOption == null && gameState == "playing") {
                                        selectedOption = option
                                        if (isCorrectOption) {
                                            streak++
                                            if (streak > bestStreak) bestStreak = streak
                                            score += 20 + (streak * 5)
                                        } else {
                                            streak = 0
                                            lives--
                                            if (lives <= 0) {
                                                gameState = "lost"
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = bgColor,
                                border = BorderStroke(1.5.dp, borderColor),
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
                                        text = option,
                                        color = textColor,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isAnswered) {
                                        if (isCorrectOption) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669))
                                        } else if (isThisSelected) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFE11D48))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Explicación Inline + Botón Continuar Inmediato
                    if (selectedOption != null && gameState == "playing") {
                        val isCorrect = selectedOption == currentQuestion.correctFigure
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCorrect) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
                            ),
                            border = BorderStroke(
                                1.5.dp,
                                if (isCorrect) Color(0xFF10B981) else Color(0xFFE11D48)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (isCorrect) "✅ ¡Exacto! ${currentQuestion.correctFigure}" else "❌ Era: ${currentQuestion.correctFigure}",
                                    color = if (isCorrect) Color(0xFF065F46) else Color(0xFF9F1239),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentQuestion.explanation,
                                    color = Color(0xFF334155),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { nextQuestion() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isCorrect) Color(0xFF059669) else Color(0xFF7C3AED)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Siguiente Pregunta", fontWeight = FontWeight.ExtraBold, color = Color.White)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            if (gameState == "won" || gameState == "lost") {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A).copy(alpha = 0.45f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(
                            2.dp,
                            if (gameState == "won") Color(0xFF10B981) else Color(0xFF7C3AED)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(if (gameState == "won") "🏆" else "📚", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (gameState == "won") "¡Maestro de la Retórica!" else "¡Fin de la Partida!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Puntuación Final: $score pts • Mejor Racha: 🔥 x$bestStreak",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7C3AED),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    currentLevelIndex = 0
                                    currentQuestionIndex = 0
                                    customAiQuestion = null
                                    lives = 3
                                    score = 0
                                    streak = 0
                                    bestStreak = 0
                                    selectedOption = null
                                    gameState = "playing"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Jugar de Nuevo", fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
