package com.example.ui.screens.learn

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import com.example.viewmodel.FeynmanEvaluationResult
import com.example.viewmodel.TopicChatMessage
import com.example.viewmodel.YoutubeExerciseItem
import com.example.viewmodel.YoutubeFeynmanChallenge
import com.example.viewmodel.YoutubeInteractiveLesson
import com.example.viewmodel.YoutubeLearnViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YoutubeLearnScreen(
    onBack: () -> Unit,
    viewModel: YoutubeLearnViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val youtubeUrlInput by viewModel.youtubeUrlInput.collectAsState()
    val selectedDepth by viewModel.selectedDepth.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val loadingStageMessage by viewModel.loadingStageMessage.collectAsState()
    val isGeneratingMoreExercises by viewModel.isGeneratingMoreExercises.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val isEvaluatingFeynman by viewModel.isEvaluatingFeynman.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val currentLesson by viewModel.currentLesson.collectAsState()
    val selectedAnswers by viewModel.selectedAnswers.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val feynmanResult by viewModel.feynmanResult.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var chatInputText by remember { mutableStateOf("") }
    var isListeningMic by remember { mutableStateOf(false) }

    fun pasteFromSystemClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (pasted.isNotBlank()) {
            viewModel.updateYoutubeUrl(pasted)
        } else {
            Toast.makeText(context, "El portapapeles está vacío.", Toast.LENGTH_SHORT).show()
        }
    }

    // Motor TextToSpeech en español (Normal 1.0x y Pausado 0.78x)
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

    fun speakSpanish(text: String, slowMode: Boolean = false) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setPitch(1.0f)
        engine.setSpeechRate(if (slowMode) 0.78f else 1.0f)
        val cleanText = text.replace("**", "").replace("•", "")
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "yt_tts_${System.currentTimeMillis()}")
    }

    // SpeechRecognizer para el Reto Feynman con permiso RECORD_AUDIO en tiempo de ejecución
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

    fun startFeynmanVoiceCapture() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(context, "El reconocimiento de voz no está disponible en este dispositivo.", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningMic = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningMic = false
            }
            override fun onError(error: Int) {
                isListeningMic = false
                Toast.makeText(context, "No se escuchó con claridad. Intenta hablar cerca del micrófono.", Toast.LENGTH_SHORT).show()
            }
            override fun onResults(results: Bundle?) {
                isListeningMic = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty()
                if (transcript.isNotBlank()) {
                    viewModel.evaluateFeynmanExplanation(transcript)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try {
            isListeningMic = true
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListeningMic = false
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startFeynmanVoiceCapture()
        } else {
            Toast.makeText(context, "Se requiere permiso de micrófono para el Reto Feynman.", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleFeynmanMic() {
        if (isListeningMic) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {}
            isListeningMic = false
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startFeynmanVoiceCapture()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "De YouTube a Lección IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Pega cualquier enlace y conviértelo en una clase interactiva",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("youtube_learn_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 38.dp)
        ) {
            // 1. PANEL DE ENTRADA DE ENLACE DE YOUTUBE Y SELECTOR DE PROFUNDIDAD
            item {
                YoutubeUrlInputCard(
                    urlText = youtubeUrlInput,
                    isValidUrl = viewModel.isValidYoutubeUrl(youtubeUrlInput),
                    depthLevels = viewModel.depthLevels,
                    selectedDepth = selectedDepth,
                    isLoading = isLoading,
                    onUrlChange = { viewModel.updateYoutubeUrl(it) },
                    onPasteClipboard = { pasteFromSystemClipboard() },
                    onSelectDepth = { viewModel.selectDepth(it) },
                    onTransformClick = {
                        focusManager.clearFocus()
                        selectedTab = 0
                        viewModel.transformYoutubeVideoIntoLesson()
                    }
                )
            }

            // MENSAJE DE ERROR CLARO SI EL VIDEO ES PRIVADO, RESTRINGIDO O URL INVÁLIDA
            if (!errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = errorMessage!!,
                                color = Color(0xFF991B1B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // ESTADO DE CARGA CON MENSAJE DINÁMICO
            if (isLoading) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F2)),
                        border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = Color(0xFFE11D48),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = loadingStageMessage,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF881337),
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Extrayendo lección inductiva con analogía cotidiana, 3 principios y 4 ejercicios interactivos.",
                                    color = Color(0xFFBE123C),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. MÓDULOS DE LA CLASE INTERACTIVA GENERADA DESDE YOUTUBE
            val lesson = currentLesson
            if (lesson != null) {
                item {
                    YoutubeLessonTabs(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        exercisesCount = lesson.exercises.size,
                        answeredCount = selectedAnswers.size
                    )
                }

                when (selectedTab) {
                    0 -> {
                        // PESTAÑA 1: "✨ Lección" (Lección inductiva + 3 principios clave + controles de audio TextToSpeech)
                        item {
                            YoutubeInductiveLessonCard(
                                lesson = lesson,
                                onSpeakNormal = {
                                    speakSpanish(
                                        "Lección del video ${lesson.title}. ${lesson.everydayAnalogy}. Principios clave del video: ${lesson.keyPrinciples.joinToString(". ")}",
                                        slowMode = false
                                    )
                                },
                                onSpeakSlow = {
                                    speakSpanish(
                                        "${lesson.everydayAnalogy}. Principios clave: ${lesson.keyPrinciples.joinToString(". ")}",
                                        slowMode = true
                                    )
                                },
                                onStopAudio = { tts?.stop() },
                                onGoToExercises = { selectedTab = 1 }
                            )
                        }
                    }

                    1 -> {
                        // PESTAÑA 2: "🧠 Ejercicios" (Cápsula inductiva previa + verificación verde/rojo + contador + generar más)
                        item {
                            YoutubeExercisesHeader(
                                lesson = lesson,
                                selectedAnswers = selectedAnswers,
                                onReset = { viewModel.resetExercises() }
                            )
                        }

                        itemsIndexed(lesson.exercises, key = { _, ex -> ex.id }) { index, exercise ->
                            YoutubeInductiveExerciseCard(
                                number = index + 1,
                                exercise = exercise,
                                selectedOption = selectedAnswers[exercise.id],
                                onSelectOption = { optIdx ->
                                    viewModel.selectAnswer(exercise.id, optIdx)
                                },
                                onSpeakHint = {
                                    speakSpanish(exercise.inductiveHint, slowMode = false)
                                },
                                onSpeakQuestion = {
                                    speakSpanish("${exercise.question}. Opciones: ${exercise.options.joinToString(". ")}", slowMode = false)
                                },
                                onSpeakExplanation = {
                                    speakSpanish(exercise.reasoningExplanation, slowMode = false)
                                }
                            )
                        }

                        item {
                            Button(
                                onClick = { viewModel.generateMoreExercisesFromVideo() },
                                enabled = !isGeneratingMoreExercises && !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("youtube_generate_more_exercises_button")
                            ) {
                                if (isGeneratingMoreExercises) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Generando más ejercicios de este video...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generar más ejercicios de este video", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    2 -> {
                        // PESTAÑA 3: "💬 Tutor del Video" (Chat contextualizado únicamente en el video analizado)
                        item {
                            YoutubeVideoTutorChatCard(
                                videoTitle = lesson.title,
                                quickPrompts = viewModel.quickVideoChatPrompts,
                                messages = chatMessages,
                                inputText = chatInputText,
                                onInputChange = { chatInputText = it },
                                isChatLoading = isChatLoading,
                                onSendPrompt = { promptText ->
                                    focusManager.clearFocus()
                                    viewModel.sendVideoChatMessage(promptText)
                                    chatInputText = ""
                                },
                                onSpeakMessage = { msg -> speakSpanish(msg, slowMode = false) }
                            )
                        }
                    }

                    3 -> {
                        // PESTAÑA 4: "🎙️ Reto Feynman" (Explicar con voz propia lo aprendido del video)
                        item {
                            YoutubeFeynmanChallengeCard(
                                challenge = lesson.feynmanChallenge,
                                isListeningMic = isListeningMic,
                                isEvaluating = isEvaluatingFeynman,
                                result = feynmanResult,
                                onToggleMic = { toggleFeynmanMic() },
                                onSpeakChallenge = {
                                    speakSpanish(
                                        "${lesson.feynmanChallenge.promptQuestion}. Pista: ${lesson.feynmanChallenge.guidingHint}",
                                        slowMode = false
                                    )
                                },
                                onSpeakModelAnswer = {
                                    speakSpanish(lesson.feynmanChallenge.modelSimpleAnswer, slowMode = false)
                                },
                                onSpeakFeedback = { fb -> speakSpanish(fb, slowMode = false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YoutubeUrlInputCard(
    urlText: String,
    isValidUrl: Boolean,
    depthLevels: List<String>,
    selectedDepth: String,
    isLoading: Boolean,
    onUrlChange: (String) -> Unit,
    onPasteClipboard: () -> Unit,
    onSelectDepth: (String) -> Unit,
    onTransformClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF4C0519), Color(0xFF881337), Color(0xFF1E1B4B))
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFB7185).copy(alpha = 0.22f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.OndemandVideo,
                                contentDescription = null,
                                tint = Color(0xFFFDA4AF),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ANÁLISIS MULTIMODAL DE AUDIO E IMAGEN",
                            color = Color(0xFFFDA4AF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "De YouTube a Lección IA",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de Nivel de Profundidad: Básico (Intuitivo), Intermedio (Aplicado), Experto (Profundo)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                depthLevels.forEach { level ->
                    val isSelected = level == selectedDepth
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color(0xFFE11D48) else Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFFFDA4AF) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectDepth(level) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                            Text(
                                text = level,
                                color = Color.White,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Campo de texto para pegar enlace de YouTube + Botón rápido de portapapeles
            OutlinedTextField(
                value = urlText,
                onValueChange = onUrlChange,
                placeholder = {
                    Text(
                        "https://www.youtube.com/watch?v=... o https://youtu.be/...",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onTransformClick() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = if (isValidUrl) Color(0xFF34D399) else Color(0xFFFB7185),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                    cursorColor = Color(0xFFFB7185)
                ),
                trailingIcon = {
                    if (urlText.isNotEmpty()) {
                        IconButton(onClick = { onUrlChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar URL", tint = Color.White)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("youtube_url_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onPasteClipboard,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("youtube_paste_clipboard_button")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pegar del portapapeles", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                if (urlText.isNotBlank()) {
                    Text(
                        text = if (isValidUrl) "✅ Enlace YouTube válido" else "⚠️ Revisa el enlace",
                        color = if (isValidUrl) Color(0xFF6EE7B7) else Color(0xFFFDE047),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Aviso sutil recomendando videos públicos de hasta 30-45 minutos
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Recomendado: videos públicos de hasta 30-45 minutos para un análisis multimodal más rápido.",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Botón principal: "Transformar Video en Lección IA"
            Button(
                onClick = onTransformClick,
                enabled = !isLoading && urlText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE11D48),
                    contentColor = Color.White,
                    disabledContainerColor = Color.White.copy(alpha = 0.16f),
                    disabledContentColor = Color.White.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("youtube_transform_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Transformar Video en Lección IA",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun YoutubeLessonTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    exercisesCount: Int,
    answeredCount: Int
) {
    val tabs = listOf(
        "✨ Lección",
        "🧠 Ejercicios ($answeredCount/$exercisesCount)",
        "💬 Tutor del Video",
        "🎙️ Reto Feynman"
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(tabs) { index, title ->
            val isSelected = selectedTab == index
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) Color(0xFF9F1239) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(index) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun YoutubeInductiveLessonCard(
    lesson: YoutubeInteractiveLesson,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onStopAudio: () -> Unit,
    onGoToExercises: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F2)),
        border = BorderStroke(1.5.dp, Color(0xFFFECDD3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.PlayCircleFilled,
                    contentDescription = null,
                    tint = Color(0xFFE11D48),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "LECCIÓN INDUCTIVA DEL VIDEO · ${lesson.depthLevel.uppercase()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFBE123C)
                    )
                    Text(
                        text = lesson.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color(0xFF4C0519)
                    )
                    if (lesson.authorChannel.isNotBlank()) {
                        Text(
                            text = "Canal: ${lesson.authorChannel}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF9F1239)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Controles de audio TextToSpeech en español: Normal y Pausado
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onSpeakNormal,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFFFE4E6),
                        contentColor = Color(0xFF9F1239)
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔊 Audio Normal", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = onSpeakSlow,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFFEF3C7),
                        contentColor = Color(0xFF92400E)
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("🐢 Pausado", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = onStopAudio,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Detener audio", tint = Color(0xFF9F1239))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "💡 ANALOGÍA COTIDIANA Y ENSEÑANZA CENTRAL DEL VIDEO",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF9F1239)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lesson.everydayAnalogy,
                fontSize = 13.sp,
                color = Color(0xFF1F2937),
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "📌 3 PRINCIPIOS CLAVE EXTRAÍDOS DEL VIDEO:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF881337)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    lesson.keyPrinciples.forEachIndexed { idx, principle ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${idx + 1}. ",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFFE11D48)
                            )
                            Text(
                                text = principle,
                                fontSize = 12.sp,
                                color = Color(0xFF1F2937),
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onGoToExercises,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Practicar con los ${lesson.exercises.size} Ejercicios Inductivos del Video", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun YoutubeExercisesHeader(
    lesson: YoutubeInteractiveLesson,
    selectedAnswers: Map<String, Int>,
    onReset: () -> Unit
) {
    val total = lesson.exercises.size
    val answered = selectedAnswers.size
    val correct = lesson.exercises.count { ex -> selectedAnswers[ex.id] == ex.correctIndex }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFECFDF5),
        border = BorderStroke(1.dp, Color(0xFF6EE7B7)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ejercicios del Video: «${lesson.title}»",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF065F46),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Aciertos: $correct de $total · Respondidos: $answered/$total",
                    color = Color(0xFF047857),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
            if (answered > 0) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reiniciar", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun YoutubeInductiveExerciseCard(
    number: Int,
    exercise: YoutubeExerciseItem,
    selectedOption: Int?,
    onSelectOption: (Int) -> Unit,
    onSpeakHint: () -> Unit,
    onSpeakQuestion: () -> Unit,
    onSpeakExplanation: () -> Unit
) {
    val isAnswered = selectedOption != null
    val isUserCorrect = selectedOption == exercise.correctIndex

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = if (isAnswered) 1.5.dp else 1.dp,
            color = when {
                !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                isUserCorrect -> Color(0xFF10B981)
                else -> Color(0xFFEF4444)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFE4E6)
                ) {
                    Text(
                        text = "Ejercicio #$number del Video",
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF9F1239),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                IconButton(
                    onClick = onSpeakQuestion,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar pregunta",
                        tint = Color(0xFF9F1239)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // CÁPSULA INDUCTIVA PREVIA ("Observa y Deduce") CON AUDIO
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.TipsAndUpdates,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "OBSERVA Y DEDUCE (PISTA INDUCTIVA DEL VIDEO)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = Color(0xFF92400E)
                            )
                        }
                        FilledTonalButton(
                            onClick = onSpeakHint,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFFEF3C7),
                                contentColor = Color(0xFF92400E)
                            ),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Oír pista", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = exercise.inductiveHint,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = exercise.question,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            exercise.options.forEachIndexed { optIdx, optionText ->
                val isThisSelected = selectedOption == optIdx
                val isThisCorrect = optIdx == exercise.correctIndex

                val bgColor = when {
                    !isAnswered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    isThisCorrect -> Color(0xFFD1FAE5)
                    isThisSelected && !isThisCorrect -> Color(0xFFFEE2E2)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                }

                val borderColor = when {
                    !isAnswered -> Color.Transparent
                    isThisCorrect -> Color(0xFF10B981)
                    isThisSelected -> Color(0xFFEF4444)
                    else -> Color.Transparent
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isAnswered) { onSelectOption(optIdx) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = optionText,
                            fontWeight = if (isThisCorrect && isAnswered) FontWeight.ExtraBold else FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color(0xFF1F2937),
                            lineHeight = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnswered) {
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isThisCorrect) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Correcto", tint = Color(0xFF059669))
                            } else if (isThisSelected) {
                                Icon(Icons.Default.Cancel, contentDescription = "Incorrecto", tint = Color(0xFFDC2626))
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isAnswered) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isUserCorrect) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, if (isUserCorrect) Color(0xFF6EE7B7) else Color(0xFFFDE68A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isUserCorrect) {
                                    "✅ ¡Deducción Correcta!"
                                } else {
                                    "💡 Respuesta Correcta: ${exercise.options[exercise.correctIndex]}"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isUserCorrect) Color(0xFF065F46) else Color(0xFF92400E),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onSpeakExplanation,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar explicación",
                                    tint = if (isUserCorrect) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = exercise.reasoningExplanation,
                            fontSize = 12.sp,
                            color = Color(0xFF1F2937),
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YoutubeVideoTutorChatCard(
    videoTitle: String,
    quickPrompts: List<String>,
    messages: List<TopicChatMessage>,
    inputText: String,
    onInputChange: (String) -> Unit,
    isChatLoading: Boolean,
    onSendPrompt: (String) -> Unit,
    onSpeakMessage: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, Color(0xFFFECDD3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Forum,
                    contentDescription = null,
                    tint = Color(0xFFBE123C),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Tutor del Video: «$videoTitle»",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF881337),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pregunta cualquier duda sobre lo explicado en el video",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickPrompts) { prompt ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFFFF1F2),
                        border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isChatLoading) { onSendPrompt(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = Color(0xFF9F1239),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                messages.takeLast(6).forEach { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 14.dp,
                                bottomStart = if (msg.isUser) 14.dp else 4.dp,
                                bottomEnd = if (msg.isUser) 4.dp else 14.dp
                            ),
                            color = if (msg.isUser) Color(0xFFBE123C) else Color(0xFFFFF1F2),
                            border = if (msg.isUser) null else BorderStroke(1.dp, Color(0xFFFECDD3)),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.text,
                                    fontSize = 13.sp,
                                    color = if (msg.isUser) Color.White else Color(0xFF1F2937),
                                    lineHeight = 18.sp
                                )
                                if (!msg.isUser) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = { onSpeakMessage(msg.text) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            modifier = Modifier.height(26.dp)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Escuchar respuesta",
                                                modifier = Modifier.size(14.dp),
                                                tint = Color(0xFFBE123C)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Oír", fontSize = 11.sp, color = Color(0xFFBE123C), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text("Pregunta sobre este video...", fontSize = 13.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) onSendPrompt(inputText)
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("youtube_video_chat_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = { if (inputText.isNotBlank()) onSendPrompt(inputText) },
                    enabled = inputText.isNotBlank() && !isChatLoading,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFFBE123C),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YoutubeFeynmanChallengeCard(
    challenge: YoutubeFeynmanChallenge,
    isListeningMic: Boolean,
    isEvaluating: Boolean,
    result: FeynmanEvaluationResult?,
    onToggleMic: () -> Unit,
    onSpeakChallenge: () -> Unit,
    onSpeakModelAnswer: () -> Unit,
    onSpeakFeedback: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = Color(0xFF047857),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "RETO FEYNMAN DEL VIDEO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF047857)
                        )
                        Text(
                            text = "Explica el video con tus propias palabras",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF064E3B)
                        )
                    }
                }
                IconButton(
                    onClick = onSpeakChallenge,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar reto Feynman",
                        tint = Color(0xFF047857)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = challenge.promptQuestion,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 Guía oral: ${challenge.guidingHint}",
                    fontSize = 12.sp,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Puntos clave del video a integrar en tu explicación:",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                challenge.keyConcepts.forEach { concept ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7))
                    ) {
                        Text(
                            text = "🔑 $concept",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onToggleMic,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListeningMic) Color(0xFFDC2626) else Color(0xFF059669)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("youtube_feynman_mic_button")
            ) {
                Icon(
                    if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isListeningMic) "Escuchando tu explicación... (Toca para terminar)" else "🎙️ Grabar Explicación con mi Voz",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(onClick = onSpeakModelAnswer) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("🔊 Oír síntesis sencilla modelo del video", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Claridad de Explicación: ${result.clarityScorePercent}%",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color(0xFF065F46)
                            )
                            IconButton(
                                onClick = { onSpeakFeedback(result.aiFeedback) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar evaluación",
                                    tint = Color(0xFF047857)
                                )
                            }
                        }

                        Text(
                            text = "Tu explicación oral: “${result.spokenText}”",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFF374151)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (isEvaluating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Evaluando tu explicación frente al video...", fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "🤖 Evaluación IA:\n${result.aiFeedback}",
                                fontSize = 13.sp,
                                color = Color(0xFF1F2937),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
