package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.OratoriaViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    viewModel: OratoriaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val currentLesson by viewModel.currentLesson.collectAsState()
    val currentQuestionIndex by viewModel.currentQuestionIndex.collectAsState()
    val selectedOptionIndex by viewModel.selectedOptionIndex.collectAsState()
    val isAnswerChecked by viewModel.isAnswerChecked.collectAsState()
    val isQuizFinished by viewModel.isQuizFinished.collectAsState()
    val score by viewModel.score.collectAsState()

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

    if (currentLesson == null) {
        onBack()
        return
    }

    val lesson = currentLesson!!
    val totalQuestions = lesson.questions.size.coerceAtLeast(1)

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060B19), Color(0xFF0D162C), Color(0xFF060B19))
    )

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lesson.title,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (isQuizFinished) "Completado" else "${currentQuestionIndex + 1}/$totalQuestions",
                                color = Color(0xFFFBBF24),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (isQuizFinished) 1f else (currentQuestionIndex + 1).toFloat() / totalQuestions.toFloat()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF10B981),
                            trackColor = Color(0xFF1E293B)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            tts?.stop()
                            onBack()
                        }
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Salir",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A1128)
                )
            )
        },
        bottomBar = {
            if (!isQuizFinished) {
                val question = lesson.questions[currentQuestionIndex]
                val isCorrect = selectedOptionIndex == question.correctAnswerIndex

                Surface(
                    color = if (isAnswerChecked) {
                        if (isCorrect) Color(0xFF064E3B) else Color(0xFF450A0A)
                    } else Color(0xFF0A1128),
                    border = BorderStroke(
                        1.dp,
                        if (isAnswerChecked) {
                            if (isCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                        } else Color(0xFF1E293B)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        if (isAnswerChecked) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.Lightbulb,
                                        contentDescription = null,
                                        tint = if (isCorrect) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
                                    )
                                    Text(
                                        text = if (isCorrect) "¡Respuesta Correcta!" else "Análisis del Mentor AISO",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        tts?.speak(
                                            question.explanation,
                                            TextToSpeech.QUEUE_FLUSH,
                                            null,
                                            "quiz_exp_tts"
                                        )
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar explicación",
                                        tint = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = question.explanation,
                                color = Color(0xFFE2E8F0),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(bottom = 14.dp)
                            )
                        }

                        Button(
                            onClick = {
                                tts?.stop()
                                if (isAnswerChecked) {
                                    viewModel.nextQuestion()
                                } else {
                                    viewModel.checkAnswer()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            enabled = selectedOptionIndex != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAnswerChecked) {
                                    if (isCorrect) Color(0xFF10B981) else Color(0xFFF59E0B)
                                } else Color(0xFF2563EB),
                                contentColor = if (isAnswerChecked && isCorrect) Color(0xFF042F2E) else Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (isAnswerChecked) "Continuar →" else "Comprobar Respuesta",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(paddingValues)
        ) {
            if (isQuizFinished) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E3A8A),
                        border = BorderStroke(2.dp, Color(0xFFFBBF24)),
                        modifier = Modifier.size(110.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(60.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "¡Lección Dominada!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = lesson.title,
                        color = Color(0xFFC084FC),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = Color(0xFF111C35),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF10B981))
                    ) {
                        Text(
                            text = "Puntuación Final: $score / $totalQuestions",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFF6EE7B7),
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(36.dp))
                    Button(
                        onClick = {
                            tts?.stop()
                            onBack()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color(0xFF042F2E)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Volver al Taller de Oratoria", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            } else {
                val question = lesson.questions[currentQuestionIndex]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF111C35)),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFFC084FC).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PREGUNTA ${currentQuestionIndex + 1} DE $totalQuestions",
                                    color = Color(0xFFC084FC),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                IconButton(
                                    onClick = {
                                        tts?.speak(question.text, TextToSpeech.QUEUE_FLUSH, null, "quiz_q_tts")
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar pregunta",
                                        tint = Color(0xFF38BDF8)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = question.text,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 23.sp
                            )
                        }
                    }

                    question.options.forEachIndexed { index, optionText ->
                        val isSelected = selectedOptionIndex == index
                        val isCorrectAnswer = index == question.correctAnswerIndex

                        val backgroundColor = when {
                            !isAnswerChecked && isSelected -> Color(0xFF1E3A8A)
                            isAnswerChecked && isCorrectAnswer -> Color(0xFF064E3B)
                            isAnswerChecked && isSelected && !isCorrectAnswer -> Color(0xFF7F1D1D)
                            else -> Color(0xFF111C35)
                        }

                        val borderColor = when {
                            !isAnswerChecked && isSelected -> Color(0xFF38BDF8)
                            isAnswerChecked && isCorrectAnswer -> Color(0xFF10B981)
                            isAnswerChecked && isSelected && !isCorrectAnswer -> Color(0xFFEF4444)
                            else -> Color(0xFF1E293B)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isAnswerChecked) {
                                    viewModel.selectOption(index)
                                },
                            colors = CardDefaults.cardColors(containerColor = backgroundColor),
                            border = BorderStroke(1.5.dp, borderColor),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = borderColor.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${'A' + index}",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Text(
                                    text = optionText,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
