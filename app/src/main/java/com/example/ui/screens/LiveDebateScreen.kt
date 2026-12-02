package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.rememberInAppSpeechController
import com.example.viewmodel.ChatMessage
import com.example.viewmodel.OratoriaViewModel
import com.example.viewmodel.debateOpponents
import kotlinx.coroutines.delay
import java.util.Locale

private val DebateTacticalStarters = listOf(
    "Puente Retórico" to "Entiendo ese punto de vista; sin embargo, la cuestión de fondo que debemos evaluar con hechos es que ",
    "Técnica A.V.R." to "Agradezco la precisión de tu argumento y valoro esa perspectiva, pero si miramos el impacto real ",
    "Dato + Historia" to "Las cifras demuestran una tendencia clara, y en la práctica diaria vemos cómo ",
    "Inversión de Carga" to "Antes de asumir que es inviable, preguntémonos: ¿cuál es el costo real de no actuar hoy frente a "
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDebateScreen(
    viewModel: OratoriaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val topic by viewModel.debateTopic.collectAsState()
    val stance by viewModel.debateStance.collectAsState()
    val selectedOpponent by viewModel.selectedDebateOpponent.collectAsState()
    val messages by viewModel.debateMessages.collectAsState()
    val metrics by viewModel.debateMetrics.collectAsState()
    val currentRound by viewModel.debateRound.collectAsState()
    val isLoading by viewModel.isDebateLoading.collectAsState()
    val isFinished by viewModel.debateFinished.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var baseTextBeforeMic by remember { mutableStateOf("") }
    var ttsEnabled by remember { mutableStateOf(true) }
    var showTacticsBar by remember { mutableStateOf(true) }
    var showCustomTopicDialog by remember { mutableStateOf(false) }
    var customTopicInput by remember { mutableStateOf("") }

    // 60-second round timer
    var timerSecondsLeft by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // TTS for opponent voice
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

    // Speak opponent replies when a new AI message arrives
    LaunchedEffect(messages.size) {
        val lastMsg = messages.lastOrNull()
        if (lastMsg != null && !lastMsg.isFromUser && ttsEnabled) {
            val cleanText = lastMsg.text
                .substringBefore("🛡️ Tip Táctico")
                .replace(Regex("[🎓🎯🌧️⚖️🏆✨]"), "")
                .trim()
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "debate_tts")
        }
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSecondsLeft > 0) {
            delay(1000L)
            timerSecondsLeft--
        }
        if (timerSecondsLeft == 0) {
            timerRunning = false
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
            viewModel.startLiveDebate()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            speechController.cancel()
            viewModel.stopLiveDebate()
        }
    }

    BackHandler {
        speechController.cancel()
        tts?.stop()
        viewModel.stopLiveDebate()
        onBack()
    }

    if (showCustomTopicDialog) {
        AlertDialog(
            onDismissRequest = { showCustomTopicDialog = false },
            title = { Text("Personalizar Tema de Debate", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Escribe cualquier moción, ley, tesis de negocio o dilema polémico que quieras debatir con la IA:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = customTopicInput,
                        onValueChange = { customTopicInput = it },
                        label = { Text("Tema o Moción de Debate") },
                        placeholder = { Text("Ej: Implementar trabajo 100% remoto permanente en toda la empresa") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customTopicInput.isNotBlank()) {
                            viewModel.setCustomDebateTopic(customTopicInput)
                            timerSecondsLeft = 60
                            timerRunning = false
                            showCustomTopicDialog = false
                        }
                    }
                ) {
                    Text("Iniciar Debate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTopicDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF060B19), Color(0xFF0B132B), Color(0xFF060B19))
    )

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Arena de Debate en Vivo IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            if (isFinished) "Debate Finalizado • Veredicto Listo"
                            else "Ronda $currentRound de 4 • vs. ${selectedOpponent.name}",
                            fontSize = 11.sp,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            tts?.stop()
                            viewModel.stopLiveDebate()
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
                    // Toggle TTS Voice
                    IconButton(
                        onClick = {
                            ttsEnabled = !ttsEnabled
                            if (!ttsEnabled) tts?.stop()
                        }
                    ) {
                        Icon(
                            imageVector = if (ttsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voz del Contrincante",
                            tint = if (ttsEnabled) Color(0xFF10B981) else Color(0xFF94A3B8)
                        )
                    }
                    // Custom topic button
                    IconButton(
                        onClick = {
                            customTopicInput = topic
                            showCustomTopicDialog = true
                        }
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Tema Personalizado",
                            tint = Color(0xFFFBBF24)
                        )
                    }
                    // Random new topic
                    IconButton(
                        onClick = {
                            speechController.cancel()
                            tts?.stop()
                            timerSecondsLeft = 60
                            timerRunning = false
                            viewModel.startLiveDebate()
                        }
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Cambiar Tema",
                            tint = Color(0xFF38BDF8)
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
                        // Optional Tactical Starters Strip
                        AnimatedVisibility(visible = showTacticsBar) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0F172A))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "⚡ Tácticas AISO (toca para usar en tu argumento):",
                                        color = Color(0xFFFBBF24),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val userTurns = messages.count { it.isFromUser }
                                    if (userTurns >= 1 && !isLoading) {
                                        Text(
                                            text = "⚖️ Pedir Veredicto",
                                            color = Color(0xFF38BDF8),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    val closingArg = inputText.ifBlank {
                                                        "Solicito el veredicto final con base en los argumentos expuestos."
                                                    }
                                                    viewModel.sendDebateMessage(closingArg, forceFinalVerdict = true)
                                                    inputText = ""
                                                    baseTextBeforeMic = ""
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(DebateTacticalStarters) { (label, starterText) ->
                                        AssistChip(
                                            onClick = {
                                                inputText = if (inputText.isBlank()) starterText else "$inputText $starterText"
                                            },
                                            label = {
                                                Text(
                                                    label,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFFE2E8F0),
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Shield,
                                                    contentDescription = null,
                                                    tint = Color(0xFF38BDF8),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            colors = AssistChipDefaults.assistChipColors(
                                                containerColor = Color(0xFF1E293B)
                                            ),
                                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f))
                                        )
                                    }
                                }
                            }
                        }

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
                                        text = "🎙️ Escuchando tu argumento en vivo...",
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
                            // Mic Button
                            IconButton(
                                onClick = {
                                    if (speechController.isListening) {
                                        speechController.stopAndFinish()
                                    } else {
                                        tts?.stop()
                                        baseTextBeforeMic = inputText.trim()
                                        timerRunning = true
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
                                    .testTag("debate_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (speechController.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = "Dictar por voz",
                                    tint = if (speechController.isListening) Color.White else Color(0xFF38BDF8)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        "Habla o escribe tu argumento ($stance)...",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 13.sp
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("debate_argument_input"),
                                enabled = !isLoading,
                                maxLines = 3,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF38BDF8),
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
                                        timerRunning = false
                                        timerSecondsLeft = 60
                                        viewModel.sendDebateMessage(inputText)
                                        inputText = ""
                                        baseTextBeforeMic = ""
                                    }
                                },
                                enabled = !isLoading && inputText.isNotBlank(),
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (!isLoading && inputText.isNotBlank()) Color(0xFF2563EB)
                                        else Color(0xFF1E293B)
                                    )
                                    .testTag("debate_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Enviar argumento",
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
                                timerSecondsLeft = 60
                                timerRunning = false
                                viewModel.startLiveDebate()
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8))
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nuevo Debate", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                speechController.cancel()
                                tts?.stop()
                                viewModel.stopLiveDebate()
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
            // 1. Selector de Contrincante IA
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(debateOpponents) { opponent ->
                    val isSelected = opponent.id == selectedOpponent.id
                    Surface(
                        color = if (isSelected) Color(0xFF1E3A8A) else Color(0xFF0F172A),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) Color(0xFF38BDF8) else Color(0xFF1E293B)
                        ),
                        modifier = Modifier
                            .clickable {
                                if (!isSelected) {
                                    viewModel.selectDebateOpponent(opponent)
                                    viewModel.startLiveDebate(customTopic = topic)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(opponent.emoji, fontSize = 16.sp)
                            Column {
                                Text(
                                    text = opponent.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = opponent.title,
                                    color = if (isSelected) Color(0xFF93C5FD) else Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. Tarjeta de Moción, Postura, Cronómetro y Marcador Tug-of-War
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Postura Chips
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("A FAVOR", "EN CONTRA").forEach { option ->
                                val active = stance == option
                                val chipColor = if (option == "A FAVOR") Color(0xFF10B981) else Color(0xFFF43F5E)
                                Surface(
                                    color = if (active) chipColor.copy(alpha = 0.22f) else Color(0xFF1E293B),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, if (active) chipColor else Color.Transparent),
                                    modifier = Modifier.clickable {
                                        if (!active) {
                                            viewModel.setDebateStance(option)
                                            viewModel.startLiveDebate(customTopic = topic)
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (option == "A FAVOR") "👍 A FAVOR" else "👎 EN CONTRA",
                                        color = if (active) chipColor else Color(0xFF94A3B8),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Cronómetro de Turno 60s
                        val timerColor = when {
                            timerSecondsLeft <= 10 -> Color(0xFFEF4444)
                            timerSecondsLeft <= 25 -> Color(0xFFF59E0B)
                            else -> Color(0xFF38BDF8)
                        }
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, timerColor.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable {
                                if (timerRunning) {
                                    timerRunning = false
                                } else {
                                    if (timerSecondsLeft == 0) timerSecondsLeft = 60
                                    timerRunning = true
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (timerRunning) Icons.Default.Timer else Icons.Default.PlayArrow,
                                    contentDescription = "Cronómetro de turno",
                                    tint = timerColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${timerSecondsLeft}s",
                                    color = timerColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Moción de Debate
                    Text(
                        text = "\"$topic\"",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Barra Tug-of-War de Dominio del Debate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tú (${metrics.userDominancePercent}%)",
                            color = Color(0xFF10B981),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Dominio de la Arena",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${selectedOpponent.name.substringBefore(" ")} (${100 - metrics.userDominancePercent}%)",
                            color = Color(0xFFF43F5E),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFF43F5E).copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(metrics.userDominancePercent / 100f)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF10B981), Color(0xFF38BDF8))
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 3 Mini Medidores Retóricos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DebateMetricPill(label = "Persuasión", score = metrics.persuasionScore, color = Color(0xFF38BDF8))
                        DebateMetricPill(label = "Lógica y Datos", score = metrics.logicScore, color = Color(0xFFFBBF24))
                        DebateMetricPill(label = "Temple AISO", score = metrics.composureScore, color = Color(0xFF10B981))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Historial de Intercambios del Debate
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
                    DebateMessageCard(message = message, stance = stance)
                }
                if (isLoading) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF38BDF8),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "${selectedOpponent.emoji} ${selectedOpponent.name} está preparando su contraargumento...",
                                    color = Color(0xFF93C5FD),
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
private fun DebateMetricPill(label: String, score: Int, color: Color) {
    Surface(
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                color = Color(0xFFCBD5E1),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$score%",
                color = color,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun DebateMessageCard(message: ChatMessage, stance: String) {
    val isUser = message.isFromUser
    if (isUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A8A)),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                modifier = Modifier.widthIn(max = 325.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🎙️ Tu Argumento ($stance)",
                        color = Color(0xFF93C5FD),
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
        // Parse opponent reply, tactical tip, and final verdict if present
        val raw = message.text
        val mainReply = raw.substringBefore("\n\n🛡️ Tip Táctico AISO:").substringBefore("\n\n🏆 VEREDICTO FINAL AISO:")
        val tacticalTip = if (raw.contains("🛡️ Tip Táctico AISO:")) {
            raw.substringAfter("🛡️ Tip Táctico AISO:").substringBefore("\n\n🏆 VEREDICTO FINAL AISO:").trim()
        } else ""
        val verdict = if (raw.contains("🏆 VEREDICTO FINAL AISO:")) {
            raw.substringAfter("🏆 VEREDICTO FINAL AISO:").trim()
        } else ""

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(0.95f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = mainReply,
                        color = Color(0xFFF8FAFC),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )

                    if (tacticalTip.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(9.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Lightbulb,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Coach AISO: $tacticalTip",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (verdict.isNotBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF064E3B)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "VEREDICTO DEL JURADO AISO IA",
                                color = Color(0xFFA7F3D0),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = verdict,
                            color = Color.White,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    DebateMessageCard(message = message, stance = "Orador")
}
