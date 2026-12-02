package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Lesson
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale

private val LessonProfessionChips = listOf(
    "Ventas y Negocios" to "💼",
    "Derecho y Leyes" to "⚖️",
    "Medicina y Salud" to "🩺",
    "Liderazgo" to "👑",
    "Educación" to "🎓",
    "Emprendimiento" to "🚀"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonContentScreen(
    lesson: Lesson,
    onBack: () -> Unit,
    onStartQuiz: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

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

    fun speakText(text: String) {
        val clean = text.replace(Regex("[✨📘💡🎯]"), "").trim()
        if (clean.isNotBlank()) {
            isSpeaking = true
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "lesson_tts")
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        isSpeaking = false
    }

    // Split lesson content into flashcard segments + optional anecdote card
    val flashcards = remember(lesson.id) {
        val paragraphs = lesson.content
            .split("\n\n", "\n")
            .map { it.trim() }
            .filter { it.length > 20 }
            .ifEmpty { listOf(lesson.content) }

        val cards = mutableListOf<Pair<String, String>>()
        paragraphs.forEachIndexed { idx, para ->
            cards.add("Concepto Clave ${idx + 1} de ${paragraphs.size}" to para)
        }
        if (lesson.anecdote.isNotBlank()) {
            cards.add("Anécdota Histórica del Libro" to lesson.anecdote)
        }
        cards
    }

    val pagerState = rememberPagerState(pageCount = { flashcards.size })

    // AI Custom Profession Application generator
    var selectedProfession by remember { mutableStateOf("Ventas y Negocios") }
    var customProfessionInput by remember { mutableStateOf("") }
    var generatedApplication by remember(lesson.id) { mutableStateOf<String?>(null) }
    var isGeneratingAi by remember { mutableStateOf(false) }

    fun generateLessonApplicationForProfession(profOrTopic: String) {
        if (profOrTopic.isBlank() || isGeneratingAi) return
        isGeneratingAi = true
        coroutineScope.launch {
            try {
                val prompt = """
                    Eres AISO IA, mentor del libro "Los secretos del orador exitoso".
                    Explica en 4 líneas prácticas y con un ejemplo hablado entre comillas cómo aplicar la lección "${lesson.title}" (${lesson.content.take(350)}) específicamente en la profesión o contexto de: "$profOrTopic".
                """.trimIndent()
                val resp = withTimeout(30_000L) {
                    Firebase.ai.generativeModel("gemini-3.8-flash").generateContent(prompt)
                }
                generatedApplication = resp.text?.trim()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                generatedApplication =
                    "En $profOrTopic, aplica '${lesson.title}' abriendo tu próxima reunión con presencia serena, pausa estratégica de 2 segundos y un ejemplo humano que conecte con los intereses de tu audiencia."
            } finally {
                isGeneratingAi = false
            }
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060B19), Color(0xFF0D162C), Color(0xFF060B19))
    )

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = lesson.title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            text = "${lesson.areaName} • Lección Interactiva",
                            fontSize = 11.sp,
                            color = Color(0xFFC084FC),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            stopSpeaking()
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
                    IconButton(
                        onClick = {
                            if (isSpeaking) {
                                stopSpeaking()
                            } else {
                                val full = "${lesson.title}. ${lesson.content}. ${lesson.anecdote}"
                                speakText(full)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Narrar Lección con Voz IA",
                            tint = if (isSpeaking) Color(0xFFFBBF24) else Color(0xFF10B981)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A1128)
                )
            )
        },
        bottomBar = {
            Surface(
                color = Color(0xFF0A1128),
                tonalElevation = 10.dp,
                border = BorderStroke(1.dp, Color(0xFF1E293B))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            stopSpeaking()
                            onStartQuiz()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color(0xFF042F2E)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Iniciar Reto Quiz (${lesson.questions.size} Preguntas) →",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Carrusel de Tarjetas Deslizables de la Lección
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🃏 Tarjetas Interactivas de la Lección",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "${pagerState.currentPage + 1} / ${flashcards.size}",
                    color = Color(0xFFC084FC),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                pageSpacing = 12.dp
            ) { page ->
                val (cardLabel, cardBody) = flashcards[page]
                val isAnecdote = cardLabel.contains("Anécdota", ignoreCase = true)
                val cardAccent = if (isAnecdote) Color(0xFFFBBF24) else Color(0xFFC084FC)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF111C35)),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, cardAccent.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = cardAccent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAnecdote) Icons.Default.HistoryEdu else Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = cardAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = cardLabel.uppercase(),
                                        color = cardAccent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = { speakText(cardBody) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFF064E3B),
                                    contentColor = Color(0xFFA7F3D0)
                                ),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar tarjeta",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Voz IA", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = cardBody,
                            color = Color.White,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (page < flashcards.lastIndex) {
                                "👉 Desliza para ver la siguiente tarjeta (${page + 2}/${flashcards.size})"
                            } else {
                                "✨ Has recorrido todas las tarjetas de esta lección."
                            },
                            color = Color(0xFF94A3B8),
                            fontSize = 11.5.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
            }

            // Pager Indicator Dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(flashcards.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) Color(0xFFC084FC) else Color(0xFF334155))
                    )
                }
            }

            // 2. Generador de Aplicación Práctica para tu Profesión con Gemini 3.8 Flash
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Work,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = "✨ Aplicar esta Lección a tu Profesión con IA",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Descubre cómo usar «${lesson.title}» en tu trabajo diario",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LessonProfessionChips) { (profName, emoji) ->
                            val isSelected = selectedProfession == profName && customProfessionInput.isBlank()
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedProfession = profName
                                    customProfessionInput = ""
                                    generateLessonApplicationForProfession(profName)
                                },
                                label = {
                                    Text(
                                        "$emoji $profName",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF1E293B),
                                    labelColor = Color(0xFFE2E8F0),
                                    selectedContainerColor = Color(0xFF1E3A8A),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customProfessionInput,
                            onValueChange = { customProfessionInput = it },
                            placeholder = {
                                Text(
                                    "O escribe tu profesión o situación...",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF38BDF8),
                                unfocusedBorderColor = Color(0xFF334155),
                                focusedContainerColor = Color(0xFF0A1128),
                                unfocusedContainerColor = Color(0xFF0A1128)
                            )
                        )

                        Button(
                            onClick = {
                                val target = customProfessionInput.ifBlank { selectedProfession }
                                generateLessonApplicationForProfession(target)
                            },
                            enabled = !isGeneratingAi,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            if (isGeneratingAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Generar", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    AnimatedVisibility(visible = !generatedApplication.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF111C35))
                                .border(1.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "🎯 Ejemplo Aplicado a ${customProfessionInput.ifBlank { selectedProfession }}:",
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                                IconButton(
                                    onClick = { speakText(generatedApplication ?: "") },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = generatedApplication ?: "",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
