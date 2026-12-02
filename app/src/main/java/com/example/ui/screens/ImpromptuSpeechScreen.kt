package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.rememberInAppSpeechController
import com.example.viewmodel.ChatMessage
import com.example.viewmodel.OratoriaViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private val ImpromptuCategories = listOf(
    "Liderazgo" to "👑",
    "Storytelling" to "📖",
    "Filosofía" to "🧠",
    "Ventas & Pitch" to "🚀"
)

private val ThreeActsStepGuides = listOf(
    1 to ("1. Gancho Magnético" to "Inicia con una pregunta retórica, una cifra sorprendente o una confesión breve de 10 segundos."),
    2 to ("2. Cuerpo + Historia" to "Conecta la idea con una anécdota humana (como Juan o Laura) y aplica la Trinidad de la Influencia."),
    3 to ("3. Cierre Memorable" to "Sintetiza en una frase fuerza y lanza un llamado a la acción inmediato.")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpromptuSpeechScreen(
    viewModel: OratoriaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val topic by viewModel.impromptuTopic.collectAsState()
    val category by viewModel.impromptuCategory.collectAsState()
    val challengeWords by viewModel.impromptuChallengeWords.collectAsState()
    val currentStep by viewModel.impromptuCurrentStep.collectAsState()
    val telemetry by viewModel.impromptuTelemetry.collectAsState()
    val messages by viewModel.impromptuMessages.collectAsState()
    val isLoading by viewModel.isImpromptuLoading.collectAsState()
    val isFinished by viewModel.impromptuFinished.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var baseTextBeforeMic by remember { mutableStateOf("") }
    var isTimedChallengeMode by remember { mutableStateOf(false) } // false = 3 Actos Guiados, true = Reto 60s Non-Stop
    var ttsEnabled by remember { mutableStateOf(true) }

    // Timer for 60s Non-Stop Challenge
    var challengeSecondsLeft by remember { mutableIntStateOf(60) }
    var challengeTimerRunning by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // TTS setup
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

    LaunchedEffect(messages.size) {
        val lastMsg = messages.lastOrNull()
        if (lastMsg != null && !lastMsg.isFromUser && ttsEnabled && messages.size > 1) {
            val cleanSpeech = lastMsg.text
                .substringBefore("✨ Versión Elevada")
                .replace(Regex("[🎙️✨🏆]"), "")
                .trim()
            tts?.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, null, "impromptu_tts")
        }
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(challengeTimerRunning) {
        while (challengeTimerRunning && challengeSecondsLeft > 0) {
            delay(1000L)
            challengeSecondsLeft--
        }
        if (challengeSecondsLeft == 0) {
            challengeTimerRunning = false
        }
    }

    val speechController = rememberInAppSpeechController(
        language = "es-ES",
        continuous = true,
        onTranscriptChanged = { liveSpoken ->
            if (liveSpoken.isNotBlank()) {
                inputText = if (baseTextBeforeMic.isBlank()) liveSpoken else "$baseTextBeforeMic $liveSpoken"
            }
        }
    )

    LaunchedEffect(Unit) {
        if (topic.isBlank()) {
            viewModel.startImpromptuSpeech()
        }
    }

    BackHandler {
        speechController.cancel()
        tts?.stop()
        viewModel.stopImpromptuSpeech()
        onBack()
    }

    // Combine all spoken words across the session + current input to check which challenge words were used
    val allUserSpokenSoFar = remember(messages, inputText) {
        val prev = messages.filter { it.isFromUser }.joinToString(" ") { it.text }
        "$prev $inputText"
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060B19), Color(0xFF0F172A), Color(0xFF060B19))
    )

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Laboratorio de Improvisación IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            if (isTimedChallengeMode) "Modo Reto 60s + Palabras Comodín"
                            else "Estructura AISO en 3 Actos • Paso $currentStep de 3",
                            fontSize = 11.sp,
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            tts?.stop()
                            viewModel.stopImpromptuSpeech()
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
                            ttsEnabled = !ttsEnabled
                            if (!ttsEnabled) tts?.stop()
                        }
                    ) {
                        Icon(
                            imageVector = if (ttsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voz del Mentor",
                            tint = if (ttsEnabled) Color(0xFF10B981) else Color(0xFF94A3B8)
                        )
                    }
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            tts?.stop()
                            challengeTimerRunning = false
                            challengeSecondsLeft = 60
                            viewModel.startImpromptuSpeech()
                        }
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Nuevo Reto",
                            tint = Color(0xFFFBBF24)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A1128)
                )
            )
        },
        bottomBar = {
            if (!isFinished) {
                Surface(
                    color = Color(0xFF0A1128),
                    tonalElevation = 10.dp,
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        if (speechController.isListening) {
                            Surface(
                                color = Color(0xFF064E3B),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "🎙️ Escuchando tu improvisación en vivo...",
                                        color = Color(0xFFA7F3D0),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(
                                        onClick = { speechController.stopAndFinish() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            "Detener",
                                            color = Color(0xFFFCA5A5),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (speechController.isListening) {
                                        speechController.stopAndFinish()
                                    } else {
                                        tts?.stop()
                                        baseTextBeforeMic = inputText.trim()
                                        if (isTimedChallengeMode && !challengeTimerRunning) {
                                            if (challengeSecondsLeft == 0) challengeSecondsLeft = 60
                                            challengeTimerRunning = true
                                        }
                                        speechController.start(resetText = true)
                                    }
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (speechController.isListening) Color(0xFFDC2626)
                                        else Color(0xFF1E293B)
                                    )
                                    .testTag("impromptu_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (speechController.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = "Dictar por voz",
                                    tint = if (speechController.isListening) Color.White else Color(0xFFFBBF24)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            val placeholderLabel = when {
                                isTimedChallengeMode -> "Improvisa tu discurso completo integrando las palabras comodín..."
                                currentStep == 1 -> "Paso 1: Lanza tu Gancho Magnético inicial..."
                                currentStep == 2 -> "Paso 2: Desarrolla el cuerpo con una historia o ejemplo..."
                                else -> "Paso 3: Cierra con una frase memorable y llamado a la acción..."
                            }

                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        placeholderLabel,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.5.sp
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("impromptu_speech_input"),
                                enabled = !isLoading,
                                maxLines = 3,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFFFBBF24),
                                    unfocusedBorderColor = Color(0xFF334155),
                                    focusedContainerColor = Color(0xFF0F172A),
                                    unfocusedContainerColor = Color(0xFF0F172A)
                                )
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = {
                                    if (speechController.isListening) {
                                        speechController.stopAndFinish()
                                    }
                                    if (inputText.isNotBlank()) {
                                        challengeTimerRunning = false
                                        viewModel.sendImpromptuMessage(
                                            userMessageText = inputText,
                                            isFullTimedChallenge = isTimedChallengeMode
                                        )
                                        inputText = ""
                                        baseTextBeforeMic = ""
                                    }
                                },
                                enabled = !isLoading && inputText.isNotBlank(),
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (!isLoading && inputText.isNotBlank()) Color(0xFFD97706)
                                        else Color(0xFF1E293B)
                                    )
                                    .testTag("impromptu_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Enviar",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = Color(0xFF0A1128),
                    tonalElevation = 8.dp,
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                challengeTimerRunning = false
                                challengeSecondsLeft = 60
                                viewModel.startImpromptuSpeech()
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFBBF24))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Otro Tema", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                speechController.cancel()
                                tts?.stop()
                                viewModel.stopImpromptuSpeech()
                                onBack()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                        ) {
                            Text("Finalizar", color = Color(0xFF042F2E), fontWeight = FontWeight.ExtraBold)
                        }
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
        ) {
            // 1. Selector de Categoría + Selector de Modo (3 Actos vs Reto 60s)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(ImpromptuCategories) { (catName, emoji) ->
                        val isSelected = category == catName
                        Surface(
                            color = if (isSelected) Color(0xFF78350F) else Color(0xFF0F172A),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFFFBBF24) else Color(0xFF1E293B)
                            ),
                            modifier = Modifier.clickable {
                                if (!isSelected) {
                                    viewModel.setImpromptuCategory(catName)
                                }
                            }
                        ) {
                            Text(
                                text = "$emoji $catName",
                                color = if (isSelected) Color(0xFFFDE68A) else Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Mode Switch Chip
                Surface(
                    color = if (isTimedChallengeMode) Color(0xFF9A3412) else Color(0xFF1E3A8A),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (isTimedChallengeMode) Color(0xFFFB923C) else Color(0xFF38BDF8)
                    ),
                    modifier = Modifier.clickable {
                        isTimedChallengeMode = !isTimedChallengeMode
                        challengeTimerRunning = false
                        challengeSecondsLeft = 60
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isTimedChallengeMode) Icons.Default.Bolt else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isTimedChallengeMode) "Reto 60s" else "3 Actos",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // 2. Tarjeta Principal del Reto Improvisado + Palabras Comodín + Stepper 3 Actos
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TEMA SORPRESA ($category):",
                            color = Color(0xFFFBBF24),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (isTimedChallengeMode) {
                            Surface(
                                color = Color(0xFF1E293B),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color(0xFFFB923C)),
                                modifier = Modifier.clickable {
                                    if (challengeTimerRunning) {
                                        challengeTimerRunning = false
                                    } else {
                                        if (challengeSecondsLeft == 0) challengeSecondsLeft = 60
                                        challengeTimerRunning = true
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (challengeTimerRunning) Icons.Default.Timer else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color(0xFFFB923C),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${challengeSecondsLeft}s",
                                        color = Color(0xFFFB923C),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "\"$topic\"",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Palabras Comodín para entrenar agilidad mental (se iluminan en verde al pronunciarlas)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Comodines:",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        challengeWords.forEach { word ->
                            val used = allUserSpokenSoFar.contains(word, ignoreCase = true)
                            Surface(
                                color = if (used) Color(0xFF064E3B) else Color(0xFF1E293B),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (used) Color(0xFF10B981) else Color(0xFF475569)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (used) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = word,
                                        color = if (used) Color(0xFFA7F3D0) else Color(0xFFE2E8F0),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Stepper visual de los 3 Actos AISO (si está en modo guiado)
                    if (!isTimedChallengeMode) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThreeActsStepGuides.forEach { (stepNumber, pair) ->
                                val (stepTitle, _) = pair
                                val isCurrent = currentStep == stepNumber && !isFinished
                                val isDone = currentStep > stepNumber || isFinished
                                val stepColor = when {
                                    isDone -> Color(0xFF10B981)
                                    isCurrent -> Color(0xFFFBBF24)
                                    else -> Color(0xFF334155)
                                }
                                Surface(
                                    color = stepColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, stepColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stepTitle,
                                        color = if (isCurrent || isDone) Color.White else Color(0xFF94A3B8),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        val activeGuide = ThreeActsStepGuides.firstOrNull { it.first == currentStep }?.second?.second
                        if (activeGuide != null && !isFinished) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "💡 $activeGuide",
                                color = Color(0xFFFDE68A),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // Telemetría de Improvisación (cuando ya hay al menos 1 evaluación de IA)
                    AnimatedVisibility(visible = telemetry.openingHookScore > 0) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            HorizontalDivider(color = Color(0xFF1E293B))
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ImpromptuScorePill("Gancho", telemetry.openingHookScore, Color(0xFFFBBF24))
                                ImpromptuScorePill("Estructura", telemetry.structureScore, Color(0xFF38BDF8))
                                ImpromptuScorePill("Cierre", telemetry.closingImpactScore, Color(0xFF10B981))
                                ImpromptuScorePill("Agilidad", telemetry.mentalAgilityScore, Color(0xFFC084FC))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Flujo de Intervenciones y Coaching con Versión Elevada
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { message ->
                    ImpromptuMessageCard(message = message)
                }
                if (isLoading) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFFFBBF24),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "AISO IA está evaluando tu estructura y redactando una versión elevada...",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImpromptuScorePill(label: String, score: Int, color: Color) {
    Surface(
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$score%",
                color = color,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = Color(0xFFCBD5E1),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ImpromptuMessageCard(message: ChatMessage) {
    if (message.isFromUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F)),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 325.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🎙️ Tu Improvisación",
                        color = Color(0xFFFDE68A),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = message.text,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    } else {
        val raw = message.text
        val mainFeedback = raw.substringBefore("\n\n✨ Versión Elevada AISO:")
        val upgraded = if (raw.contains("✨ Versión Elevada AISO:")) {
            raw.substringAfter("✨ Versión Elevada AISO:").trim()
        } else ""

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(0.96f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = mainFeedback,
                    color = Color(0xFFF8FAFC),
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )

                if (upgraded.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = Color(0xFF1E293B),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Versión Elevada por AISO IA (Modelo Maestro):",
                                    color = Color(0xFF6EE7B7),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = upgraded,
                                color = Color(0xFFE2E8F0),
                                fontSize = 12.5.sp,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
