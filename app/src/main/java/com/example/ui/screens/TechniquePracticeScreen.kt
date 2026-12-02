package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Technique
import com.example.util.rememberInAppSpeechController
import java.util.Locale

enum class PracticeStep(val title: String) {
    LESSON("1. Tarjetas"),
    EXAMPLE("2. Ejemplos IA"),
    CHALLENGE("3. Constructor"),
    FEEDBACK("4. Evaluación"),
    DASHBOARD("5. Maestría")
}

private val ProfessionPresets = listOf(
    "Ventas y Negocios" to "💼",
    "Derecho y Leyes" to "⚖️",
    "Medicina y Salud" to "🩺",
    "Liderazgo de Equipos" to "👑",
    "Educación y Docencia" to "🎓",
    "Tecnología y Startups" to "🚀"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechniquePracticeScreen(
    technique: Technique,
    isEvaluating: Boolean,
    aiFeedback: String?,
    voiceMetrics: com.example.viewmodel.VoiceMetrics?,
    onEvaluate: (String) -> Unit,
    onEvaluateWithAudio: (ByteArray) -> Unit,
    onComplete: () -> Unit,
    onBack: () -> Unit,
    customProfessionExample: String? = null,
    customProfessionBreakdown: String? = null,
    isGeneratingCustomExample: Boolean = false,
    onGenerateCustomExample: ((String) -> Unit)? = null
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var currentStep by remember { mutableStateOf(PracticeStep.LESSON) }
    var userInput by remember { mutableStateOf("") }
    var baseTextBeforeMic by remember { mutableStateOf("") }

    var useGuidedBuilder by remember { mutableStateOf(true) }
    val stepInputs = remember(technique.id) {
        mutableStateListOf(*Array(technique.formula.size) { "" })
    }
    var activeMicStepIndex by remember { mutableIntStateOf(-1) }

    var selectedQuizOption by remember(technique.id) { mutableStateOf<Int?>(null) }
    var microQuizAnswered by remember(technique.id) { mutableStateOf(false) }

    var selectedProfession by remember { mutableStateOf("Ventas y Negocios") }
    var customProfessionInput by remember { mutableStateOf("") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeakingTts by remember { mutableStateOf(false) }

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
        val clean = text.replace(Regex("[✨🏆💡🎙️📖⚡]"), "").trim()
        if (clean.isNotBlank()) {
            isSpeakingTts = true
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "technique_tts")
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        isSpeakingTts = false
    }

    val speechController = rememberInAppSpeechController(
        language = "es-ES",
        continuous = true,
        onTranscriptChanged = { liveSpoken ->
            if (liveSpoken.isNotBlank()) {
                if (useGuidedBuilder && activeMicStepIndex in stepInputs.indices) {
                    stepInputs[activeMicStepIndex] = if (baseTextBeforeMic.isBlank()) {
                        liveSpoken
                    } else {
                        "$baseTextBeforeMic $liveSpoken"
                    }
                    userInput = stepInputs.filter { it.isNotBlank() }.joinToString(" ")
                } else {
                    userInput = if (baseTextBeforeMic.isBlank()) {
                        liveSpoken
                    } else {
                        "$baseTextBeforeMic $liveSpoken"
                    }
                }
            }
        }
    )

    LaunchedEffect(useGuidedBuilder, stepInputs.toList()) {
        if (useGuidedBuilder) {
            val combined = stepInputs.map { it.trim() }.filter { it.isNotBlank() }.joinToString(" ")
            if (combined.isNotBlank()) {
                userInput = combined
            }
        }
    }

    LaunchedEffect(aiFeedback) {
        if (aiFeedback != null) {
            currentStep = PracticeStep.FEEDBACK
            speakText(aiFeedback.substringBefore("✨ Versión Maestra"))
        }
    }

    val categoryAccent = when (technique.type) {
        "Inicio" -> Color(0xFFD97706)
        "Conclusión" -> Color(0xFF059669)
        else -> Color(0xFF1D4ED8)
    }

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = technique.name,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Técnica de ${technique.type} • ${technique.formula.size} Pasos AISO",
                            fontSize = 11.sp,
                            color = categoryAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            stopSpeaking()
                            onBack()
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás",
                            tint = Color(0xFF0F172A)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (isSpeakingTts) {
                                stopSpeaking()
                            } else {
                                val textToRead = when (currentStep) {
                                    PracticeStep.LESSON -> {
                                        val steps = technique.formula.mapIndexed { i, s -> "Paso ${i + 1}: $s" }.joinToString(". ")
                                        "Técnica ${technique.name}. Propósito: ${technique.purpose}. Fórmula exacta: $steps"
                                    }
                                    PracticeStep.EXAMPLE -> {
                                        customProfessionExample ?: "Ejemplo del libro: ${technique.example}"
                                    }
                                    PracticeStep.CHALLENGE -> {
                                        if (userInput.isNotBlank()) userInput
                                        else "Completa los pasos de la fórmula para construir tu discurso."
                                    }
                                    PracticeStep.FEEDBACK, PracticeStep.DASHBOARD -> {
                                        aiFeedback ?: "Evaluación lista."
                                    }
                                }
                                speakText(textToRead)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isSpeakingTts) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Narrar con Voz IA",
                            tint = if (isSpeakingTts) Color(0xFFD97706) else Color(0xFF10B981)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (currentStep) {
                        PracticeStep.LESSON -> {
                            Button(
                                onClick = {
                                    stopSpeaking()
                                    currentStep = PracticeStep.EXAMPLE
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = categoryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("2. Ver Ejemplos y Adaptar con IA →", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        PracticeStep.EXAMPLE -> {
                            OutlinedButton(
                                onClick = { currentStep = PracticeStep.LESSON },
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0F172A)),
                                modifier = Modifier.height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Fórmula")
                            }
                            Button(
                                onClick = {
                                    stopSpeaking()
                                    currentStep = PracticeStep.CHALLENGE
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = categoryAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("3. Abrir Constructor IA →", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        PracticeStep.CHALLENGE -> {
                            Button(
                                onClick = {
                                    if (speechController.isListening) {
                                        speechController.stopAndFinish()
                                    }
                                    stopSpeaking()
                                    onEvaluate(userInput)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("evaluate_technique_button"),
                                enabled = userInput.isNotBlank() && !isEvaluating,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isEvaluating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Evaluando Fórmula con AISO IA...", fontWeight = FontWeight.ExtraBold)
                                } else {
                                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Evaluar mi Discurso con IA", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                }
                            }
                        }
                        PracticeStep.FEEDBACK -> {
                            OutlinedButton(
                                onClick = { currentStep = PracticeStep.CHALLENGE },
                                border = BorderStroke(1.dp, Color(0xFF1D4ED8)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1D4ED8)),
                                modifier = Modifier.height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Editar")
                            }
                            Button(
                                onClick = { currentStep = PracticeStep.DASHBOARD },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Ver Telemetría y Dominar →", fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                        PracticeStep.DASHBOARD -> {
                            Button(
                                onClick = {
                                    stopSpeaking()
                                    onComplete()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Marcar Técnica como Dominada", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues)
                .imePadding()
        ) {
            // Interactive Step Navigation Pills on White Header Bar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val visibleSteps = if (aiFeedback != null) {
                    PracticeStep.entries
                } else {
                    listOf(PracticeStep.LESSON, PracticeStep.EXAMPLE, PracticeStep.CHALLENGE)
                }
                items(visibleSteps) { step ->
                    val isCurrent = currentStep == step
                    Surface(
                        color = if (isCurrent) categoryAccent.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.2.dp,
                            if (isCurrent) categoryAccent else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier.clickable {
                            stopSpeaking()
                            currentStep = step
                        }
                    ) {
                        Text(
                            text = step.title,
                            color = if (isCurrent) categoryAccent else Color(0xFF475569),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Main Step Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedContent(targetState = currentStep, label = "technique_step") { step ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        when (step) {
                            PracticeStep.LESSON -> {
                                val totalCards = 1 + technique.formula.size
                                val pagerState = rememberPagerState(pageCount = { totalCards })

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "📖 Tarjetas Deslizables de la Fórmula",
                                        color = Color(0xFF0F172A),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "Tarjeta ${pagerState.currentPage + 1} de $totalCards",
                                        color = categoryAccent,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxWidth(),
                                    pageSpacing = 12.dp
                                ) { page ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 190.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        shape = RoundedCornerShape(22.dp),
                                        border = BorderStroke(1.5.dp, categoryAccent.copy(alpha = 0.55f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            if (page == 0) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = categoryAccent.copy(alpha = 0.14f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "🎯 PROPÓSITO ESCÉNICO",
                                                            color = categoryAccent,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { speakText("Propósito de ${technique.name}: ${technique.purpose}") },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = "Escuchar propósito",
                                                            tint = categoryAccent
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Text(
                                                    text = technique.purpose,
                                                    color = Color(0xFF0F172A),
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    lineHeight = 23.sp
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text(
                                                    text = "👉 Desliza hacia la izquierda para explorar los ${technique.formula.size} pasos exactos de la fórmula.",
                                                    color = Color(0xFF64748B),
                                                    fontSize = 11.5.sp,
                                                    fontStyle = FontStyle.Italic
                                                )
                                            } else {
                                                val stepIdx = page - 1
                                                val stepText = technique.formula[stepIdx]
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = Color(0xFFEFF6FF),
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                                                    ) {
                                                        Text(
                                                            text = "PASO ${stepIdx + 1} DE ${technique.formula.size}",
                                                            color = Color(0xFF1D4ED8),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { speakText("Paso ${stepIdx + 1}: $stepText") },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = "Escuchar paso",
                                                            tint = Color(0xFF1D4ED8)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text(
                                                    text = stepText,
                                                    color = Color(0xFF0F172A),
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    lineHeight = 24.sp
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text(
                                                    text = if (stepIdx < technique.formula.lastIndex) {
                                                        "Siguiente paso: ${technique.formula[stepIdx + 1].take(48)}..."
                                                    } else {
                                                        "¡Último paso de la fórmula! Completa el micro-reto debajo."
                                                    },
                                                    color = Color(0xFF64748B),
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(totalCards) { idx ->
                                        val active = pagerState.currentPage == idx
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 3.dp)
                                                .height(6.dp)
                                                .width(if (active) 20.dp else 6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (active) categoryAccent else Color(0xFFCBD5E1))
                                        )
                                    }
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "📋 Resumen Completo de la Fórmula",
                                                color = Color(0xFF1D4ED8),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp
                                            )
                                            TextButton(
                                                onClick = {
                                                    val allSteps = technique.formula.mapIndexed { i, s -> "Paso ${i + 1}: $s" }.joinToString(". ")
                                                    speakText("Fórmula de ${technique.name}. $allSteps")
                                                }
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = Color(0xFF10B981)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Escuchar Todo", fontSize = 11.5.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        technique.formula.forEachIndexed { index, item ->
                                            Row(
                                                modifier = Modifier.padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = categoryAccent.copy(alpha = 0.16f),
                                                    modifier = Modifier.size(22.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "${index + 1}",
                                                            color = categoryAccent,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = item,
                                                    color = Color(0xFF0F172A),
                                                    fontSize = 13.5.sp,
                                                    lineHeight = 19.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                val firstStep = technique.formula.firstOrNull() ?: ""
                                val quizOptions = remember(technique.id) {
                                    listOf(
                                        firstStep,
                                        "Iniciar pidiendo disculpas por los nervios o por la falta de tiempo.",
                                        "Leer datos desconectados sin mirar al público ni hacer pausas."
                                    )
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Micro-Reto Relámpago de la Lección",
                                                color = Color(0xFFD97706),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "¿Cuál es el PRIMER paso fundamental para activar la técnica «${technique.name}»?",
                                            color = Color(0xFF0F172A),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))

                                        quizOptions.forEachIndexed { idx, optionText ->
                                            val isSelected = selectedQuizOption == idx
                                            val isCorrect = idx == 0
                                            val bgColor = when {
                                                microQuizAnswered && isCorrect -> Color(0xFFF0FDF4)
                                                microQuizAnswered && isSelected && !isCorrect -> Color(0xFFFEF2F2)
                                                isSelected -> Color(0xFFEFF6FF)
                                                else -> Color(0xFFF8FAFC)
                                            }
                                            val borderColor = when {
                                                microQuizAnswered && isCorrect -> Color(0xFF10B981)
                                                microQuizAnswered && isSelected && !isCorrect -> Color(0xFFEF4444)
                                                isSelected -> Color(0xFF2563EB)
                                                else -> Color(0xFFE2E8F0)
                                            }
                                            Surface(
                                                color = bgColor,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, borderColor),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 3.dp)
                                                    .clickable {
                                                        selectedQuizOption = idx
                                                        microQuizAnswered = true
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (microQuizAnswered && isCorrect) Icons.Default.CheckCircle else Icons.Default.Lightbulb,
                                                        contentDescription = null,
                                                        tint = if (microQuizAnswered && isCorrect) Color(0xFF10B981) else Color(0xFF64748B),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = optionText,
                                                        color = Color(0xFF0F172A),
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 17.sp
                                                    )
                                                }
                                            }
                                        }

                                        if (microQuizAnswered) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = if (selectedQuizOption == 0) {
                                                    "✅ ¡Exacto! Dominas el arranque de la fórmula. Ahora explora los ejemplos con IA."
                                                } else {
                                                    "💡 Recuerda: el Paso 1 siempre es «$firstStep»."
                                                },
                                                color = if (selectedQuizOption == 0) Color(0xFF059669) else Color(0xFFD97706),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            PracticeStep.EXAMPLE -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.5.dp, categoryAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.MenuBook,
                                                    contentDescription = null,
                                                    tint = categoryAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Ejemplo Maestro del Libro",
                                                    color = categoryAccent,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { speakText(technique.example) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                colors = ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = Color(0xFFDCFCE7),
                                                    contentColor = Color(0xFF059669)
                                                ),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Escuchar Voz IA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Text(
                                            text = "«${technique.example}»",
                                            color = Color(0xFF0F172A),
                                            fontSize = 15.sp,
                                            fontStyle = FontStyle.Italic,
                                            lineHeight = 22.sp
                                        )
                                    }
                                }

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.2.dp, Color(0xFFE2E8F0)),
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
                                                tint = Color(0xFF1D4ED8),
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "✨ Generador de Ejemplos para tu Profesión",
                                                    color = Color(0xFF0F172A),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp
                                                )
                                                Text(
                                                    text = "AISO IA redactará un discurso aplicando esta técnica en tu sector",
                                                    color = Color(0xFF64748B),
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(ProfessionPresets) { (profName, emoji) ->
                                                val isSelected = selectedProfession == profName && customProfessionInput.isBlank()
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        selectedProfession = profName
                                                        customProfessionInput = ""
                                                        onGenerateCustomExample?.invoke(profName)
                                                    },
                                                    label = {
                                                        Text(
                                                            "$emoji $profName",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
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
                                                        "O escribe tu profesión/tema (ej: Inmobiliaria, Odontología...)",
                                                        fontSize = 12.sp,
                                                        color = Color(0xFF94A3B8)
                                                    )
                                                },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = Color(0xFF0F172A),
                                                    unfocusedTextColor = Color(0xFF0F172A),
                                                    focusedBorderColor = Color(0xFF1D4ED8),
                                                    unfocusedBorderColor = Color(0xFFCBD5E1),
                                                    focusedContainerColor = Color(0xFFF8FAFC),
                                                    unfocusedContainerColor = Color(0xFFF8FAFC)
                                                )
                                            )

                                            Button(
                                                onClick = {
                                                    val targetTopic = customProfessionInput.ifBlank { selectedProfession }
                                                    onGenerateCustomExample?.invoke(targetTopic)
                                                },
                                                enabled = !isGeneratingCustomExample,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF1D4ED8)
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.height(50.dp)
                                            ) {
                                                if (isGeneratingCustomExample) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = Color.White,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(Icons.Default.AutoAwesome, contentDescription = "Generar", modifier = Modifier.size(18.dp), tint = Color.White)
                                                }
                                            }
                                        }

                                        AnimatedVisibility(visible = !customProfessionExample.isNullOrBlank()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 12.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0xFFF0FDF4))
                                                    .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(14.dp))
                                                    .padding(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "🎯 Ejemplo IA para ${customProfessionInput.ifBlank { selectedProfession }}:",
                                                        color = Color(0xFF059669),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 12.sp
                                                    )
                                                    IconButton(
                                                        onClick = { speakText(customProfessionExample ?: "") },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = "Escuchar ejemplo adaptado",
                                                            tint = Color(0xFF10B981),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "«${customProfessionExample ?: ""}»",
                                                    color = Color(0xFF0F172A),
                                                    fontSize = 13.5.sp,
                                                    fontStyle = FontStyle.Italic,
                                                    lineHeight = 19.sp
                                                )
                                                if (!customProfessionBreakdown.isNullOrBlank()) {
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = "🔍 Desglose de la Fórmula:\n$customProfessionBreakdown",
                                                        color = Color(0xFF1D4ED8),
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            PracticeStep.CHALLENGE -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🛠️ Constructor de tu Discurso",
                                        color = Color(0xFF0F172A),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, categoryAccent),
                                        modifier = Modifier.clickable {
                                            useGuidedBuilder = !useGuidedBuilder
                                        }
                                    ) {
                                        Text(
                                            text = if (useGuidedBuilder) "Modo: Paso a Paso" else "Modo: Discurso Libre",
                                            color = categoryAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                if (speechController.isListening) {
                                    Surface(
                                        color = Color(0xFFF0FDF4),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "🎙️ Escuchando tu voz en vivo...",
                                                color = Color(0xFF059669),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            TextButton(onClick = { speechController.stopAndFinish() }) {
                                                Text("Detener", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                if (useGuidedBuilder) {
                                    Text(
                                        text = "Completa cada bloque de la fórmula (hablando con el micrófono o escribiendo). Se unirán automáticamente en tu discurso final:",
                                        color = Color(0xFF475569),
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )

                                    technique.formula.forEachIndexed { idx, formulaInstruction ->
                                        val stepValue = stepInputs.getOrNull(idx) ?: ""
                                        val isCompleted = stepValue.trim().length >= 5
                                        val isThisMicActive = speechController.isListening && activeMicStepIndex == idx

                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color.White),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(
                                                1.2.dp,
                                                if (isCompleted) Color(0xFF10B981) else Color(0xFFE2E8F0)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.Build,
                                                            contentDescription = null,
                                                            tint = if (isCompleted) Color(0xFF10B981) else categoryAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = "Paso ${idx + 1}: $formulaInstruction",
                                                            color = Color(0xFF0F172A),
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.5.sp
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            if (isThisMicActive) {
                                                                speechController.stopAndFinish()
                                                                activeMicStepIndex = -1
                                                            } else {
                                                                stopSpeaking()
                                                                activeMicStepIndex = idx
                                                                baseTextBeforeMic = stepValue.trim()
                                                                speechController.start(resetText = true)
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isThisMicActive) Color(0xFFDC2626)
                                                                else Color(0xFFEFF6FF)
                                                            )
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isThisMicActive) Icons.Default.Stop else Icons.Default.Mic,
                                                            contentDescription = "Dictar Paso ${idx + 1}",
                                                            tint = if (isThisMicActive) Color.White else Color(0xFF1D4ED8),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(8.dp))

                                                OutlinedTextField(
                                                    value = stepValue,
                                                    onValueChange = { newVal ->
                                                        if (idx in stepInputs.indices) {
                                                            stepInputs[idx] = newVal
                                                            userInput = stepInputs.filter { it.isNotBlank() }.joinToString(" ")
                                                        }
                                                    },
                                                    placeholder = {
                                                        Text(
                                                            "Escribe o dicta con 🎙️ el Paso ${idx + 1}...",
                                                            fontSize = 12.sp,
                                                            color = Color(0xFF94A3B8)
                                                        )
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    minLines = 2,
                                                    maxLines = 4,
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedTextColor = Color(0xFF0F172A),
                                                        unfocusedTextColor = Color(0xFF0F172A),
                                                        focusedBorderColor = categoryAccent,
                                                        unfocusedBorderColor = Color(0xFFCBD5E1),
                                                        focusedContainerColor = Color(0xFFF8FAFC),
                                                        unfocusedContainerColor = Color(0xFFF8FAFC)
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "Guía Rápida de la Fórmula:",
                                                color = categoryAccent,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            technique.formula.forEachIndexed { idx, stepStr ->
                                                Text(
                                                    text = "${idx + 1}. $stepStr",
                                                    color = Color(0xFF334155),
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = userInput,
                                        onValueChange = { userInput = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 160.dp),
                                        placeholder = {
                                            Text(
                                                "Escribe o dicta con el micrófono tu discurso completo aplicando la fórmula...",
                                                color = Color(0xFF94A3B8)
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF0F172A),
                                            unfocusedTextColor = Color(0xFF0F172A),
                                            focusedBorderColor = categoryAccent,
                                            unfocusedBorderColor = Color(0xFFCBD5E1),
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White
                                        )
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Button(
                                            onClick = {
                                                if (speechController.isListening) {
                                                    speechController.stopAndFinish()
                                                } else {
                                                    stopSpeaking()
                                                    activeMicStepIndex = -1
                                                    baseTextBeforeMic = userInput.trim()
                                                    speechController.start(resetText = true)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (speechController.isListening) Color(0xFFDC2626) else Color(0xFF1D4ED8)
                                            ),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Icon(
                                                imageVector = if (speechController.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                                contentDescription = null,
                                                tint = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                if (speechController.isListening) "Detener Dictado" else "Dictar Discurso por Voz",
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                if (userInput.isNotBlank()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "🎙️ Vista Previa de tu Discurso Ensamblado:",
                                                    color = Color(0xFF1D4ED8),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp
                                                )
                                                IconButton(
                                                    onClick = { speakText(userInput) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = "Escuchar mi discurso",
                                                        tint = Color(0xFF10B981),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "«$userInput»",
                                                color = Color(0xFF0F172A),
                                                fontSize = 13.5.sp,
                                                fontStyle = FontStyle.Italic,
                                                lineHeight = 19.sp
                                            )
                                        }
                                    }
                                }
                            }

                            PracticeStep.FEEDBACK -> {
                                val rawFeedback = aiFeedback ?: "Evaluación completada."
                                val mainDiagnosis = rawFeedback.substringBefore("\n\n✨ Versión Maestra AISO:")
                                val upgradedMaster = if (rawFeedback.contains("✨ Versión Maestra AISO:")) {
                                    rawFeedback.substringAfter("✨ Versión Maestra AISO:").trim()
                                } else ""

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🤖 Diagnóstico del Mentor AISO IA",
                                                color = Color(0xFF1D4ED8),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 15.sp
                                            )
                                            IconButton(
                                                onClick = { speakText(mainDiagnosis) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "Escuchar diagnóstico",
                                                    tint = Color(0xFF10B981)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = mainDiagnosis,
                                            color = Color(0xFF0F172A),
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        )
                                    }
                                }

                                if (upgradedMaster.isNotBlank()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = Color(0xFFD97706),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "Versión Elevada por AISO IA",
                                                        color = Color(0xFF059669),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 14.sp
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { speakText(upgradedMaster) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = "Escuchar versión maestra",
                                                        tint = Color(0xFF059669)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = upgradedMaster,
                                                color = Color(0xFF0F172A),
                                                fontSize = 14.5.sp,
                                                fontStyle = FontStyle.Italic,
                                                lineHeight = 21.sp
                                            )
                                        }
                                    }
                                }
                            }

                            PracticeStep.DASHBOARD -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.5.dp, categoryAccent.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Telemetría de Maestría AISO",
                                            color = Color(0xFF0F172A),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 17.sp
                                        )
                                        Text(
                                            text = technique.name,
                                            color = categoryAccent,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )

                                        Spacer(modifier = Modifier.height(16.dp))

                                        if (voiceMetrics != null) {
                                            TechniqueMetricBar(
                                                label = "Fidelidad a la Fórmula (${technique.formula.size} pasos)",
                                                progress = voiceMetrics.pace,
                                                color = Color(0xFF10B981)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            TechniqueMetricBar(
                                                label = "Claridad y Estructura Retórica",
                                                progress = voiceMetrics.clarity,
                                                color = Color(0xFF1D4ED8)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            TechniqueMetricBar(
                                                label = "Impacto Emocional y Persuasión",
                                                progress = voiceMetrics.sentiment,
                                                color = Color(0xFFD97706)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechniqueMetricBar(
    label: String,
    progress: Float,
    color: Color
) {
    val pct = (progress * 100).toInt().coerceIn(0, 100)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color(0xFF334155),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$pct%",
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = Color(0xFFE2E8F0)
        )
    }
}
