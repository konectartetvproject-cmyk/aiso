package com.example.ui.screens.learn

import android.Manifest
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.AisoCopilotViewModel
import com.example.viewmodel.CopilotInteractiveLessonCard
import com.example.viewmodel.CopilotLessonPillar
import com.example.viewmodel.CopilotMiniExercise
import com.example.viewmodel.LiveCallPhase
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AisoCopilotScreen(
    onBack: () -> Unit,
    onNavigateToFeature: (String) -> Unit,
    viewModel: AisoCopilotViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val callPhase by viewModel.callPhase.collectAsState()
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val speakerEnabled by viewModel.speakerEnabled.collectAsState()
    val currentAisoSubtitle by viewModel.currentAisoSubtitle.collectAsState()
    val currentUserTranscript by viewModel.currentUserTranscript.collectAsState()
    val suggestedLesson by viewModel.suggestedLesson.collectAsState()
    val activeInCallLesson by viewModel.activeInCallLesson.collectAsState()
    val selectedExerciseOption by viewModel.selectedExerciseOption.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingExtraQuiz by viewModel.isGeneratingExtraQuiz.collectAsState()
    val followUpSuggestions by viewModel.followUpSuggestions.collectAsState()

    var callDurationSeconds by remember { mutableIntStateOf(0) }
    var isListeningMic by remember { mutableStateOf(false) }
    var rmsVoiceLevel by remember { mutableFloatStateOf(0f) }
    var showSilentKeyboard by remember { mutableStateOf(false) }
    var manualInputText by remember { mutableStateOf("") }
    var hasGreetedInCall by remember { mutableStateOf(false) }

    // Temporizador de llamada en vivo (00:00)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            callDurationSeconds += 1
        }
    }

    val formattedCallTime = remember(callDurationSeconds) {
        val mins = callDurationSeconds / 60
        val secs = callDurationSeconds % 60
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    // Función para iniciar escucha automática de micrófono en la llamada
    val startVoiceListeningRef = rememberUpdatedState<() -> Unit> {}

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
    }

    fun speakInCall(text: String, autoListenAfter: Boolean = true) {
        val engine = tts
        if (!speakerEnabled || engine == null || !isTtsReady) {
            if (autoListenAfter && handsFreeEnabled) {
                mainHandler.postDelayed({
                    startVoiceListeningRef.value.invoke()
                }, 350L)
            } else {
                viewModel.setCallPhase(if (handsFreeEnabled) LiveCallPhase.USER_LISTENING else LiveCallPhase.MIC_PAUSED)
            }
            return
        }

        try {
            speechRecognizer?.cancel()
            isListeningMic = false
        } catch (_: Exception) {}

        viewModel.setCallPhase(LiveCallPhase.AISO_SPEAKING)
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(1.03f)
        val clean = text
            .replace("**", "")
            .replace("•", "")
            .replace("🎓", "")
            .replace("💡", "")
            .replace("«", "")
            .replace("»", "")
            .trim()

        val utteranceId = if (autoListenAfter) {
            "aiso_live_call_autolisten_${System.currentTimeMillis()}"
        } else {
            "aiso_live_call_manual_${System.currentTimeMillis()}"
        }
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun startVoiceRecognition() {
        val recognizer = speechRecognizer ?: return
        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPerm || isLoading) return

        stopSpeaking()

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningMic = true
                viewModel.setCallPhase(LiveCallPhase.USER_LISTENING)
            }

            override fun onBeginningOfSpeech() {
                isListeningMic = true
                viewModel.setCallPhase(LiveCallPhase.USER_LISTENING)
            }

            override fun onRmsChanged(rmsdB: Float) {
                rmsVoiceLevel = rmsdB.coerceIn(0f, 12f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningMic = false
                rmsVoiceLevel = 0f
            }

            override fun onError(error: Int) {
                isListeningMic = false
                rmsVoiceLevel = 0f
                // En llamada manos libres continua, si hubo silencio momentáneo reintentamos suavemente
                if (handsFreeEnabled && !isLoading && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                    mainHandler.postDelayed({
                        if (handsFreeEnabled && !isLoading && viewModel.callPhase.value != LiveCallPhase.AISO_SPEAKING) {
                            startVoiceListeningRef.value.invoke()
                        }
                    }, 900L)
                } else if (!handsFreeEnabled) {
                    viewModel.setCallPhase(LiveCallPhase.MIC_PAUSED)
                }
            }

            override fun onResults(results: Bundle?) {
                isListeningMic = false
                rmsVoiceLevel = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.processUserVoiceOrTextTurn(spoken) { aisoReplyToSpeak ->
                        speakInCall(aisoReplyToSpeak, autoListenAfter = true)
                    }
                } else if (handsFreeEnabled && !isLoading) {
                    mainHandler.postDelayed({
                        startVoiceListeningRef.value.invoke()
                    }, 700L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!partial.isNullOrBlank()) {
                    viewModel.updatePartialUserTranscript(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        try {
            isListeningMic = true
            viewModel.setCallPhase(LiveCallPhase.USER_LISTENING)
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListeningMic = false
        }
    }

    // Actualizar referencia segura para callbacks de TTS y reintentos manos libres
    LaunchedEffect(isTtsReady, handsFreeEnabled, isLoading) {
        // startVoiceListeningRef siempre apunta a startVoiceRecognition actual
    }
    SideEffect {
        // Mantener referencia actualizada
    }
    val currentStartVoiceLambda: () -> Unit = { startVoiceRecognition() }
    val updatedStartVoice by rememberUpdatedState(currentStartVoiceLambda)

    // Inicializar TextToSpeech con UtteranceProgressListener para turnos automáticos de llamada en vivo
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            viewModel.setCallPhase(LiveCallPhase.AISO_SPEAKING)
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            val shouldAutoListen = utteranceId?.startsWith("aiso_live_call_autolisten_") == true
                            if (shouldAutoListen && viewModel.handsFreeEnabled.value && !viewModel.isLoading.value) {
                                viewModel.setCallPhase(LiveCallPhase.USER_LISTENING)
                                mainHandler.postDelayed({
                                    if (viewModel.handsFreeEnabled.value && !viewModel.isLoading.value) {
                                        updatedStartVoice()
                                    }
                                }, 350L)
                            } else {
                                viewModel.setCallPhase(
                                    if (viewModel.handsFreeEnabled.value) LiveCallPhase.USER_LISTENING else LiveCallPhase.MIC_PAUSED
                                )
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (viewModel.handsFreeEnabled.value && !viewModel.isLoading.value) {
                                updatedStartVoice()
                            }
                        }
                    }
                })
                isTtsReady = true
            }
        }
        tts = engine

        val recognizer = if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
        speechRecognizer = recognizer

        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {}
            engine?.stop()
            engine?.shutdown()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (!hasGreetedInCall && isTtsReady) {
                hasGreetedInCall = true
                speakInCall(currentAisoSubtitle, autoListenAfter = true)
            } else {
                startVoiceRecognition()
            }
        } else {
            Toast.makeText(
                context,
                "Activa el micrófono para conversar por voz en la llamada con AISO IA.",
                Toast.LENGTH_SHORT
            ).show()
            viewModel.setCallPhase(LiveCallPhase.MIC_PAUSED)
        }
    }

    // Al entrar a Llamada a AISO IA, verificar permiso de micrófono y saludar en vivo
    LaunchedEffect(isTtsReady) {
        if (isTtsReady && !hasGreetedInCall) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                hasGreetedInCall = true
                speakInCall(currentAisoSubtitle, autoListenAfter = true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun handleOrbOrTalkButtonClick() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        if (callPhase == LiveCallPhase.AISO_SPEAKING) {
            // Si AISO IA está hablando y el usuario toca el orbe, la interrumpe y pasa a escucharle al instante
            stopSpeaking()
            startVoiceRecognition()
        } else if (isListeningMic) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {}
            isListeningMic = false
        } else {
            startVoiceRecognition()
        }
    }

    Scaffold(
        containerColor = Color(0xFF070B19),
        topBar = {
            LiveCallTopHeader(
                formattedCallTime = formattedCallTime,
                callPhase = callPhase,
                handsFreeEnabled = handsFreeEnabled,
                speakerEnabled = speakerEnabled,
                onToggleSpeaker = {
                    val active = viewModel.toggleSpeakerMode()
                    if (!active) stopSpeaking()
                },
                onEndCall = {
                    stopSpeaking()
                    try {
                        speechRecognizer?.cancel()
                    } catch (_: Exception) {}
                    onBack()
                }
            )
        },
        bottomBar = {
            LiveCallBottomControlDock(
                callPhase = callPhase,
                handsFreeEnabled = handsFreeEnabled,
                isListeningMic = isListeningMic,
                hasSuggestedOrActiveLesson = suggestedLesson != null || activeInCallLesson != null,
                isLessonPanelOpen = activeInCallLesson != null,
                showSilentKeyboard = showSilentKeyboard,
                manualInputText = manualInputText,
                onManualInputChange = { manualInputText = it },
                onSendManualInput = {
                    if (manualInputText.isNotBlank() && !isLoading) {
                        val toSend = manualInputText
                        manualInputText = ""
                        focusManager.clearFocus()
                        stopSpeaking()
                        viewModel.processUserVoiceOrTextTurn(toSend) { reply ->
                            speakInCall(reply, autoListenAfter = true)
                        }
                    }
                },
                onToggleHandsFree = {
                    val enabled = viewModel.toggleHandsFreeMode()
                    if (enabled) {
                        startVoiceRecognition()
                    } else {
                        try {
                            speechRecognizer?.cancel()
                        } catch (_: Exception) {}
                        isListeningMic = false
                    }
                },
                onPrimaryTalkOrInterruptClick = { handleOrbOrTalkButtonClick() },
                onToggleLessonPanel = {
                    if (activeInCallLesson != null) {
                        viewModel.minimizeActiveLessonToBanner()
                    } else if (suggestedLesson != null) {
                        stopSpeaking()
                        viewModel.confirmAndOpenSuggestedLesson { narration ->
                            speakInCall(narration, autoListenAfter = true)
                        }
                    } else {
                        // Si aún no hay lección, pedirle a AISO IA que cree una del tema actual
                        stopSpeaking()
                        viewModel.processUserVoiceOrTextTurn(
                            userInput = "Créame una lección interactiva en pantalla con un ejercicio práctico ahora",
                            forceOpenLessonImmediately = true
                        ) { narration ->
                            speakInCall(narration, autoListenAfter = true)
                        }
                    }
                },
                onToggleKeyboard = { showSilentKeyboard = !showSilentKeyboard },
                onHangUp = {
                    stopSpeaking()
                    try {
                        speechRecognizer?.cancel()
                    } catch (_: Exception) {}
                    onBack()
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF070B19),
                            Color(0xFF111827),
                            Color(0xFF1E1B4B)
                        )
                    )
                )
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. ORBE DE VOZ EN VIVO (Compacto cuando la lección está abierta en pantalla, amplio durante la charla)
            LiveVoiceOrbSection(
                callPhase = callPhase,
                isListeningMic = isListeningMic,
                rmsVoiceLevel = rmsVoiceLevel,
                isCompactMode = activeInCallLesson != null,
                currentAisoSubtitle = currentAisoSubtitle,
                currentUserTranscript = currentUserTranscript,
                onOrbClick = { handleOrbOrTalkButtonClick() }
            )

            // 2. BANNER DE SUGERENCIA DE LECCIÓN EN VIVO (Cuando AISO IA sugiere crear/mostrar la lección)
            AnimatedVisibility(visible = suggestedLesson != null && activeInCallLesson == null) {
                suggestedLesson?.let { pendingLesson ->
                    SuggestedLessonCallBanner(
                        lesson = pendingLesson,
                        onConfirmOpenLesson = {
                            stopSpeaking()
                            viewModel.confirmAndOpenSuggestedLesson { narration ->
                                speakInCall(narration, autoListenAfter = true)
                            }
                        }
                    )
                }
            }

            // 3. PANEL DE LECCIÓN PERSONALIZADA + EJERCICIO EN VIVO (Se ejecuta SIN salir de la llamada)
            AnimatedVisibility(visible = activeInCallLesson != null) {
                activeInCallLesson?.let { liveLesson ->
                    InCallInteractiveLessonOverlay(
                        lesson = liveLesson,
                        selectedOptionIndex = selectedExerciseOption,
                        isGeneratingExtraQuiz = isGeneratingExtraQuiz,
                        onSelectExerciseOption = { optionIdx ->
                            stopSpeaking()
                            viewModel.selectLiveExerciseOption(optionIdx) { spokenFeedback ->
                                speakInCall(spokenFeedback, autoListenAfter = true)
                            }
                        },
                        onRequestAnotherExercise = {
                            stopSpeaking()
                            viewModel.generateAnotherLiveExercise { narration ->
                                speakInCall(narration, autoListenAfter = true)
                            }
                        },
                        onSpeakLessonSection = { textToSpeak ->
                            speakInCall(textToSpeak, autoListenAfter = true)
                        },
                        onOpenFullAppFeature = { route ->
                            stopSpeaking()
                            try {
                                speechRecognizer?.cancel()
                            } catch (_: Exception) {}
                            onNavigateToFeature(route)
                        },
                        onMinimizeToCallOrb = {
                            viewModel.minimizeActiveLessonToBanner()
                        }
                    )
                }
            }

            // 4. SUGERENCIAS DE VOZ RÁPIDAS EN LA LLAMADA
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (activeInCallLesson != null) {
                        "🎙️ Sigues en llamada: di «Opción A, B, C o D», «Otro ejercicio» o toca para decir:"
                    } else if (suggestedLesson != null) {
                        "🎙️ Di «Sí, ábrela» con tu voz o elige otro tema en la llamada:"
                    } else {
                        "🎙️ Habla libremente o toca una idea para pedírsela a AISO IA en la llamada:"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF94A3B8)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(followUpSuggestions) { phrase ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isLoading) {
                                    stopSpeaking()
                                    viewModel.processUserVoiceOrTextTurn(phrase) { reply ->
                                        speakInCall(reply, autoListenAfter = true)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "«$phrase»",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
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
private fun LiveCallTopHeader(
    formattedCallTime: String,
    callPhase: LiveCallPhase,
    handsFreeEnabled: Boolean,
    speakerEnabled: Boolean,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit
) {
    val statusColor = when (callPhase) {
        LiveCallPhase.AISO_SPEAKING -> Color(0xFFFDE047)
        LiveCallPhase.USER_LISTENING -> Color(0xFF10B981)
        LiveCallPhase.AISO_THINKING -> Color(0xFF38BDF8)
        LiveCallPhase.MIC_PAUSED -> Color(0xFF94A3B8)
    }

    val statusLabel = when (callPhase) {
        LiveCallPhase.AISO_SPEAKING -> "AISO IA hablando..."
        LiveCallPhase.USER_LISTENING -> if (handsFreeEnabled) "Escuchándote (Manos libres)" else "Escuchándote..."
        LiveCallPhase.AISO_THINKING -> "AISO IA preparando respuesta..."
        LiveCallPhase.MIC_PAUSED -> "Micrófono en pausa"
    }

    Surface(
        color = Color(0xFF070B19).copy(alpha = 0.95f),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Indicador luminoso de llamada activa
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Habla con AISO IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = formattedCallTime,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFDE047),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = statusLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .testTag("live_call_speaker_toggle")
                ) {
                    Icon(
                        imageVector = if (speakerEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Altavoz de llamada",
                        tint = if (speakerEnabled) Color(0xFFFDE047) else Color(0xFF94A3B8),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444).copy(alpha = 0.2f))
                        .testTag("live_call_top_end_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Finalizar llamada",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceOrbSection(
    callPhase: LiveCallPhase,
    isListeningMic: Boolean,
    rmsVoiceLevel: Float,
    isCompactMode: Boolean,
    currentAisoSubtitle: String,
    currentUserTranscript: String,
    onOrbClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_orb_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = when (callPhase) {
            LiveCallPhase.AISO_SPEAKING -> 1.18f
            LiveCallPhase.USER_LISTENING -> 1.14f
            LiveCallPhase.AISO_THINKING -> 1.10f
            LiveCallPhase.MIC_PAUSED -> 1.0f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (callPhase == LiveCallPhase.AISO_SPEAKING) 750 else 1100,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    val outerGlowColors = when (callPhase) {
        LiveCallPhase.AISO_SPEAKING -> listOf(Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFF6366F1))
        LiveCallPhase.USER_LISTENING -> listOf(Color(0xFF10B981), Color(0xFF34D399), Color(0xFF0EA5E9))
        LiveCallPhase.AISO_THINKING -> listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFC084FC))
        LiveCallPhase.MIC_PAUSED -> listOf(Color(0xFF475569), Color(0xFF334155))
    }

    val orbBaseSize = if (isCompactMode) 88.dp else 164.dp
    val dynamicBoost = if (isListeningMic) (rmsVoiceLevel / 45f) else 0f

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(vertical = if (isCompactMode) 2.dp else 10.dp)
                .clickable { onOrbClick() }
                .testTag("live_call_voice_orb")
        ) {
            // Halo exterior pulsante
            Box(
                modifier = Modifier
                    .size(orbBaseSize * 1.32f)
                    .scale(pulseScale + dynamicBoost)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                outerGlowColors.first().copy(alpha = 0.34f),
                                outerGlowColors.last().copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Segundo anillo reactivo
            Box(
                modifier = Modifier
                    .size(orbBaseSize * 1.12f)
                    .scale((pulseScale * 0.98f) + (dynamicBoost * 0.6f))
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = outerGlowColors.map { it.copy(alpha = 0.45f) }
                        )
                    )
            )

            // Núcleo del orbe de llamada en vivo
            Surface(
                shape = CircleShape,
                shadowElevation = 12.dp,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.45f)),
                modifier = Modifier.size(orbBaseSize)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(outerGlowColors)
                        )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (callPhase) {
                                LiveCallPhase.AISO_SPEAKING -> Icons.Default.GraphicEq
                                LiveCallPhase.USER_LISTENING -> Icons.Default.Mic
                                LiveCallPhase.AISO_THINKING -> Icons.Default.AutoAwesome
                                LiveCallPhase.MIC_PAUSED -> Icons.Default.MicOff
                            },
                            contentDescription = "Orbe de llamada a AISO IA",
                            tint = Color(0xFF070B19),
                            modifier = Modifier.size(if (isCompactMode) 34.dp else 54.dp)
                        )
                        if (!isCompactMode) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when (callPhase) {
                                    LiveCallPhase.AISO_SPEAKING -> "HABLANDO"
                                    LiveCallPhase.USER_LISTENING -> "TE ESCUCHO"
                                    LiveCallPhase.AISO_THINKING -> "PENSANDO"
                                    LiveCallPhase.MIC_PAUSED -> "TOCA PARA HABLAR"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF070B19)
                            )
                        }
                    }
                }
            }
        }

        // Subtítulos en vivo de la llamada (Lo que dice AISO IA y lo que dices tú)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (currentUserTranscript.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Tú: «$currentUserTranscript»",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFA7F3D0),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = currentAisoSubtitle,
                    fontSize = if (isCompactMode) 13.5.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    lineHeight = if (isCompactMode) 19.sp else 22.sp,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun SuggestedLessonCallBanner(
    lesson: CopilotInteractiveLessonCard,
    onConfirmOpenLesson: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1E1B4B)
        ),
        border = BorderStroke(1.5.dp, Color(0xFFFDE047)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFFDE047)
                ) {
                    Text(
                        text = "🎓 LECCIÓN SUGERIDA EN LA LLAMADA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF070B19),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Di «Sí» o toca abajo",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF34D399)
                )
            }

            Text(
                text = lesson.lessonTitle,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                lineHeight = 21.sp
            )

            Text(
                text = "Incluye 3 claves explicadas por AISO IA y un ejercicio práctico en vivo sin colgar la llamada.",
                fontSize = 12.5.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 17.sp
            )

            Button(
                onClick = onConfirmOpenLesson,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFDE047),
                    contentColor = Color(0xFF070B19)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("confirm_open_live_lesson_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayLesson,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Abrir Lección y Ejercicio en la Llamada",
                    fontWeight = FontWeight.Black,
                    fontSize = 13.5.sp
                )
            }
        }
    }
}

@Composable
private fun InCallInteractiveLessonOverlay(
    lesson: CopilotInteractiveLessonCard,
    selectedOptionIndex: Int?,
    isGeneratingExtraQuiz: Boolean,
    onSelectExerciseOption: (Int) -> Unit,
    onRequestAnotherExercise: () -> Unit,
    onSpeakLessonSection: (String) -> Unit,
    onOpenFullAppFeature: (String) -> Unit,
    onMinimizeToCallOrb: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Cabecera de la lección activa dentro de la llamada
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF1D4ED8))
                        )
                    )
                    .padding(15.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF10B981)
                        ) {
                            Text(
                                text = "📞 EN LLAMADA • ${lesson.categoryBadge}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF070B19),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    val fullScript = buildString {
                                        append("${lesson.lessonTitle}. ${lesson.spokenExplanation} ")
                                        lesson.pillars.forEachIndexed { index, p ->
                                            append("Clave ${index + 1}: ${p.title}. ${p.explanation}. ")
                                        }
                                        append("Ejercicio en vivo: ${lesson.miniExercise.question}")
                                    }
                                    onSpeakLessonSection(fullScript)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFFDE047),
                                    contentColor = Color(0xFF070B19)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Explicar", fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }

                            IconButton(
                                onClick = onMinimizeToCallOrb,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ExpandLess,
                                    contentDescription = "Minimizar lección",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = lesson.lessonTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        lineHeight = 22.sp
                    )
                }
            }

            Column(
                modifier = Modifier.padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "📚 CLAVES PRÁCTICAS EN VIVO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF38BDF8)
                )

                lesson.pillars.forEachIndexed { idx, pillar ->
                    InCallLessonPillarRow(
                        number = idx + 1,
                        pillar = pillar,
                        onSpeakPillar = {
                            onSpeakLessonSection("${pillar.title}. ${pillar.explanation}. Acción inmediata: ${pillar.practicalAction}")
                        }
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                // EJERCICIO EN VIVO DENTRO DE LA LLAMADA
                InCallLiveExerciseCard(
                    exercise = lesson.miniExercise,
                    selectedOptionIndex = selectedOptionIndex,
                    isGeneratingExtraQuiz = isGeneratingExtraQuiz,
                    onSelectOption = onSelectExerciseOption,
                    onRequestAnotherExercise = onRequestAnotherExercise
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                // ACCESO OPCIONAL A LA FUNCIÓN COMPLETA DE LA APP
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF064E3B).copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HERRAMIENTA CONECTADA",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF6EE7B7)
                            )
                            Text(
                                text = lesson.recommendedFeatureTitle,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onOpenFullAppFeature(lesson.recommendedRoute) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color(0xFF070B19)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Abrir función",
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InCallLessonPillarRow(
    number: Int,
    pillar: CopilotLessonPillar,
    onSpeakPillar: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF38BDF8),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$number",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF070B19)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = pillar.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                IconButton(
                    onClick = onSpeakPillar,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar clave",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = pillar.explanation,
                fontSize = 12.5.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 17.sp
            )

            Text(
                text = "⚡ Acción: ${pillar.practicalAction}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFDE047)
            )
        }
    }
}

@Composable
private fun InCallLiveExerciseCard(
    exercise: CopilotMiniExercise,
    selectedOptionIndex: Int?,
    isGeneratingExtraQuiz: Boolean,
    onSelectOption: (Int) -> Unit,
    onRequestAnotherExercise: () -> Unit
) {
    val isAnswered = selectedOptionIndex != null
    val isCorrect = selectedOptionIndex == exercise.correctIndex
    val letters = listOf("A", "B", "C", "D")

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E1B4B),
        border = BorderStroke(1.dp, Color(0xFF818CF8)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Quiz,
                        contentDescription = null,
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "EJERCICIO EN VIVO (TOCA O DILO POR VOZ)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFFDE047)
                    )
                }

                OutlinedButton(
                    onClick = onRequestAnotherExercise,
                    enabled = !isGeneratingExtraQuiz,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    if (isGeneratingExtraQuiz) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF38BDF8)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Otro Ejercicio",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            }

            Text(
                text = exercise.hint,
                fontSize = 11.5.sp,
                color = Color(0xFFA5B4FC)
            )

            Text(
                text = exercise.question,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                lineHeight = 19.sp
            )

            exercise.options.forEachIndexed { index, optionText ->
                val isSelected = selectedOptionIndex == index
                val isOptionCorrect = index == exercise.correctIndex
                val bgColor = when {
                    !isAnswered -> Color.White.copy(alpha = 0.08f)
                    isOptionCorrect -> Color(0xFF065F46)
                    isSelected && !isOptionCorrect -> Color(0xFF7F1D1D)
                    else -> Color.White.copy(alpha = 0.04f)
                }
                val borderColor = when {
                    !isAnswered -> Color.White.copy(alpha = 0.2f)
                    isOptionCorrect -> Color(0xFF10B981)
                    isSelected && !isOptionCorrect -> Color(0xFFEF4444)
                    else -> Color.White.copy(alpha = 0.1f)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.2.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectOption(index) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFDE047),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letters.getOrElse(index) { "${index + 1}" },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF070B19)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = optionText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (isAnswered) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCorrect) Color(0xFF064E3B) else Color(0xFF78350F),
                    border = BorderStroke(
                        1.dp,
                        if (isCorrect) Color(0xFF34D399) else Color(0xFFFBBF24)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isCorrect) {
                            "✅ ¡Correcto! ${exercise.explanation}"
                        } else {
                            "💡 ${exercise.explanation}"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCallBottomControlDock(
    callPhase: LiveCallPhase,
    handsFreeEnabled: Boolean,
    isListeningMic: Boolean,
    hasSuggestedOrActiveLesson: Boolean,
    isLessonPanelOpen: Boolean,
    showSilentKeyboard: Boolean,
    manualInputText: String,
    onManualInputChange: (String) -> Unit,
    onSendManualInput: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onPrimaryTalkOrInterruptClick: () -> Unit,
    onToggleLessonPanel: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onHangUp: () -> Unit
) {
    Surface(
        color = Color(0xFF0B1120),
        tonalElevation = 10.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(visible = showSilentKeyboard) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualInputText,
                        onValueChange = onManualInputChange,
                        placeholder = {
                            Text(
                                text = "Escribe a AISO IA sin cortar la llamada...",
                                fontSize = 12.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendManualInput() }),
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.07f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.07f),
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    FilledIconButton(
                        onClick = onSendManualInput,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFF38BDF8),
                            contentColor = Color(0xFF070B19)
                        ),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar en llamada"
                        )
                    }
                }
            }

            // Controles principales de la llamada en vivo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Modo Manos Libres continuo ON/OFF
                CallControlPillButton(
                    icon = if (handsFreeEnabled) Icons.Default.Autorenew else Icons.Default.MicOff,
                    label = if (handsFreeEnabled) "Manos Libres" else "En Pausa",
                    containerColor = if (handsFreeEnabled) Color(0xFF10B981).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                    contentColor = if (handsFreeEnabled) Color(0xFF34D399) else Color(0xFF94A3B8),
                    onClick = onToggleHandsFree,
                    testTag = "live_call_handsfree_btn"
                )

                // 2. Botón Lección en Llamada
                CallControlPillButton(
                    icon = Icons.Default.School,
                    label = when {
                        isLessonPanelOpen -> "Ocultar Lección"
                        hasSuggestedOrActiveLesson -> "Ver Lección"
                        else -> "Crear Lección"
                    },
                    containerColor = if (hasSuggestedOrActiveLesson) Color(0xFFFDE047).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    contentColor = if (hasSuggestedOrActiveLesson) Color(0xFFFDE047) else Color.White,
                    onClick = onToggleLessonPanel,
                    testTag = "live_call_lesson_btn"
                )

                // 3. Botón central de micrófono en vivo / interrumpir
                FloatingActionButton(
                    onClick = onPrimaryTalkOrInterruptClick,
                    shape = CircleShape,
                    containerColor = when {
                        isListeningMic -> Color(0xFF10B981)
                        callPhase == LiveCallPhase.AISO_SPEAKING -> Color(0xFFFDE047)
                        else -> Color(0xFF38BDF8)
                    },
                    contentColor = Color(0xFF070B19),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("live_call_center_mic_btn")
                ) {
                    Icon(
                        imageVector = if (callPhase == LiveCallPhase.AISO_SPEAKING) Icons.Default.RecordVoiceOver else Icons.Default.Mic,
                        contentDescription = "Hablar con AISO IA",
                        modifier = Modifier.size(26.dp)
                    )
                }

                // 4. Botón Teclado auxiliar
                CallControlPillButton(
                    icon = Icons.Default.Keyboard,
                    label = "Teclado",
                    containerColor = if (showSilentKeyboard) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    contentColor = if (showSilentKeyboard) Color(0xFF38BDF8) else Color(0xFFCBD5E1),
                    onClick = onToggleKeyboard,
                    testTag = "live_call_keyboard_btn"
                )

                // 5. Botón Colgar Llamada
                CallControlPillButton(
                    icon = Icons.Default.CallEnd,
                    label = "Colgar",
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White,
                    onClick = onHangUp,
                    testTag = "live_call_hangup_btn"
                )
            }
        }
    }
}

@Composable
private fun CallControlPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1
        )
    }
}
