package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.CSQuizQuestion
import com.example.viewmodel.CustomerServiceQuizViewModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerServiceQuizScreen(
    onBack: () -> Unit,
    viewModel: CustomerServiceQuizViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    BackHandler { onBack() }
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var customAiQuestion by remember { mutableStateOf<CSQuizQuestion?>(null) }
    var customAiSelectedIdx by remember { mutableStateOf<Int?>(null) }
    var customAiShowExp by remember { mutableStateOf(false) }
    var isGeneratingAi by remember { mutableStateOf(false) }

    fun generateAiEmpathyCase() {
        if (isGeneratingAi) return
        isGeneratingAi = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Crea un caso práctico de empatía, manejo de objeciones o atención a un oyente difícil en una conferencia o reunión ejecutiva.
                    Responde en 6 líneas exactas:
                    SITUACION: <descripción breve del cliente u oyente difícil>
                    CORRECTA: <respuesta empática y asertiva aplicando el método E.R.R.G.>
                    INCORRECTA1: <respuesta reactiva o defensiva>
                    INCORRECTA2: <respuesta evasiva o fría>
                    EXPLICACION: <por qué la respuesta correcta desarma la tensión>
                """.trimIndent()
                val resp = model.generateContent(prompt).text.orEmpty()
                val sit = resp.lines().firstOrNull { it.startsWith("SITUACION:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val cor = resp.lines().firstOrNull { it.startsWith("CORRECTA:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val inc1 = resp.lines().firstOrNull { it.startsWith("INCORRECTA1:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val inc2 = resp.lines().firstOrNull { it.startsWith("INCORRECTA2:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val exp = resp.lines().firstOrNull { it.startsWith("EXPLICACION:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                if (sit.isNotBlank() && cor.isNotBlank() && inc1.isNotBlank()) {
                    val opts = listOf(cor, inc1, inc2.ifBlank { "Ignorar el comentario y pasar de diapositiva." }).shuffled()
                    val corIdx = opts.indexOf(cor).coerceAtLeast(0)
                    customAiQuestion = CSQuizQuestion(
                        situation = "✨ Caso IA: $sit",
                        options = opts,
                        correctOptionIndex = corIdx,
                        explanation = exp.ifBlank { "Aplicar escucha activa y validación empática transforma la tensión en acuerdo." }
                    )
                    customAiSelectedIdx = null
                    customAiShowExp = false
                }
            } catch (_: Exception) {
                // fallback
            } finally {
                isGeneratingAi = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Quiz Atención y Empatía",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Comunicación Asertiva • Rachas y Casos IA",
                            fontSize = 11.sp,
                            color = Color(0xFF15803D)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color(0xFF1E293B)
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { generateAiEmpathyCase() },
                        enabled = !isGeneratingAi
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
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
                    containerColor = Color(0xFFF0FDF4)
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
                            Color(0xFFF0FDF4),
                            Color(0xFFDCFCE7),
                            Color(0xFFECFDF5)
                        )
                    )
                )
        ) {
            if (state.isFinished && customAiQuestion == null) {
                CSQuizResultView(
                    score = state.score,
                    total = state.questions.size,
                    bestStreak = bestStreak,
                    onRestart = {
                        streak = 0
                        bestStreak = 0
                        viewModel.restartQuiz()
                    }
                )
            } else if (customAiQuestion != null || state.questions.isNotEmpty()) {
                val activeQuestion = customAiQuestion ?: state.questions[state.currentQuestionIndex]
                val selectedIdx = if (customAiQuestion != null) customAiSelectedIdx else state.selectedOptionIndex
                val showExplanation = if (customAiQuestion != null) customAiShowExp else state.showExplanation

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // HUD Superior
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF86EFAC)),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "🏆 Aciertos: ${state.score}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1E293B)
                                )
                                if (streak > 1) {
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            "🔥 Racha x$streak",
                                            color = Color(0xFFB45309),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (customAiQuestion != null) "✨ Caso IA" else "Caso ${state.currentQuestionIndex + 1} / ${state.questions.size}",
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }

                    LinearProgressIndicator(
                        progress = { ((state.currentQuestionIndex + 1).toFloat() / state.questions.size.coerceAtLeast(1).toFloat()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF16A34A),
                        trackColor = Color(0xFFBBF7D0)
                    )

                    // Tarjeta de la Situación
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(2.dp, Color(0xFF22C55E)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "SITUACIÓN EN ESCENA:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF15803D)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = activeQuestion.situation,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                lineHeight = 24.sp
                            )
                        }
                    }

                    Text(
                        text = "¿Cuál es la respuesta más persuasiva y empática?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF334155)
                    )

                    activeQuestion.options.forEachIndexed { index, option ->
                        val isSelected = selectedIdx == index
                        val isCorrect = index == activeQuestion.correctOptionIndex

                        val backgroundColor = when {
                            !showExplanation -> if (isSelected) Color(0xFFDCFCE7) else Color.White
                            showExplanation && isCorrect -> Color(0xFFD1FAE5)
                            showExplanation && isSelected && !isCorrect -> Color(0xFFFFE4E6)
                            else -> Color(0xFFF8FAFC)
                        }

                        val borderColor = when {
                            !showExplanation -> if (isSelected) Color(0xFF16A34A) else Color(0xFFCBD5E1)
                            showExplanation && isCorrect -> Color(0xFF10B981)
                            showExplanation && isSelected && !isCorrect -> Color(0xFFE11D48)
                            else -> Color(0xFFE2E8F0)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !showExplanation) {
                                    if (customAiQuestion != null) {
                                        customAiSelectedIdx = index
                                    } else {
                                        viewModel.selectOption(index)
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = backgroundColor),
                            border = BorderStroke(1.5.dp, borderColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (!showExplanation) 2.dp else 0.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = option,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = Color(0xFF1E293B)
                                )

                                if (showExplanation) {
                                    if (isCorrect) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Correcto", tint = Color(0xFF059669))
                                    } else if (isSelected) {
                                        Icon(Icons.Default.Cancel, contentDescription = "Incorrecto", tint = Color(0xFFE11D48))
                                    }
                                }
                            }
                        }
                    }

                    if (showExplanation) {
                        val isCorrect = selectedIdx == activeQuestion.correctOptionIndex
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCorrect) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
                            ),
                            border = BorderStroke(
                                1.5.dp,
                                if (isCorrect) Color(0xFF10B981) else Color(0xFFE11D48)
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (isCorrect) "✅ ¡Respuesta Empática y Persuasiva!" else "❌ Oportunidad de Mejora",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCorrect) Color(0xFF065F46) else Color(0xFF9F1239),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeQuestion.explanation,
                                    color = Color(0xFF334155),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (customAiQuestion != null) {
                                if (customAiShowExp) {
                                    customAiQuestion = null
                                    customAiSelectedIdx = null
                                    customAiShowExp = false
                                } else {
                                    customAiShowExp = true
                                    if (customAiSelectedIdx == activeQuestion.correctOptionIndex) {
                                        streak++
                                        if (streak > bestStreak) bestStreak = streak
                                    } else {
                                        streak = 0
                                    }
                                }
                            } else {
                                if (state.showExplanation) {
                                    viewModel.nextQuestion()
                                } else {
                                    val isRight = state.selectedOptionIndex == activeQuestion.correctOptionIndex
                                    if (isRight) {
                                        streak++
                                        if (streak > bestStreak) bestStreak = streak
                                    } else {
                                        streak = 0
                                    }
                                    viewModel.checkAnswer()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        enabled = selectedIdx != null || showExplanation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (showExplanation) {
                                if (selectedIdx == activeQuestion.correctOptionIndex) Color(0xFF059669) else Color(0xFFE11D48)
                            } else Color(0xFF16A34A)
                        )
                    ) {
                        Text(
                            text = if (showExplanation) "Continuar" else "Comprobar Respuesta",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CSQuizResultView(
    score: Int,
    total: Int,
    bestStreak: Int,
    onRestart: () -> Unit
) {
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
            border = BorderStroke(2.dp, Color(0xFF16A34A)),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🏆", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "¡Reto de Empatía Completado!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "$score / $total aciertos",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF16A34A)
                )
                Text(
                    text = "Mejor Racha de Combo: 🔥 x$bestStreak",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD97706)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Jugar de nuevo", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        }
    }
}
