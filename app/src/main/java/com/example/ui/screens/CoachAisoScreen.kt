package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.CoachAisoViewModel
import com.example.viewmodel.CoachCallMessage
import com.example.viewmodel.CoachReflectionNote
import com.example.viewmodel.CoachSupportMode
import kotlinx.coroutines.delay
import java.util.Locale

// Paleta limpia de serenidad, empatía y alto contraste sobre fondo blanco
private val BgSereneWhite = Color(0xFFF8FAFC)
private val CardWhite = Color(0xFFFFFFFF)
private val TextDeepNavy = Color(0xFF0F172A)
private val TextSlate = Color(0xFF334155)
private val TextMuted = Color(0xFF64748B)
private val BorderSoft = Color(0xFFE2E8F0)

private val CoachTeal = Color(0xFF0D9488)
private val CoachTealDark = Color(0xFF0F766E)
private val CoachTealSoft = Color(0xFFF0FDFA)
private val CoachTealBorder = Color(0xFF99F6E4)

private val CoachIndigo = Color(0xFF4F46E5)
private val CoachIndigoSoft = Color(0xFFEEF2FF)
private val CoachIndigoBorder = Color(0xFFC7D2FE)

private val CoachWarmAmber = Color(0xFFD97706)
private val CoachWarmAmberSoft = Color(0xFFFFFBEB)
private val CoachWarmAmberBorder = Color(0xFFFDE68A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachAisoScreen(
    onBack: () -> Unit,
    viewModel: CoachAisoViewModel = viewModel()
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val selectedMode by viewModel.selectedMode.collectAsState()
    val isCallActive by viewModel.isCallActive.collectAsState()
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val isThinking by viewModel.isThinking.collectAsState()
    val streamingReply by viewModel.streamingReply.collectAsState()
    val textInput by viewModel.textInput.collectAsState()
    val isBreathingWidgetOpen by viewModel.isBreathingWidgetOpen.collectAsState()
    val reflectionNote by viewModel.reflectionNote.collectAsState()
    val isGeneratingReflection by viewModel.isGeneratingReflection.collectAsState()
    val messages by viewModel.messages.collectAsState()

    var isCoachSpeaking by remember { mutableStateOf(false) }
    var isMicListening by remember { mutableStateOf(false) }
    var livePartialTranscript by remember { mutableStateOf("") }
    var callDurationSeconds by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()

    // Cronómetro de la llamada activa
    LaunchedEffect(isCallActive) {
        if (isCallActive) {
            while (isCallActive) {
                delay(1000L)
                callDurationSeconds += 1
            }
        } else {
            callDurationSeconds = 0
        }
    }

    // Auto-scroll suave cuando llegan nuevos mensajes
    LaunchedEffect(messages.size, streamingReply, reflectionNote) {
        val totalItems = messages.size + 4
        if (totalItems > 0) {
            try {
                listState.animateScrollToItem(totalItems - 1)
            } catch (_: Exception) {
            }
        }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    fun startListeningMicrophone() {
        if (speechRecognizer == null) {
            Toast.makeText(
                context,
                "Reconocimiento de voz no disponible en este dispositivo. Usa el chat de texto abajo.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            livePartialTranscript = ""
            speechRecognizer.startListening(intent)
            isMicListening = true
        } catch (_: Exception) {
            isMicListening = false
        }
    }

    fun stopListeningMicrophone() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        isMicListening = false
    }

    // TextToSpeech con UtteranceProgressListener para reactivar micrófono en modo Manos Libres
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.forLanguageTag("es-ES")
                instance?.setSpeechRate(0.98f)
                instance?.setPitch(0.97f)
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            isCoachSpeaking = true
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            isCoachSpeaking = false
                            if (viewModel.isCallActive.value &&
                                viewModel.handsFreeEnabled.value &&
                                utteranceId == "coach_call_turn"
                            ) {
                                startListeningMicrophone()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            isCoachSpeaking = false
                        }
                    }
                })
            }
        }
        instance
    }

    fun speakCoachMessage(text: String, utteranceId: String = "coach_call_turn") {
        val clean = text
            .replace("*", "")
            .replace("#", "")
            .replace("«", "")
            .replace("»", "")
            .trim()
        if (clean.isNotBlank()) {
            stopListeningMicrophone()
            isCoachSpeaking = true
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    fun stopCoachVoice() {
        tts?.stop()
        isCoachSpeaking = false
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (!isCallActive) {
                viewModel.setCallActive(true)
                speakCoachMessage(viewModel.getInitialGreeting(), "coach_call_turn")
            } else {
                startListeningMicrophone()
            }
        } else {
            Toast.makeText(
                context,
                "Puedes conversar con Coach AISO escribiendo en el chat o activar el micrófono cuando gustes.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    DisposableEffect(speechRecognizer, tts) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isMicListening = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isMicListening = false
            }

            override fun onError(error: Int) {
                isMicListening = false
                livePartialTranscript = ""
            }

            override fun onResults(results: Bundle?) {
                isMicListening = false
                livePartialTranscript = ""
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (spoken.isNotBlank()) {
                    viewModel.sendUserTurn(
                        rawUserText = spoken,
                        onAiReplyReady = { aiReply ->
                            speakCoachMessage(aiReply, "coach_call_turn")
                        }
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (partial.isNotBlank()) {
                    livePartialTranscript = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        speechRecognizer?.setRecognitionListener(listener)

        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
            tts?.stop()
            tts?.shutdown()
        }
    }

    fun toggleCallStartOrEnd() {
        if (isCallActive) {
            stopListeningMicrophone()
            stopCoachVoice()
            viewModel.setCallActive(false)
            viewModel.generateSessionReflectionNote()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                viewModel.setCallActive(true)
                speakCoachMessage(viewModel.getInitialGreeting(), "coach_call_turn")
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun toggleMicPushToTalk() {
        if (isMicListening) {
            stopListeningMicrophone()
            return
        }
        stopCoachVoice()
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            if (!isCallActive) {
                viewModel.setCallActive(true)
            }
            startListeningMicrophone()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        containerColor = BgSereneWhite,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Coach AISO",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = TextDeepNavy
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isCallActive) CoachTealSoft else CoachIndigoSoft,
                                border = BorderStroke(
                                    1.dp,
                                    if (isCallActive) CoachTealBorder else CoachIndigoBorder
                                )
                            ) {
                                Text(
                                    text = if (isCallActive) "● EN LLAMADA ${formatCallSeconds(callDurationSeconds)}" else "LLAMADA & CHAT",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCallActive) CoachTealDark else CoachIndigo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Un guía, mentor y amigo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoachTealDark
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            stopListeningMicrophone()
                            stopCoachVoice()
                            onBack()
                        },
                        modifier = Modifier.testTag("coach_aiso_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = TextDeepNavy
                        )
                    }
                },
                actions = {
                    if (isCoachSpeaking) {
                        IconButton(
                            onClick = { stopCoachVoice() },
                            modifier = Modifier.testTag("coach_aiso_mute_tts_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Silenciar voz",
                                tint = Color(0xFFDC2626)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            viewModel.toggleBreathingWidget()
                        },
                        modifier = Modifier.testTag("coach_aiso_breathing_toggle_button")
                    ) {
                        Icon(
                            Icons.Default.Air,
                            contentDescription = "Respiración y calma en llamada",
                            tint = CoachTeal
                        )
                    }
                    IconButton(
                        onClick = {
                            stopListeningMicrophone()
                            stopCoachVoice()
                            viewModel.resetConversation()
                        },
                        modifier = Modifier.testTag("coach_aiso_reset_button")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Reiniciar sesión",
                            tint = TextSlate
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CardWhite,
                    titleContentColor = TextDeepNavy
                )
            )
        },
        bottomBar = {
            CoachBottomInputBar(
                textInput = textInput,
                onTextInputChange = viewModel::updateTextInput,
                isMicListening = isMicListening,
                isThinking = isThinking,
                onToggleMic = { toggleMicPushToTalk() },
                onSendText = {
                    focusManager.clearFocus()
                    if (textInput.isNotBlank()) {
                        viewModel.sendUserTurn(
                            rawUserText = textInput,
                            onAiReplyReady = { aiReply ->
                                if (isCallActive) {
                                    speakCoachMessage(aiReply, "coach_call_turn")
                                }
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(BgSereneWhite)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Selector de Modo: Adaptativo, Solo Escucha, Psicólogo, Coach
            item {
                CoachModeSelectorCard(
                    selectedMode = selectedMode,
                    onSelectMode = { mode ->
                        viewModel.selectSupportMode(mode)
                    }
                )
            }

            // 2. Núcleo de la Llamada en Vivo con Coach AISO
            item {
                CoachLiveCallHeroCard(
                    selectedMode = selectedMode,
                    isCallActive = isCallActive,
                    isCoachSpeaking = isCoachSpeaking,
                    isMicListening = isMicListening,
                    isThinking = isThinking,
                    handsFreeEnabled = handsFreeEnabled,
                    livePartialTranscript = livePartialTranscript,
                    callDurationSeconds = callDurationSeconds,
                    onToggleCall = { toggleCallStartOrEnd() },
                    onToggleMic = { toggleMicPushToTalk() },
                    onToggleHandsFree = { viewModel.toggleHandsFree() },
                    onOpenBreathing = { viewModel.toggleBreathingWidget(true) },
                    onGenerateReflection = { viewModel.generateSessionReflectionNote() }
                )
            }

            // 3. Widget de Respiración y Calma en Llamada (Desplegable)
            item {
                AnimatedVisibility(visible = isBreathingWidgetOpen) {
                    InCallBreathingCalmCard(
                        onSpeakGuide = { guideText ->
                            speakCoachMessage(guideText, "coach_breathing_guide")
                        },
                        onClose = { viewModel.toggleBreathingWidget(false) }
                    )
                }
            }

            // 4. Intenciones rápidas para expresar cómo te sientes hoy con 1 toque
            item {
                CoachQuickIntentRow(
                    chips = viewModel.quickIntentChips,
                    enabled = !isThinking,
                    onSelectChip = { chipText ->
                        viewModel.sendUserTurn(
                            rawUserText = chipText,
                            onAiReplyReady = { aiReply ->
                                speakCoachMessage(aiReply, "coach_call_turn")
                            }
                        )
                    }
                )
            }

            // 5. Historial de la conversación en vivo (Voz + Texto)
            items(
                items = messages,
                key = { it.id }
            ) { message ->
                CoachMessageBubble(
                    message = message,
                    onSpeakMessage = {
                        speakCoachMessage(message.text, "coach_manual_read")
                    }
                )
            }

            // Respuesta en streaming en tiempo real
            if (isThinking || streamingReply.isNotBlank()) {
                item {
                    CoachStreamingBubble(
                        partialText = streamingReply
                    )
                }
            }

            // 6. Nota de Reflexión y Claridad Emocional al finalizar o solicitar resumen
            if (reflectionNote != null) {
                item {
                    CoachReflectionNoteCard(
                        note = reflectionNote!!,
                        isRefreshing = isGeneratingReflection,
                        onSpeakNote = { note ->
                            val full = "${note.sessionTitle}. ${note.validatedEmotion} ${note.keyReflection} ${note.compassionateMessage} ${note.optionalGentleStep}"
                            speakCoachMessage(full, "coach_reflection_read")
                        },
                        onCopyNote = { note ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val content = buildString {
                                appendLine("🧭 ${note.sessionTitle} — Coach AISO")
                                appendLine()
                                appendLine("🤍 Validación Emocional: ${note.validatedEmotion}")
                                appendLine("💡 Lo que descubriste hoy: ${note.keyReflection}")
                                appendLine("🌱 Mensaje de tu Coach y Amigo: ${note.compassionateMessage}")
                                appendLine("✨ Paso de bienestar: ${note.optionalGentleStep}")
                            }
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Reflexión Coach AISO", content))
                            Toast.makeText(context, "Nota de reflexión copiada al portapapeles", Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = { viewModel.dismissReflectionNote() }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CoachModeSelectorCard(
    selectedMode: CoachSupportMode,
    onSelectMode: (CoachSupportMode) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BorderSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "¿CÓMO QUIERES QUE TE ACOMPAÑE COACH AISO HOY?",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CoachTealDark
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CoachTealSoft
                ) {
                    Text(
                        text = selectedMode.badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoachTealDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CoachSupportMode.entries) { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) CoachTeal else BgSereneWhite,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) CoachTeal else BorderSoft
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectMode(mode) }
                            .testTag("coach_aiso_mode_${mode.name}")
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) Color.White else TextDeepNavy,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = selectedMode.description,
                fontSize = 12.sp,
                color = TextSlate,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun CoachLiveCallHeroCard(
    selectedMode: CoachSupportMode,
    isCallActive: Boolean,
    isCoachSpeaking: Boolean,
    isMicListening: Boolean,
    isThinking: Boolean,
    handsFreeEnabled: Boolean,
    livePartialTranscript: String,
    callDurationSeconds: Int,
    onToggleCall: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onOpenBreathing: () -> Unit,
    onGenerateReflection: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "coach_call_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isCoachSpeaking || isMicListening) 1.16f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val statusText = when {
        isMicListening -> "Te estoy escuchando con atención... Habla con libertad"
        isThinking -> "Comprendiendo lo que sientes..."
        isCoachSpeaking -> "Coach AISO te está hablando..."
        isCallActive -> "Llamada activa (${formatCallSeconds(callDurationSeconds)}) · Toca el micrófono para hablar"
        else -> "Inicia la llamada de voz o escribe abajo cuando quieras hablar"
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                isMicListening -> Color(0xFF10B981)
                isCoachSpeaking -> CoachTeal
                isCallActive -> CoachTealBorder
                else -> BorderSoft
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Avatar animado de llamada con Coach AISO
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(110.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(102.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(
                            if (isMicListening) Color(0xFFD1FAE5)
                            else if (isCoachSpeaking) CoachTealSoft
                            else CoachIndigoSoft
                        )
                )
                Surface(
                    shape = CircleShape,
                    color = when {
                        isMicListening -> Color(0xFF059669)
                        isCoachSpeaking -> CoachTeal
                        isCallActive -> CoachTealDark
                        else -> CoachIndigo
                    },
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isMicListening -> Icons.Default.Hearing
                                isCoachSpeaking -> Icons.AutoMirrored.Filled.VolumeUp
                                selectedMode == CoachSupportMode.PSYCHOLOGIST -> Icons.Default.Psychology
                                selectedMode == CoachSupportMode.ACTIVE_LISTENING -> Icons.Default.Favorite
                                else -> Icons.Default.SelfImprovement
                            },
                            contentDescription = "Avatar Coach AISO",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Coach AISO · Un guía, mentor y amigo",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = TextDeepNavy,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = statusText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    isMicListening -> Color(0xFF059669)
                    isCoachSpeaking -> CoachTealDark
                    else -> TextSlate
                },
                textAlign = TextAlign.Center
            )

            if (livePartialTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CoachTealSoft,
                    border = BorderStroke(1.dp, CoachTealBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🎙️ “$livePartialTranscript...”",
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        color = CoachTealDark,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Controles principales de la llamada en vivo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onToggleCall,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCallActive) Color(0xFFDC2626) else CoachTeal,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("coach_aiso_call_button")
                ) {
                    Icon(
                        if (isCallActive) Icons.Default.CallEnd else Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCallActive) "Finalizar Llamada" else "Iniciar Llamada",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }

                FilledTonalButton(
                    onClick = onToggleMic,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isMicListening) Color(0xFF059669) else CoachIndigoSoft,
                        contentColor = if (isMicListening) Color.White else CoachIndigo
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("coach_aiso_talk_now_button")
                ) {
                    Icon(
                        if (isMicListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isMicListening) "Te escucho..." else "Hablar Ahora",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Barra de herramientas de bienestar en llamada: Manos libres, Respirar juntos, Nota de reflexión
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (handsFreeEnabled) CoachTealSoft else BgSereneWhite,
                    border = BorderStroke(1.dp, if (handsFreeEnabled) CoachTeal else BorderSoft),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleHandsFree() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Hearing,
                            contentDescription = null,
                            tint = if (handsFreeEnabled) CoachTealDark else TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (handsFreeEnabled) "Manos Libres: ON" else "Manos Libres: OFF",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (handsFreeEnabled) CoachTealDark else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CoachIndigoSoft,
                    border = BorderStroke(1.dp, CoachIndigoBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenBreathing() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Air,
                            contentDescription = null,
                            tint = CoachIndigo,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Respirar Juntos",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoachIndigo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CoachWarmAmberSoft,
                    border = BorderStroke(1.dp, CoachWarmAmberBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onGenerateReflection() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Spa,
                            contentDescription = null,
                            tint = CoachWarmAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Nota Reflexión",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Widget interactivo de respiración y calma 4x4 dentro de la llamada con Coach AISO.
 */
@Composable
private fun InCallBreathingCalmCard(
    onSpeakGuide: (String) -> Unit,
    onClose: () -> Unit
) {
    var isRunning by remember { mutableStateOf(true) }
    var phaseIndex by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(4) }

    val phases = listOf(
        "Inhala profundo por la nariz..." to Color(0xFF0284C7),
        "Sostén el aire en calma..." to Color(0xFF0D9488),
        "Exhala suave soltando la tensión..." to Color(0xFF4F46E5),
        "Descansa en serenidad..." to Color(0xFF059669)
    )

    LaunchedEffect(isRunning) {
        if (isRunning) {
            onSpeakGuide("Vamos a respirar juntos un momento para traer calma a tu cuerpo. Inhala profundo por la nariz en cuatro, sostén el aire, y exhala soltando toda la tensión.")
            while (isRunning) {
                delay(1000L)
                if (secondsLeft > 1) {
                    secondsLeft -= 1
                } else {
                    phaseIndex = (phaseIndex + 1) % phases.size
                    secondsLeft = 4
                }
            }
        }
    }

    val (currentPhaseLabel, phaseColor) = phases[phaseIndex]

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        border = BorderStroke(1.5.dp, CoachTealBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Air, contentDescription = null, tint = CoachTeal)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PAUSA DE RESPIRACIÓN Y CALMA EN LLAMADA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CoachTealDark
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar respiración", tint = TextMuted)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = CircleShape,
                color = phaseColor.copy(alpha = 0.12f),
                border = BorderStroke(2.dp, phaseColor),
                modifier = Modifier.size(96.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${secondsLeft}s",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = phaseColor
                    )
                    Text(
                        text = "Caja 4x4",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextSlate
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = currentPhaseLabel,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextDeepNavy,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "La respiración diafragmática activa tu sistema nervioso parasimpático y devuelve claridad a tu mente.",
                fontSize = 12.sp,
                color = TextSlate,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CoachQuickIntentRow(
    chips: List<String>,
    enabled: Boolean,
    onSelectChip: (String) -> Unit
) {
    Column {
        Text(
            text = "Toca una frase si quieres empezar por aquí:",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chips) { chip ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CardWhite,
                    border = BorderStroke(1.dp, CoachTealBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = enabled) { onSelectChip(chip) }
                ) {
                    Text(
                        text = chip,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachTealDark,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachMessageBubble(
    message: CoachCallMessage,
    onSpeakMessage: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) CoachTealDark else CardWhite,
            border = if (message.isUser) null else BorderStroke(1.dp, BorderSoft),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 325.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (message.isUser) "Tú · ${message.timestamp}" else "Coach AISO · ${message.modeBadge}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (message.isUser) Color(0xFFCCFBF1) else CoachTealDark
                    )
                    if (!message.isUser) {
                        IconButton(
                            onClick = onSpeakMessage,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar respuesta de Coach AISO",
                                tint = CoachTeal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    color = if (message.isUser) Color.White else TextDeepNavy,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun CoachStreamingBubble(
    partialText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, CoachTealBorder),
            modifier = Modifier.widthIn(max = 325.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = CoachTeal
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Coach AISO te está respondiendo...",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CoachTealDark
                    )
                }
                if (partialText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = partialText,
                        fontSize = 14.sp,
                        color = TextDeepNavy,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachReflectionNoteCard(
    note: CoachReflectionNote,
    isRefreshing: Boolean,
    onSpeakNote: (CoachReflectionNote) -> Unit,
    onCopyNote: (CoachReflectionNote) -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.5.dp, CoachWarmAmberBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CoachWarmAmberSoft,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = CoachWarmAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NOTA DE REFLEXIÓN Y CLARIDAD EMOCIONAL",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF92400E)
                        )
                        Text(
                            text = note.sessionTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextDeepNavy
                        )
                    }
                }
                Row {
                    IconButton(onClick = { onSpeakNote(note) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar reflexión",
                            tint = CoachTeal
                        )
                    }
                    IconButton(onClick = { onCopyNote(note) }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Copiar reflexión",
                            tint = TextSlate
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cerrar nota",
                            tint = TextMuted
                        )
                    }
                }
            }

            if (isRefreshing) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Personalizando nota con lo que conversaste...",
                    fontSize = 11.sp,
                    color = CoachTealDark,
                    fontStyle = FontStyle.Italic
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderSoft)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "🤍 Validación Emocional",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CoachTealDark
            )
            Text(
                text = note.validatedEmotion,
                fontSize = 13.sp,
                color = TextDeepNavy,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "💡 Claridad y Descubrimiento Interior",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CoachIndigo
            )
            Text(
                text = note.keyReflection,
                fontSize = 13.sp,
                color = TextDeepNavy,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CoachTealSoft,
                border = BorderStroke(1.dp, CoachTealBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🌱 Mensaje de tu Guía, Mentor y Amigo:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CoachTealDark
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = note.compassionateMessage,
                        fontSize = 13.sp,
                        color = TextDeepNavy,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "✨ Pequeño paso para hoy: ${note.optionalGentleStep}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoachTealDark
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachBottomInputBar(
    textInput: String,
    onTextInputChange: (String) -> Unit,
    isMicListening: Boolean,
    isThinking: Boolean,
    onToggleMic: () -> Unit,
    onSendText: () -> Unit
) {
    Surface(
        color = CardWhite,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, BorderSoft),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onToggleMic,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isMicListening) Color(0xFF059669) else CoachTealSoft,
                    contentColor = if (isMicListening) Color.White else CoachTealDark
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("coach_aiso_bottom_mic_button")
            ) {
                Icon(
                    if (isMicListening) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Hablar por micrófono con Coach AISO"
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedTextField(
                value = textInput,
                onValueChange = onTextInputChange,
                placeholder = {
                    Text(
                        "Cuéntale a Coach AISO cómo te sientes o pide un consejo...",
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSendText() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextDeepNavy,
                    unfocusedTextColor = TextDeepNavy,
                    focusedContainerColor = BgSereneWhite,
                    unfocusedContainerColor = BgSereneWhite,
                    focusedBorderColor = CoachTeal,
                    unfocusedBorderColor = BorderSoft
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("coach_aiso_text_input")
            )

            Spacer(modifier = Modifier.width(8.dp))

            FilledIconButton(
                onClick = onSendText,
                enabled = textInput.isNotBlank() && !isThinking,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = CoachTeal,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("coach_aiso_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar mensaje a Coach AISO")
            }
        }
    }
}

private fun formatCallSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}
