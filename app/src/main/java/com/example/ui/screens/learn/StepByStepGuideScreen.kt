package com.example.ui.screens.learn

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.StepByStepGuide
import com.example.viewmodel.StepByStepItem
import com.example.viewmodel.StepByStepViewModel
import com.example.viewmodel.StepChatMessage
import com.example.viewmodel.StepPhotoEvaluation
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StepByStepGuideScreen(
    onBack: () -> Unit,
    viewModel: StepByStepViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        viewModel.initializeIfNeeded(context)
    }

    val selectedDifficulty by viewModel.selectedDifficulty.collectAsState()
    val currentGuide by viewModel.currentGuide.collectAsState()
    val savedGuides by viewModel.savedGuides.collectAsState()
    val initialSetupBitmap by viewModel.initialSetupBitmap.collectAsState()
    val isGeneratingGuide by viewModel.isGeneratingGuide.collectAsState()
    val isGeneratingNextStep by viewModel.isGeneratingNextStep.collectAsState()
    val isAnalyzingPhoto by viewModel.isAnalyzingPhoto.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val stepBitmaps by viewModel.stepBitmaps.collectAsState()
    val stepPhotoEvaluations by viewModel.stepPhotoEvaluations.collectAsState()
    val chatMessagesByGuide by viewModel.chatMessagesByGuide.collectAsState()

    var goalInputText by remember { mutableStateOf("") }
    var toolsOrContextText by remember { mutableStateOf("") }
    var photoQuestionNote by remember { mutableStateOf("") }
    var stepChatInput by remember { mutableStateOf("") }
    var nextStepProgressNote by remember { mutableStateOf("") }
    var showMaterialsExpanded by remember { mutableStateOf(false) }
    var showSavedHistorySheet by remember { mutableStateOf(false) }
    var isListeningVoice by remember { mutableStateOf(false) }
    // Indica si la cámara o galería fue invocada desde el formulario inicial (true) o desde el paso en curso (false)
    var isCapturingForInitialSetup by remember { mutableStateOf(false) }

    // TextToSpeech para escuchar instrucciones y respuestas
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                isTtsReady = true
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakText(text: String) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(0.98f)
        val clean = text.replace("**", "").replace("•", "")
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "step_tts_${System.currentTimeMillis()}")
    }

    // Lanzador de Cámara (para foto inicial o foto del paso actual)
    val cameraTakePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            if (isCapturingForInitialSetup || currentGuide == null) {
                viewModel.onInitialSetupCameraBitmap(bitmap)
            } else {
                viewModel.onStepCameraPhotoCaptured(bitmap, photoQuestionNote)
                photoQuestionNote = ""
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraTakePictureLauncher.launch(null)
        } else {
            Toast.makeText(
                context,
                "Se necesita permiso de cámara para tomar la foto.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun launchCamera(forInitialSetup: Boolean) {
        isCapturingForInitialSetup = forInitialSetup
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraTakePictureLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Lanzador de Galería (Zero-permission Photo Picker)
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (isCapturingForInitialSetup || currentGuide == null) {
                viewModel.onInitialSetupGalleryUri(context, uri)
            } else {
                viewModel.onStepGalleryImageSelected(context, uri, photoQuestionNote)
                photoQuestionNote = ""
            }
        }
    }

    fun launchGallery(forInitialSetup: Boolean) {
        isCapturingForInitialSetup = forInitialSetup
        galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Reconocimiento de voz para preguntar en el chat del paso o dictar la tarea
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    DisposableEffect(context) {
        val recognizer = if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
        speechRecognizer = recognizer
        onDispose {
            try {
                recognizer?.destroy()
            } catch (_: Exception) {}
        }
    }

    fun startVoiceListening() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(context, "El micrófono de voz no está disponible en este dispositivo.", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningVoice = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningVoice = false
            }
            override fun onError(error: Int) {
                isListeningVoice = false
                Toast.makeText(context, "No se escuchó con claridad. Intenta de nuevo o escribe.", Toast.LENGTH_SHORT).show()
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty()
                if (transcript.isNotBlank()) {
                    if (currentGuide == null) {
                        goalInputText = transcript
                    } else {
                        stepChatInput = transcript
                        viewModel.sendStepChatMessage(transcript)
                        stepChatInput = ""
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try {
            isListeningVoice = true
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListeningVoice = false
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceListening()
        } else {
            Toast.makeText(context, "Concede permiso de micrófono para usar la voz.", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerVoiceInput() {
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudio) {
            startVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Paso a Paso: Hazlo Posible",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentGuide == null) {
                                "Logra, repara o crea lo que quieras con la guía en vivo de AISO IA"
                            } else {
                                "Guía interactiva paso a paso • Revisión por foto y voz con AISO IA"
                            },
                            fontSize = 11.sp,
                            color = Color(0xFFD1FAE5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            tts?.stop()
                            onBack()
                        },
                        modifier = Modifier.testTag("step_by_step_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    if (currentGuide != null) {
                        TextButton(
                            onClick = {
                                tts?.stop()
                                viewModel.startNewTaskPrompt()
                            },
                            modifier = Modifier.testTag("new_step_task_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCircleOutline,
                                contentDescription = null,
                                tint = Color(0xFFA7F3D0),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Nueva Tarea",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    if (savedGuides.isNotEmpty()) {
                        IconButton(
                            onClick = { showSavedHistorySheet = !showSavedHistorySheet },
                            modifier = Modifier.testTag("toggle_saved_guides_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Historial de tareas",
                                tint = Color(0xFFA7F3D0)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF065F46)
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFECFDF5),
                            Color(0xFFF0FDF4),
                            Color(0xFFF8FAFC)
                        )
                    )
                )
                .padding(innerPadding)
        ) {
            // Banner de error real (con opción de cerrar o reintentar)
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFF87171)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            fontSize = 12.sp,
                            color = Color(0xFF991B1B),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearError() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar alerta",
                                tint = Color(0xFF991B1B),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Panel desplegable opcional de sesiones anteriores del propio usuario
            AnimatedVisibility(visible = showSavedHistorySheet && savedGuides.isNotEmpty()) {
                SavedSessionsDrawerCard(
                    savedGuides = savedGuides,
                    currentGuideId = currentGuide?.id,
                    onSelectGuide = { selected ->
                        viewModel.selectSavedGuide(selected)
                        showSavedHistorySheet = false
                    },
                    onDeleteGuide = { id ->
                        viewModel.deleteSavedGuide(context, id)
                    },
                    onClose = { showSavedHistorySheet = false }
                )
            }

            val activeGuide = currentGuide
            if (activeGuide == null) {
                // FLUJO DIRECTO: El usuario escribe directamente lo que quiere hacer y la IA genera el Paso 1 al instante
                DirectAiStepLauncherContent(
                    goalInputText = goalInputText,
                    onGoalInputChange = { goalInputText = it },
                    toolsOrContextText = toolsOrContextText,
                    onToolsOrContextChange = { toolsOrContextText = it },
                    difficultyLevels = viewModel.difficultyLevels,
                    selectedDifficulty = selectedDifficulty,
                    onSelectDifficulty = { viewModel.selectDifficulty(it) },
                    initialSetupBitmap = initialSetupBitmap,
                    onTakeInitialPhoto = { launchCamera(forInitialSetup = true) },
                    onPickInitialGallery = { launchGallery(forInitialSetup = true) },
                    onClearInitialPhoto = { viewModel.clearInitialSetupBitmap() },
                    isListeningVoice = isListeningVoice,
                    onVoiceDictateGoal = { triggerVoiceInput() },
                    isGenerating = isGeneratingGuide,
                    statusMessage = statusMessage,
                    savedGuides = savedGuides,
                    onSelectSavedGuide = { viewModel.selectSavedGuide(it) },
                    onDeleteSavedGuide = { viewModel.deleteSavedGuide(context, it) },
                    onStartFirstStep = {
                        focusManager.clearFocus()
                        viewModel.startLiveStepSession(
                            context = context,
                            rawGoal = goalInputText,
                            userToolsOrContext = toolsOrContextText
                        )
                    }
                )
            } else {
                // MODO EJECUCIÓN ADAPTATIVA: Un paso a la vez conectado con la IA, fotos y chat
                LiveAdaptiveStepWorkspace(
                    guide = activeGuide,
                    showMaterialsExpanded = showMaterialsExpanded,
                    onToggleMaterialsExpand = { showMaterialsExpanded = !showMaterialsExpanded },
                    onToggleMaterial = { idx -> viewModel.toggleMaterialChecked(context, idx) },
                    onSelectStepIndex = { idx -> viewModel.goToStep(context, idx) },
                    onToggleSubTask = { stepNum, subIdx ->
                        viewModel.toggleSubTaskChecked(context, stepNum, subIdx)
                    },
                    onSpeakText = { text -> speakText(text) },
                    photoQuestionNote = photoQuestionNote,
                    onPhotoQuestionNoteChange = { photoQuestionNote = it },
                    onTakeCameraPhoto = { launchCamera(forInitialSetup = false) },
                    onPickGalleryPhoto = { launchGallery(forInitialSetup = false) },
                    isAnalyzingPhoto = isAnalyzingPhoto,
                    currentStepBitmap = activeGuide.steps.getOrNull(activeGuide.currentStepIndex)?.let { stepBitmaps[it.stepNumber] },
                    currentStepPhotoEval = activeGuide.steps.getOrNull(activeGuide.currentStepIndex)?.let { stepPhotoEvaluations[it.stepNumber] },
                    quickHelpPrompts = viewModel.quickStepHelpPrompts,
                    chatMessages = chatMessagesByGuide[activeGuide.id].orEmpty(),
                    stepChatInput = stepChatInput,
                    onStepChatInputChange = { stepChatInput = it },
                    isChatLoading = isChatLoading,
                    isListeningVoice = isListeningVoice,
                    onSendChatQuestion = { q ->
                        focusManager.clearFocus()
                        viewModel.sendStepChatMessage(q)
                        stepChatInput = ""
                    },
                    onAdaptCurrentStep = { reason ->
                        focusManager.clearFocus()
                        viewModel.adaptCurrentStepWithAi(context, reason)
                        stepChatInput = ""
                    },
                    onStartVoiceQuestion = { triggerVoiceInput() },
                    nextStepProgressNote = nextStepProgressNote,
                    onNextStepProgressNoteChange = { nextStepProgressNote = it },
                    isGeneratingNextStep = isGeneratingNextStep,
                    statusMessage = statusMessage,
                    onPrevStep = {
                        if (activeGuide.currentStepIndex > 0) {
                            viewModel.goToStep(context, activeGuide.currentStepIndex - 1)
                        }
                    },
                    onGenerateNextAdaptiveStep = {
                        focusManager.clearFocus()
                        viewModel.generateNextAdaptiveStep(context, nextStepProgressNote)
                        nextStepProgressNote = ""
                    },
                    onStartNewTask = {
                        tts?.stop()
                        viewModel.startNewTaskPrompt()
                    }
                )
            }
        }
    }
}

@Composable
private fun DirectAiStepLauncherContent(
    goalInputText: String,
    onGoalInputChange: (String) -> Unit,
    toolsOrContextText: String,
    onToolsOrContextChange: (String) -> Unit,
    difficultyLevels: List<String>,
    selectedDifficulty: String,
    onSelectDifficulty: (String) -> Unit,
    initialSetupBitmap: Bitmap?,
    onTakeInitialPhoto: () -> Unit,
    onPickInitialGallery: () -> Unit,
    onClearInitialPhoto: () -> Unit,
    isListeningVoice: Boolean,
    onVoiceDictateGoal: () -> Unit,
    isGenerating: Boolean,
    statusMessage: String?,
    savedGuides: List<StepByStepGuide>,
    onSelectSavedGuide: (StepByStepGuide) -> Unit,
    onDeleteSavedGuide: (String) -> Unit,
    onStartFirstStep: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                border = BorderStroke(1.5.dp, Color(0xFF10B981))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF059669),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "¿Qué quieres hacer o aprender hoy?",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Logra, repara, cocina o crea cualquier proyecto: AISO IA te guía un paso a la vez, verifica tu progreso con fotos y responde tus dudas al instante",
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Campo principal con soporte de dictado por voz
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = goalInputText,
                            onValueChange = onGoalInputChange,
                            label = { Text("1. Describe exactamente lo que quieres hacer") },
                            placeholder = {
                                Text(
                                    text = "Ej: Reparar una fuga en el sifón del lavamanos / Cocinar arroz de sushi perfecto / Conectar un relé a un Arduino...",
                                    fontSize = 12.sp
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("step_goal_input_field")
                        )

                        IconButton(
                            onClick = onVoiceDictateGoal,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isListeningVoice) Color(0xFFDC2626) else Color(0xFFD1FAE5))
                                .testTag("dictate_goal_voice_btn")
                        ) {
                            Icon(
                                imageVector = if (isListeningVoice) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = "Dictar por voz",
                                tint = if (isListeningVoice) Color.White else Color(0xFF065F46)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = toolsOrContextText,
                        onValueChange = onToolsOrContextChange,
                        label = { Text("2. ¿Qué herramientas, ingredientes o detalles tienes? (Opcional)") },
                        placeholder = {
                            Text(
                                text = "Ej: Solo tengo llave ajustable y cinta teflón / Es para 4 personas / Uso Windows 11...",
                                fontSize = 12.sp
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("step_context_input_field")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Opción de subir foto inicial para que la IA vea lo que tiene el usuario desde el Paso 1
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "📸 ¿Quieres mostrarle una foto inicial a la IA? (Opcional)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF0C4A6E)
                            )
                            Text(
                                text = "Si subes foto de tus piezas, ingredientes o pantalla, la IA diseñará el Paso 1 basándose en lo que ve.",
                                fontSize = 11.sp,
                                color = Color(0xFF0369A1)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onTakeInitialPhoto,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tomar Foto", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onPickInitialGallery,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Galería", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (initialSetupBitmap != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .padding(8.dp)
                                ) {
                                    Image(
                                        bitmap = initialSetupBitmap.asImageBitmap(),
                                        contentDescription = "Foto inicial adjunta",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Foto lista: la IA analizará esta imagen para construir el Paso 1.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF065F46),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onClearInitialPhoto) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Quitar foto",
                                            tint = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Nivel técnico de las instrucciones:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        difficultyLevels.forEach { level ->
                            val isSelected = level == selectedDifficulty
                            Surface(
                                onClick = { onSelectDifficulty(level) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF059669) else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF047857) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = level,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = onStartFirstStep,
                        enabled = goalInputText.isNotBlank() && !isGenerating,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_live_step_1_btn")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Analizando tu tarea y creando Paso 1...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Iniciar Paso 1 con IA en Vivo",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = statusMessage,
                            fontSize = 12.sp,
                            color = Color(0xFF047857),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Si el usuario tiene tareas propias guardadas anteriormente, las mostramos abajo para poder retomarlas
        if (savedGuides.isNotEmpty()) {
            item {
                Text(
                    text = "Retomar una tarea tuya anterior (${savedGuides.size}):",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color(0xFF064E3B)
                )
            }

            items(savedGuides, key = { it.id }) { guide ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSavedGuide(guide) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = guide.topic,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Vas en el Paso ${guide.currentStepIndex + 1} (${guide.steps.size} pasos generados • ~${guide.totalEstimatedTime})",
                                fontSize = 12.sp,
                                color = Color(0xFF047857),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = { onDeleteSavedGuide(guide.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar tarea",
                                tint = Color(0xFFEF4444)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAdaptiveStepWorkspace(
    guide: StepByStepGuide,
    showMaterialsExpanded: Boolean,
    onToggleMaterialsExpand: () -> Unit,
    onToggleMaterial: (Int) -> Unit,
    onSelectStepIndex: (Int) -> Unit,
    onToggleSubTask: (Int, Int) -> Unit,
    onSpeakText: (String) -> Unit,
    photoQuestionNote: String,
    onPhotoQuestionNoteChange: (String) -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    isAnalyzingPhoto: Boolean,
    currentStepBitmap: Bitmap?,
    currentStepPhotoEval: StepPhotoEvaluation?,
    quickHelpPrompts: List<String>,
    chatMessages: List<StepChatMessage>,
    stepChatInput: String,
    onStepChatInputChange: (String) -> Unit,
    isChatLoading: Boolean,
    isListeningVoice: Boolean,
    onSendChatQuestion: (String) -> Unit,
    onAdaptCurrentStep: (String) -> Unit,
    onStartVoiceQuestion: () -> Unit,
    nextStepProgressNote: String,
    onNextStepProgressNoteChange: (String) -> Unit,
    isGeneratingNextStep: Boolean,
    statusMessage: String?,
    onPrevStep: () -> Unit,
    onGenerateNextAdaptiveStep: () -> Unit,
    onStartNewTask: () -> Unit
) {
    val activeStep: StepByStepItem = guide.steps.getOrNull(guide.currentStepIndex)
        ?: guide.steps.first()
    val stepMessages = remember(chatMessages, activeStep.stepNumber) {
        chatMessages.filter { it.stepNumber == activeStep.stepNumber }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Resumen compacto de la Tarea en Ejecución + Materiales específicos
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, Color(0xFFA7F3D0))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = guide.topic,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "⏱️ ${guide.totalEstimatedTime} • Paso ${activeStep.stepNumber} de ~${guide.estimatedTotalSteps} estimados",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF047857)
                            )
                        }
                        if (guide.materialsNeeded.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onToggleMaterialsExpand,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFECFDF5),
                                    contentColor = Color(0xFF065F46)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Handyman,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Materiales (${guide.checkedMaterials.size}/${guide.materialsNeeded.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (guide.overview.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = guide.overview,
                            fontSize = 12.sp,
                            color = Color(0xFF475569),
                            lineHeight = 17.sp
                        )
                    }

                    AnimatedVisibility(visible = showMaterialsExpanded && guide.materialsNeeded.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(color = Color(0xFFD1FAE5))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Materiales y especificaciones técnicas para esta tarea:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF065F46)
                            )
                            guide.materialsNeeded.forEachIndexed { idx, mat ->
                                val isChecked = guide.checkedMaterials.contains(idx)
                                Surface(
                                    onClick = { onToggleMaterial(idx) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isChecked) Color(0xFFD1FAE5) else Color(0xFFF8FAFC),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isChecked) Color(0xFF10B981) else Color(0xFFE2E8F0)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (isChecked) Color(0xFF059669) else Color(0xFF64748B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = mat,
                                            fontSize = 12.sp,
                                            color = if (isChecked) Color(0xFF065F46) else Color(0xFF1E293B),
                                            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Cinta de pasos generados hasta el momento (Un paso a la vez)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(guide.steps) { index, step ->
                    val isCurrent = index == guide.currentStepIndex
                    val isDone = guide.completedSteps.contains(step.stepNumber)
                    Surface(
                        onClick = { onSelectStepIndex(index) },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isCurrent -> Color(0xFF059669)
                            isDone -> Color(0xFFD1FAE5)
                            else -> Color.White
                        },
                        border = BorderStroke(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = if (isCurrent) Color(0xFF064E3B) else Color(0xFF10B981)
                        ),
                        modifier = Modifier.testTag("live_step_chip_${step.stepNumber}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isCurrent) Color.White else Color(0xFF059669),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = "Paso ${step.stepNumber}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = if (isCurrent) Color.White else Color(0xFF065F46)
                            )
                        }
                    }
                }

                if (!activeStep.isFinalStep) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Paso ${guide.steps.size + 1} se adapta a tu avance",
                                    fontSize = 11.sp,
                                    color = Color(0xFF475569),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Tarjeta Técnica del Paso Actual
        item {
            val checkedSubs = guide.checkedSubTasksByStep[activeStep.stepNumber] ?: emptySet()
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                border = BorderStroke(1.5.dp, Color(0xFF10B981))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Etiqueta de conexión adaptativa con la IA
                    if (activeStep.adaptationSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF059669),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeStep.adaptationSummary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF065F46)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFF059669),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (activeStep.isFinalStep) {
                                    "PASO ${activeStep.stepNumber} (PASO FINAL) • ~${activeStep.estimatedMinutes} MIN"
                                } else {
                                    "PASO ${activeStep.stepNumber} EN EJECUCIÓN • ~${activeStep.estimatedMinutes} MIN"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                onSpeakText(
                                    "Paso ${activeStep.stepNumber}: ${activeStep.title}. ${activeStep.detailedInstruction}. Cómo comprobar que quedó bien: ${activeStep.expectedOutcome}"
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFD1FAE5),
                                contentColor = Color(0xFF065F46)
                            ),
                            modifier = Modifier.testTag("listen_active_step_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar paso",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Escuchar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = activeStep.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color(0xFF0F172A)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeStep.detailedInstruction,
                        fontSize = 15.sp,
                        color = Color(0xFF1E293B),
                        lineHeight = 22.sp
                    )

                    if (activeStep.subTasks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Acciones técnicas de este paso (marca a medida que avances):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF065F46)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        activeStep.subTasks.forEachIndexed { subIdx, subTask ->
                            val isSubDone = checkedSubs.contains(subIdx)
                            Surface(
                                onClick = { onToggleSubTask(activeStep.stepNumber, subIdx) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSubDone) Color(0xFFECFDF5) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSubDone) Color(0xFF10B981) else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSubDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSubDone) Color(0xFF059669) else Color(0xFF64748B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = subTask,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSubDone) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSubDone) Color(0xFF065F46) else Color(0xFF1E293B),
                                        textDecoration = if (isSubDone) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Verificación técnica exacta
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "✅ VERIFICACIÓN EXACTA DE ESTE PASO",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                color = Color(0xFF047857)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = activeStep.expectedOutcome,
                                fontSize = 13.sp,
                                color = Color(0xFF064E3B)
                            )
                        }
                    }

                    if (activeStep.commonMistakeWarning.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "⚠️ PUNTO CRÍTICO / ERROR A EVITAR",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFB91C1C)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeStep.commonMistakeWarning,
                                    fontSize = 13.sp,
                                    color = Color(0xFF7F1D1D)
                                )
                            }
                        }
                    }

                    if (activeStep.proTip.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFFBEB),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "💡 SECRETO TÉCNICO PROFESIONAL",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    color = Color(0xFFB45309)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeStep.proTip,
                                    fontSize = 13.sp,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Módulo Integrado de Foto + Chat con la IA en el Paso Actual
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                border = BorderStroke(1.5.dp, Color(0xFF38BDF8))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0284C7),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SupportAgent,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🤖 Asistente IA y Revisión por Foto (Paso ${activeStep.stepNumber})",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color(0xFF0C4A6E)
                            )
                            Text(
                                text = "Sube una foto de lo que estás haciendo o pregunta en el chat. La IA usará esto para construir el Paso ${activeStep.stepNumber + 1}",
                                fontSize = 12.sp,
                                color = Color(0xFF0369A1)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Sub-sección de Foto del Paso
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            OutlinedTextField(
                                value = photoQuestionNote,
                                onValueChange = onPhotoQuestionNoteChange,
                                placeholder = {
                                    Text(
                                        text = "Nota opcional para tu foto (ej. ¿Así va conectada esta pieza? / ¿Voy bien?)...",
                                        fontSize = 12.sp
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("step_photo_note_input")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onTakeCameraPhoto,
                                    enabled = !isAnalyzingPhoto,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0284C7),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("take_step_photo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Tomar Foto",
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tomar Foto del Paso", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = onPickGalleryPhoto,
                                    enabled = !isAnalyzingPhoto,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF0284C7)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pick_step_gallery_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = "Subir Foto",
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Subir de Galería", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }

                            if (isAnalyzingPhoto) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF0284C7)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Inspeccionando tu foto del Paso ${activeStep.stepNumber} con Visión IA...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0369A1)
                                    )
                                }
                            }

                            if (currentStepBitmap != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Image(
                                        bitmap = currentStepBitmap.asImageBitmap(),
                                        contentDescription = "Foto del paso ${activeStep.stepNumber}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (currentStepPhotoEval != null) {
                                            val (badgeText, badgeBg, badgeTextCol) = when (currentStepPhotoEval.status) {
                                                "APROBADO" -> Triple("✅ PASO APROBADO", Color(0xFFD1FAE5), Color(0xFF065F46))
                                                "AJUSTAR" -> Triple("⚠️ AJUSTE NECESARIO", Color(0xFFFEF3C7), Color(0xFF92400E))
                                                else -> Triple("💡 ORIENTACIÓN IA", Color(0xFFE0F2FE), Color(0xFF075985))
                                            }
                                            Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = badgeText,
                                                    color = badgeTextCol,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = currentStepPhotoEval.visualObservation,
                                                fontSize = 12.sp,
                                                color = Color(0xFF1E293B)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "👉 ${currentStepPhotoEval.nextActionAdvice}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF0369A1),
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Text(
                                                text = "Foto registrada en el Paso ${activeStep.stepNumber}.",
                                                fontSize = 12.sp,
                                                color = Color(0xFF334155)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Chips rápidos de consulta / adaptación en vivo
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickHelpPrompts) { quickPrompt ->
                            SuggestionChip(
                                onClick = { onSendChatQuestion(quickPrompt) },
                                label = { Text(text = quickPrompt, fontSize = 11.sp, maxLines = 1) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = Color(0xFFF0FDF4),
                                    labelColor = Color(0xFF065F46)
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Mensajes del chat de este paso
                    if (stepMessages.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            stepMessages.forEach { msg ->
                                StepChatBubble(
                                    message = msg,
                                    onSpeak = { onSpeakText(msg.text) }
                                )
                            }
                        }
                    }

                    if (isChatLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF059669)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "La IA está respondiendo sobre tu Paso ${activeStep.stepNumber}...",
                                fontSize = 12.sp,
                                color = Color(0xFF059669)
                            )
                        }
                    }

                    // Barra de entrada del chat del paso + botón para reescribir el paso actual si algo cambió
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = stepChatInput,
                            onValueChange = onStepChatInputChange,
                            placeholder = {
                                Text(
                                    text = if (isListeningVoice) "🎙️ Escuchando..." else "Pregunta sobre este paso o dile qué herramienta/resultado tienes...",
                                    fontSize = 12.sp
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = false,
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (stepChatInput.isNotBlank()) {
                                        onSendChatQuestion(stepChatInput)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("step_chat_input_field")
                        )

                        IconButton(
                            onClick = onStartVoiceQuestion,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(if (isListeningVoice) Color(0xFFDC2626) else Color(0xFFD1FAE5))
                                .testTag("step_chat_voice_btn")
                        ) {
                            Icon(
                                imageVector = if (isListeningVoice) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = "Hablar al chat del paso",
                                tint = if (isListeningVoice) Color.White else Color(0xFF065F46)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (stepChatInput.isNotBlank()) {
                                    onSendChatQuestion(stepChatInput)
                                }
                            },
                            enabled = stepChatInput.isNotBlank() && !isChatLoading,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (stepChatInput.isNotBlank()) Color(0xFF059669) else Color(0xFFE2E8F0)
                                )
                                .testTag("step_chat_send_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar mensaje",
                                tint = if (stepChatInput.isNotBlank()) Color.White else Color(0xFF94A3B8)
                            )
                        }
                    }

                    if (stepChatInput.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = { onAdaptCurrentStep(stepChatInput) },
                            enabled = !isGeneratingNextStep,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = null,
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reescribir este Paso ${activeStep.stepNumber} con esta condición",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF059669)
                            )
                        }
                    }
                }
            }
        }

        // 5. Bloque para Generar el Siguiente Paso con IA (Adaptado a la foto y al chat del paso actual)
        item {
            if (guide.isGuideFinished) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                    border = BorderStroke(1.5.dp, Color(0xFF059669))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "¡Tarea Completada Paso a Paso!",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF064E3B)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Has completado todos los pasos de «${guide.topic}» junto con AISO IA.",
                            fontSize = 13.sp,
                            color = Color(0xFF047857)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onStartNewTask,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                        ) {
                            Text("Iniciar Otra Tarea con IA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                    border = BorderStroke(1.5.dp, Color(0xFF059669))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (activeStep.isFinalStep) {
                                "🏁 ¿Terminaste este último paso?"
                            } else {
                                "⏭️ Siguiente Paso Adaptativo con IA (Paso ${activeStep.stepNumber + 1})"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF064E3B)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (activeStep.isFinalStep) {
                                "Marca la tarea como finalizada o escribe arriba en el chat si necesitas algún ajuste extra."
                            } else {
                                "Al avanzar, la IA generará el Paso ${activeStep.stepNumber + 1} tomando en cuenta la foto o las dudas que tuviste en este Paso ${activeStep.stepNumber}."
                            },
                            fontSize = 12.sp,
                            color = Color(0xFF047857)
                        )

                        if (!activeStep.isFinalStep) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = nextStepProgressNote,
                                onValueChange = onNextStepProgressNoteChange,
                                placeholder = {
                                    Text(
                                        text = "Opcional: ¿Algo cambió al hacer este paso? (ej. Usé otro tornillo / Quedó un poco más espeso)...",
                                        fontSize = 12.sp
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("next_step_adaptation_note_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (guide.currentStepIndex > 0) {
                                OutlinedButton(
                                    onClick = onPrevStep,
                                    enabled = !isGeneratingNextStep,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(52.dp)
                                        .testTag("prev_step_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Anterior", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            Button(
                                onClick = onGenerateNextAdaptiveStep,
                                enabled = !isGeneratingNextStep,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .height(52.dp)
                                    .testTag("generate_next_adaptive_step_btn")
                            ) {
                                if (isGeneratingNextStep) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(19.dp),
                                        strokeWidth = 2.5.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Generando Paso ${activeStep.stepNumber + 1} con IA...",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (activeStep.isFinalStep) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            activeStep.isFinalStep -> "¡Finalizar Tarea!"
                                            guide.currentStepIndex < guide.steps.size - 1 && nextStepProgressNote.isBlank() ->
                                                "Ir al Paso ${activeStep.stepNumber + 1}"
                                            else -> "Listo, Generar Paso ${activeStep.stepNumber + 1} con IA"
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp
                                    )
                                    if (!activeStep.isFinalStep) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!statusMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = statusMessage,
                                fontSize = 12.sp,
                                color = Color(0xFF047857),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedSessionsDrawerCard(
    savedGuides: List<StepByStepGuide>,
    currentGuideId: String?,
    onSelectGuide: (StepByStepGuide) -> Unit,
    onDeleteGuide: (String) -> Unit,
    onClose: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, Color(0xFF10B981)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tus Tareas Paso a Paso Recientes",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color(0xFF064E3B)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar historial",
                        tint = Color(0xFF475569)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            savedGuides.take(5).forEach { guide ->
                val isCurrent = guide.id == currentGuideId
                Surface(
                    onClick = { onSelectGuide(guide) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCurrent) Color(0xFFECFDF5) else Color(0xFFF8FAFC),
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) Color(0xFF059669) else Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = guide.topic,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Paso actual: ${guide.currentStepIndex + 1} (${guide.steps.size} generados)",
                                fontSize = 11.sp,
                                color = Color(0xFF047857)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteGuide(guide.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Borrar",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepChatBubble(
    message: StepChatMessage,
    onSpeak: () -> Unit
) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    val bgColor = if (message.isUser) Color(0xFF059669) else Color(0xFFF0FDF4)
    val textColor = if (message.isUser) Color.White else Color(0xFF0F172A)
    val border = if (message.isUser) null else BorderStroke(1.dp, Color(0xFFA7F3D0))

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (message.isUser) 14.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 14.dp
            ),
            color = bgColor,
            border = border,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.attachedBitmap != null) {
                    Image(
                        bitmap = message.attachedBitmap.asImageBitmap(),
                        contentDescription = "Foto adjunta en el paso",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = message.text,
                    fontSize = 13.sp,
                    color = textColor,
                    lineHeight = 18.sp
                )
                if (!message.isUser) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onSpeak,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar respuesta",
                                tint = Color(0xFF047857),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Escuchar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857)
                            )
                        }
                    }
                }
            }
        }
    }
}
