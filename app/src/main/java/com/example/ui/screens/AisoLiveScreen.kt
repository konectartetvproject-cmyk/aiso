package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.AisoLiveViewModel
import com.example.viewmodel.defaultTeleprompterTemplates
import kotlinx.coroutines.delay

@Composable
private fun rememberFormattedTeleprompterText(rawText: String): AnnotatedString = remember(rawText) {
    buildAnnotatedString {
        val regex = Regex("\\[[^\\]]+\\]")
        var lastIndex = 0
        for (match in regex.findAll(rawText)) {
            if (match.range.first > lastIndex) {
                append(rawText.substring(lastIndex, match.range.first))
            }
            withStyle(
                SpanStyle(
                    color = Color(0xFF38BDF8),
                    fontWeight = FontWeight.ExtraBold,
                    background = Color(0xFF0284C7).copy(alpha = 0.25f)
                )
            ) {
                append(" ${match.value} ")
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < rawText.length) {
            append(rawText.substring(lastIndex))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AisoLiveScreen(
    viewModel: AisoLiveViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isAnalyzing by viewModel.isAiProcessing.collectAsStateWithLifecycle()
    val isGeneratingScript by viewModel.isGeneratingScript.collectAsStateWithLifecycle()
    val feedback by viewModel.latestFeedback.collectAsStateWithLifecycle()
    val voiceCoachEnabled by viewModel.ttsEnabled.collectAsStateWithLifecycle()

    // Teleprompter states from ViewModel
    val showTeleprompter by viewModel.teleprompterVisible.collectAsStateWithLifecycle()
    val teleprompterText by viewModel.teleprompterScript.collectAsStateWithLifecycle()
    val teleprompterSpeed by viewModel.teleprompterSpeed.collectAsStateWithLifecycle()
    val teleprompterFontSize by viewModel.teleprompterFontSize.collectAsStateWithLifecycle()
    val mirrorMode by viewModel.mirrorMode.collectAsStateWithLifecycle()
    val currentWpm by viewModel.wpm.collectAsStateWithLifecycle()
    val fillerWordCount by viewModel.fillerWordCount.collectAsStateWithLifecycle()
    val detectedFillers by viewModel.detectedFillers.collectAsStateWithLifecycle()
    val spokenTranscript by viewModel.spokenTranscript.collectAsStateWithLifecycle()
    val totalWordsSpoken by viewModel.totalWordsSpoken.collectAsStateWithLifecycle()

    // Local UI toggles
    var teleprompterPlaying by remember { mutableStateOf(false) }
    var autoAnalyzeEnabled by remember { mutableStateOf(false) }
    var showFramingGuide by remember { mutableStateOf(true) }

    var showScriptEditorDialog by remember { mutableStateOf(false) }
    var draftScriptText by remember(teleprompterText) { mutableStateOf(teleprompterText) }
    val teleprompterScrollState = rememberScrollState()

    // AI Script Generator dialog state
    var selectedTabInDialog by remember { mutableIntStateOf(0) } // 0 = Crear con IA, 1 = Editar Guion
    var aiTopicInput by remember { mutableStateOf("") }
    var aiDurationSelected by remember { mutableStateOf("60 seg") }
    var aiToneSelected by remember { mutableStateOf("Persuasivo") }

    // Camera selector (Front by default for self-recording / teleprompter)
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }

    // Auto-scroll teleprompter loop
    LaunchedEffect(teleprompterPlaying, teleprompterSpeed, showTeleprompter) {
        while (teleprompterPlaying && showTeleprompter) {
            if (teleprompterScrollState.value < teleprompterScrollState.maxValue) {
                teleprompterScrollState.scrollBy(1.3f * teleprompterSpeed)
            } else {
                teleprompterPlaying = false
            }
            delay(28L)
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = permissions[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Continuous SpeechRecognizer for live WPM, transcript & filler detection
    DisposableEffect(hasAudioPermission) {
        var speechRecognizer: SpeechRecognizer? = null
        if (hasAudioPermission && SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }

            val listener = object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    try {
                        speechRecognizer?.startListening(recognizerIntent)
                    } catch (_: Exception) {
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        viewModel.processRecognizedSpeechChunk(matches[0])
                    }
                    try {
                        speechRecognizer?.startListening(recognizerIntent)
                    } catch (_: Exception) {
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches =
                        partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        viewModel.processRecognizedSpeechChunk(matches[0])
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
            speechRecognizer.setRecognitionListener(listener)
            try {
                speechRecognizer.startListening(recognizerIntent)
            } catch (_: Exception) {
            }
        }
        onDispose {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    val imageCapture = remember { ImageCapture.Builder().build() }

    // Auto-Analyze Loop every 15 seconds when active
    LaunchedEffect(autoAnalyzeEnabled, hasCameraPermission) {
        if (autoAnalyzeEnabled && hasCameraPermission) {
            while (autoAnalyzeEnabled) {
                delay(15000L)
                if (!isAnalyzing && autoAnalyzeEnabled) {
                    captureFrameAndAnalyze(
                        context = context,
                        imageCapture = imageCapture,
                        lensFacing = lensFacing,
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    // Teleprompter Script Editor + AI Script Generator Dialog
    if (showScriptEditorDialog) {
        AlertDialog(
            onDismissRequest = { if (!isGeneratingScript) showScriptEditorDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Estudio de Guion Teleprompter", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TabRow(selectedTabIndex = selectedTabInDialog) {
                        Tab(
                            selected = selectedTabInDialog == 0,
                            onClick = { selectedTabInDialog = 0 },
                            text = { Text("✨ Crear con IA", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        )
                        Tab(
                            selected = selectedTabInDialog == 1,
                            onClick = { selectedTabInDialog = 1 },
                            text = { Text("📝 Editar Guion", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        )
                    }

                    if (selectedTabInDialog == 0) {
                        Text(
                            "AISO IA redactará un guion listo para leer en cámara con marcas escénicas ([MIRAR AL LENTE], [PAUSA 2s], [ÉNFASIS VOCAL]):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = aiTopicInput,
                            onValueChange = { aiTopicInput = it },
                            label = { Text("¿De qué trata tu discurso o video?") },
                            placeholder = { Text("Ej: Pitch de mi emprendimiento, discurso de liderazgo, venta de servicio...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_teleprompter_topic_input"),
                            minLines = 2,
                            maxLines = 3
                        )

                        Text(
                            "Duración objetivo:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("30 seg", "60 seg", "2 min", "3 min")) { dur ->
                                FilterChip(
                                    selected = aiDurationSelected == dur,
                                    onClick = { aiDurationSelected = dur },
                                    label = { Text(dur, fontSize = 12.sp) }
                                )
                            }
                        }

                        Text(
                            "Tono de Oratoria:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Persuasivo", "Inspirador", "Pitch Ejecutivo", "Storytelling")) { tone ->
                                FilterChip(
                                    selected = aiToneSelected == tone,
                                    onClick = { aiToneSelected = tone },
                                    label = { Text(tone, fontSize = 12.sp) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.generateTeleprompterScriptWithAi(
                                    topic = aiTopicInput,
                                    durationLabel = aiDurationSelected,
                                    toneLabel = aiToneSelected,
                                    onComplete = { generatedScript ->
                                        draftScriptText = generatedScript
                                        showScriptEditorDialog = false
                                    }
                                )
                            },
                            enabled = !isGeneratingScript && aiTopicInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_ai_script_button")
                        ) {
                            if (isGeneratingScript) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Redactando Guion con AISO IA...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generar y Cargar en Teleprompter", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            "Plantillas con marcas escénicas:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(defaultTeleprompterTemplates) { template ->
                                AssistChip(
                                    onClick = { draftScriptText = template.script },
                                    label = { Text(template.title, fontSize = 11.sp) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = draftScriptText,
                            onValueChange = { draftScriptText = it },
                            label = { Text("Texto de tu discurso") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .testTag("teleprompter_script_input")
                        )
                    }
                }
            },
            confirmButton = {
                if (selectedTabInDialog == 1) {
                    Button(
                        onClick = {
                            viewModel.updateTeleprompterScript(draftScriptText)
                            showScriptEditorDialog = false
                        }
                    ) {
                        Text("Guardar Guion")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showScriptEditorDialog = false },
                    enabled = !isGeneratingScript
                ) {
                    Text("Cerrar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "AISO Live & Teleprompter IA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            "AISO IA Vision + Voz en Vivo",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("aiso_live_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    // Toggle Teleprompter HUD
                    IconButton(
                        onClick = { viewModel.toggleTeleprompter() },
                        modifier = Modifier.testTag("toggle_teleprompter_button")
                    ) {
                        Icon(
                            imageVector = if (showTeleprompter) Icons.Default.Subtitles else Icons.Default.SubtitlesOff,
                            contentDescription = "Alternar Teleprompter",
                            tint = if (showTeleprompter) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    // Open AI Script Studio
                    IconButton(
                        onClick = {
                            draftScriptText = teleprompterText
                            selectedTabInDialog = 0
                            showScriptEditorDialog = true
                        },
                        modifier = Modifier.testTag("open_script_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Generar Guion con IA",
                            tint = Color(0xFFFBBF24)
                        )
                    }
                    // Toggle Framing Guide
                    IconButton(
                        onClick = { showFramingGuide = !showFramingGuide },
                        modifier = Modifier.testTag("toggle_framing_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridOn,
                            contentDescription = "Guía de Encuadre",
                            tint = if (showFramingGuide) Color(0xFF10B981) else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    // Toggle Voice Coach TTS
                    IconButton(
                        onClick = { viewModel.toggleTts() },
                        modifier = Modifier.testTag("toggle_voice_coach_button")
                    ) {
                        Icon(
                            imageVector = if (voiceCoachEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Voz del Mentor",
                            tint = if (voiceCoachEnabled) Color(0xFF10B981) else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    // Switch Front / Back Camera
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                CameraSelector.LENS_FACING_BACK
                            } else {
                                CameraSelector.LENS_FACING_FRONT
                            }
                        },
                        modifier = Modifier.testTag("switch_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Cambiar Cámara",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.75f),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060A12))
                .padding(paddingValues)
        ) {
            if (hasCameraPermission) {
                // Camera Preview synced with lensFacing
                key(lensFacing) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val cameraSelector = CameraSelector.Builder()
                                    .requireLensFacing(lensFacing)
                                    .build()
                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        cameraSelector,
                                        preview,
                                        imageCapture
                                    )
                                } catch (exc: Exception) {
                                    Log.e("AisoLiveScreen", "Use case binding failed", exc)
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Biomechanical Silhouette Framing Overlay
                if (showFramingGuide) {
                    val currentFb = feedback
                    val guideColor = when {
                        currentFb == null -> Color.White.copy(alpha = 0.45f)
                        !currentFb.personDetected -> Color(0xFFEF4444).copy(alpha = 0.75f)
                        currentFb.postureScore >= 80 -> Color(0xFF10B981).copy(alpha = 0.65f)
                        else -> Color(0xFFF59E0B).copy(alpha = 0.65f)
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                        val cx = size.width / 2f
                        val cy = size.height * 0.34f

                        // Head alignment guide
                        drawCircle(
                            color = guideColor,
                            radius = size.width * 0.14f,
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 3.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        )

                        // Shoulders & Power Box line
                        drawLine(
                            color = guideColor,
                            start = Offset(cx - size.width * 0.28f, cy + size.width * 0.20f),
                            end = Offset(cx + size.width * 0.28f, cy + size.width * 0.20f),
                            strokeWidth = 3.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                }

                // Floating Sub-Lens Teleprompter Overlay (Positioned directly below top bar for natural eye contact)
                AnimatedVisibility(
                    visible = showTeleprompter,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF080D1A).copy(alpha = 0.86f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 235.dp)
                            .testTag("teleprompter_overlay_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        ) {
                            // Top Bar: Sub-Lens Eye-Contact Anchor + Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (teleprompterPlaying) Color(0xFF10B981) else Color(0xFFF59E0B)
                                            )
                                    )
                                    Text(
                                        "MIRA AQUÍ (BAJO EL LENTE)",
                                        color = Color(0xFF38BDF8),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    // Play/Pause
                                    IconButton(
                                        onClick = { teleprompterPlaying = !teleprompterPlaying },
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("teleprompter_play_pause_button")
                                    ) {
                                        Icon(
                                            imageVector = if (teleprompterPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (teleprompterPlaying) "Pausar" else "Reproducir",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    // Reset Scroll
                                    var resetScrollTrigger by remember { mutableIntStateOf(0) }
                                    LaunchedEffect(resetScrollTrigger) {
                                        if (resetScrollTrigger > 0) {
                                            teleprompterScrollState.animateScrollTo(0)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            teleprompterPlaying = false
                                            resetScrollTrigger++
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Reiniciar guion",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    // Speed cycle
                                    TextButton(
                                        onClick = {
                                            val nextSpeed = when (teleprompterSpeed) {
                                                0.5f -> 1.0f
                                                1.0f -> 1.5f
                                                1.5f -> 2.0f
                                                2.0f -> 2.5f
                                                else -> 0.5f
                                            }
                                            viewModel.setTeleprompterSpeed(nextSpeed)
                                        },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Speed,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            "${teleprompterSpeed}x",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    // Font size cycle
                                    IconButton(
                                        onClick = { viewModel.cycleTeleprompterFontSize() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FormatSize,
                                            contentDescription = "Tamaño de letra",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    // Mirror mode flip
                                    IconButton(
                                        onClick = { viewModel.toggleMirrorMode() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Flip,
                                            contentDescription = "Modo Espejo",
                                            tint = if (mirrorMode) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    // AI Script Studio button
                                    IconButton(
                                        onClick = {
                                            draftScriptText = teleprompterText
                                            selectedTabInDialog = 0
                                            showScriptEditorDialog = true
                                        },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("teleprompter_edit_script_button")
                                    ) {
                                        Icon(
                                            Icons.Default.EditNote,
                                            contentDescription = "Guion IA / Editar",
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Progress bar
                            val progress = if (teleprompterScrollState.maxValue > 0) {
                                teleprompterScrollState.value.toFloat() / teleprompterScrollState.maxValue.toFloat()
                            } else 0f
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color(0xFF38BDF8),
                                trackColor = Color.White.copy(alpha = 0.15f)
                            )

                            // Reading Focus Zone + Scrollable Script with Stage Cues
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                // Subtle reading line highlight near the top for natural lens eye-line
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .align(Alignment.TopCenter)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF38BDF8).copy(alpha = 0.10f))
                                        .border(
                                            1.dp,
                                            Color(0xFF38BDF8).copy(alpha = 0.25f),
                                            RoundedCornerShape(8.dp)
                                        )
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(teleprompterScrollState)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .graphicsLayer(scaleX = if (mirrorMode) -1f else 1f)
                                ) {
                                    val annotatedScript = rememberFormattedTeleprompterText(teleprompterText)
                                    Text(
                                        text = annotatedScript,
                                        color = Color.White,
                                        fontSize = teleprompterFontSize.sp,
                                        lineHeight = (teleprompterFontSize * 1.38f).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Overlay: Vocal Rhythm Semaphore + Live Speech Transcript + Gemini Multimodal Feedback + Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF060A12).copy(alpha = 0.85f),
                                    Color(0xFF060A12).copy(alpha = 0.96f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Live Vocal Rhythm Semaphore + Filler Detector Bar
                    val wpmColor = when {
                        currentWpm == 0 -> Color.White.copy(alpha = 0.7f)
                        currentWpm in 115..160 -> Color(0xFF10B981) // Ideal
                        currentWpm in 90..180 -> Color(0xFFF59E0B)  // Acceptable
                        else -> Color(0xFFEF4444)                   // Too fast / too slow
                    }
                    val wpmStatus = when {
                        currentWpm == 0 -> "Habla para medir PPM"
                        currentWpm in 115..160 -> "Ritmo Ideal"
                        currentWpm < 115 -> "Ritmo Pausado"
                        else -> "Muy Rápido"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, wpmColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = wpmColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$currentWpm PPM • $wpmStatus ($totalWordsSpoken pal.)",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (fillerWordCount == 0) Color(0xFF10B981) else Color(0xFFF59E0B)
                            ),
                            modifier = Modifier.clickable { viewModel.startSpeechMetricsSession() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = if (fillerWordCount == 0) Color(0xFF10B981) else Color(0xFFF59E0B),
                                    modifier = Modifier.size(14.dp)
                                )
                                val fillersLabel = if (fillerWordCount == 0) {
                                    "0 Muletillas"
                                } else {
                                    "$fillerWordCount Muletillas (${detectedFillers.takeLast(2).joinToString(",")})"
                                }
                                Text(
                                    text = fillersLabel,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Live Spoken Transcript Preview (when user is speaking)
                    if (spokenTranscript.isNotBlank()) {
                        Surface(
                            color = Color(0xFF0F172A).copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = "🎙️ Escuchado: \"${spokenTranscript.takeLast(110)}\"",
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.sp,
                                fontStyle = FontStyle.Italic,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Realistic Gemini Vision + Speech Feedback Card
                    val currentFeedback = feedback
                    AnimatedVisibility(visible = currentFeedback != null) {
                        if (currentFeedback != null) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFF0F172A).copy(alpha = 0.94f)
                                ),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (currentFeedback.personDetected) Color(0xFF38BDF8).copy(alpha = 0.45f)
                                    else Color(0xFFEF4444).copy(alpha = 0.7f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    // Top Row: What Gemini Vision actually sees in the frame
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (currentFeedback.personDetected) Icons.Default.Visibility else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (currentFeedback.personDetected) Color(0xFF38BDF8) else Color(0xFFEF4444),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (currentFeedback.personDetected) "Cámara IA: ${currentFeedback.whatCameraSees}"
                                            else "Sin orador en cuadro: ${currentFeedback.whatCameraSees}",
                                            color = if (currentFeedback.personDetected) Color(0xFF93C5FD) else Color(0xFFFCA5A5),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // 3 Real Multimodal Score Badges (Postura, Mirada al Lente, Ritmo Vocal)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ScoreBadge(label = "Postura", score = currentFeedback.postureScore)
                                        ScoreBadge(label = "Mirada al Lente", score = currentFeedback.eyeContactScore)
                                        ScoreBadge(label = "Ritmo Vocal", score = currentFeedback.vocalRhythmScore)
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = currentFeedback.feedbackText,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (currentFeedback.instantCorrection.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Surface(
                                            color = Color(0xFF1E293B),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Color(0xFF38BDF8),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Acción inmediata: ${currentFeedback.instantCorrection}",
                                                    color = Color(0xFF38BDF8),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Action Bar: Auto-Coach 15s Chip + Evaluate Now Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = autoAnalyzeEnabled,
                            onClick = { autoAnalyzeEnabled = !autoAnalyzeEnabled },
                            label = {
                                Text(
                                    if (autoAnalyzeEnabled) "Auto 15s ON" else "Auto 15s",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Black.copy(alpha = 0.65f),
                                labelColor = Color.White,
                                selectedContainerColor = Color(0xFF10B981),
                                selectedLabelColor = Color.Black
                            ),
                            modifier = Modifier.height(48.dp)
                        )

                        Button(
                            onClick = {
                                captureFrameAndAnalyze(
                                    context = context,
                                    imageCapture = imageCapture,
                                    lensFacing = lensFacing,
                                    viewModel = viewModel
                                )
                            },
                            enabled = !isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("analyze_live_posture_button"),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF2563EB)
                            )
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Evaluando Cámara + Voz...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Evaluar Oratoria con IA", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // Permission Request Screen
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "Se requiere acceso a la cámara y micrófono para que AISO Live analice tu postura, mirada al teleprompter y ritmo vocal en tiempo real.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        }
                    ) {
                        Text("Conceder Permisos")
                    }
                }
            }
        }
    }
}

private fun captureFrameAndAnalyze(
    context: android.content.Context,
    imageCapture: ImageCapture,
    lensFacing: Int,
    viewModel: AisoLiveViewModel
) {
    imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bitmap = imageProxyToBitmap(image, lensFacing)
                image.close()
                if (bitmap != null) {
                    viewModel.analyzeFrame(bitmap)
                }
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e("AisoLiveScreen", "Photo capture failed: ${exception.message}", exception)
            }
        }
    )
}

@Composable
fun ScoreBadge(label: String, score: Int) {
    val color = when {
        score == 0 -> Color(0xFF94A3B8)
        score >= 80 -> Color(0xFF10B981)
        score >= 60 -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.18f))
                .border(2.dp, color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$score%",
                color = color,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp
        )
    }
}

private fun imageProxyToBitmap(image: ImageProxy, lensFacing: Int): Bitmap? {
    return try {
        val bitmap = image.toBitmap()
        val rotationDegrees = image.imageInfo.rotationDegrees
        val matrix = Matrix()
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            matrix.postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
        }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } catch (e: Exception) {
        Log.e("AisoLiveScreen", "Error converting ImageProxy to Bitmap", e)
        null
    }
}
