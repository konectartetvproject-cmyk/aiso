package com.example.ui.screens.learn

import android.Manifest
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.AiLearnAnythingViewModel
import com.example.viewmodel.FeynmanEvaluationResult
import com.example.viewmodel.FeynmanVoiceChallenge
import com.example.viewmodel.InductiveExerciseItem
import com.example.viewmodel.InductiveTopicLesson
import com.example.viewmodel.TopicChatMessage
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiLearnAnythingScreen(
    onBack: () -> Unit,
    viewModel: AiLearnAnythingViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val selectedDepth by viewModel.selectedDepth.collectAsState()
    val topicQuery by viewModel.topicQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingMoreExercises by viewModel.isGeneratingMoreExercises.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val isEvaluatingFeynman by viewModel.isEvaluatingFeynman.collectAsState()
    val currentLesson by viewModel.currentLesson.collectAsState()
    val selectedAnswers by viewModel.selectedAnswers.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val feynmanResult by viewModel.feynmanResult.collectAsState()

    // Pestaña 0 ("✨ Todo") muestra inmediatamente la Lección Inductiva General + Ejercicios con Enseñanza Previa + Chat + Reto Feynman
    var selectedTab by remember { mutableIntStateOf(0) }
    var inputTopicText by remember { mutableStateOf("") }
    var chatInputText by remember { mutableStateOf("") }
    var isListeningMic by remember { mutableStateOf(false) }

    // Motor TextToSpeech en español (velocidad normal 1.0x y velocidad reflexiva/pausada 0.78x)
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

    fun speakText(text: String, slowReflectiveMode: Boolean = false) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setPitch(1.0f)
        engine.setSpeechRate(if (slowReflectiveMode) 0.78f else 1.0f)
        val clean = text.replace("**", "").replace("•", "")
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "learn_tts_${System.currentTimeMillis()}")
    }

    // SpeechRecognizer en español para el Reto de Voz (Método Feynman)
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

    fun startFeynmanVoiceRecognition() {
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
                    viewModel.evaluateFeynmanVoiceExplanation(transcript)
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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startFeynmanVoiceRecognition()
        } else {
            Toast.makeText(context, "Se requiere permiso de micrófono para el reto de voz Feynman.", Toast.LENGTH_SHORT).show()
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
            startFeynmanVoiceRecognition()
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
                            text = "Aprende lo que sea",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "La mejor herramienta educativa de la historia",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF6D28D9)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_learn_anything_back_button")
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
            // 1. BUSCADOR INICIAL CON SELECTOR DE PROFUNDIDAD Y PREGUNTAS SUGERIDAS
            item {
                LearnAnythingDiscoveryCard(
                    depthLevels = viewModel.depthLevels,
                    selectedDepth = selectedDepth,
                    onSelectDepth = { viewModel.selectDepth(it) },
                    inputText = inputTopicText,
                    onInputChange = { inputTopicText = it },
                    suggestedTopics = viewModel.suggestedTopics,
                    isLoading = isLoading,
                    onGenerateClick = {
                        focusManager.clearFocus()
                        val chosen = inputTopicText.ifBlank { topicQuery.ifBlank { "¿Cómo funciona la Física Cuántica?" } }
                        viewModel.generateInductiveLessonForTopic(chosen)
                    },
                    onSuggestedTopicClick = { suggestion ->
                        focusManager.clearFocus()
                        inputTopicText = suggestion.replace(Regex("^[⚛️💰🧠🤖🏛️🧬📈🚀]+\\s*"), "")
                        viewModel.generateInductiveLessonForTopic(suggestion)
                    }
                )
            }

            // INDICADOR DE CARGA
            if (isLoading) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF3E8FF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = Color(0xFF6D28D9),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Diseñando ruta inductiva sobre «${inputTopicText.ifBlank { topicQuery }}»...",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF3B0764),
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Creando lección inductiva, pistas de deducción antes de cada ejercicio y reto Feynman.",
                                    color = Color(0xFF6D28D9),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. PESTAÑAS DE NAVEGACIÓN RÁPIDA (Por defecto 0 = "✨ Todo" muestra Lección + Ejercicios + Chat + Voz)
            item {
                LearnAnythingTabs(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    exercisesCount = currentLesson.exercises.size,
                    answeredCount = selectedAnswers.size
                )
            }

            // 3. LECCIÓN GENERAL INDUCTIVA DEL TEMA (De la observación concreta a la regla general)
            if (selectedTab == 0 || selectedTab == 1) {
                item {
                    GeneralInductiveLessonCard(
                        lesson = currentLesson,
                        onSpeakNormal = {
                            speakText(
                                "${currentLesson.tutorWelcome}. Observación inicial: ${currentLesson.hookObservation}. Enseñanza inductiva: ${currentLesson.generalInductiveLesson}. Principios clave: ${currentLesson.corePrinciples.joinToString(". ")}",
                                slowReflectiveMode = false
                            )
                        },
                        onSpeakSlow = {
                            speakText(
                                "Observación inicial: ${currentLesson.hookObservation}. ${currentLesson.generalInductiveLesson}",
                                slowReflectiveMode = true
                            )
                        },
                        onStopAudio = { tts?.stop() }
                    )
                }

                // 4. CABECERA DE PUNTAJE DE LOS EJERCICIOS INDUCTIVOS
                item {
                    InductiveExercisesHeader(
                        lesson = currentLesson,
                        selectedAnswers = selectedAnswers,
                        onReset = { viewModel.resetExercises() }
                    )
                }

                // 5. TARJETAS DE EJERCICIO INTERACTIVO CON ENSEÑANZA INDUCTIVA PREVIA ANTES DE CADA PREGUNTA
                itemsIndexed(currentLesson.exercises, key = { _, ex -> ex.id }) { index, exercise ->
                    InductiveExerciseCard(
                        number = index + 1,
                        exercise = exercise,
                        selectedOption = selectedAnswers[exercise.id],
                        onSelectOption = { optIdx ->
                            viewModel.selectAnswer(exercise.id, optIdx)
                        },
                        onSpeakInductiveTeaching = {
                            speakText(exercise.inductiveTeachingBefore, slowReflectiveMode = false)
                        },
                        onSpeakQuestion = {
                            speakText("${exercise.question}. Opciones: ${exercise.options.joinToString(". ")}", slowReflectiveMode = false)
                        },
                        onSpeakExplanation = {
                            speakText(exercise.explanation, slowReflectiveMode = false)
                        }
                    )
                }

                item {
                    Button(
                        onClick = { viewModel.generateMoreInductiveExercises() },
                        enabled = !isGeneratingMoreExercises && !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D28D9)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("generate_more_inductive_exercises_button")
                    ) {
                        if (isGeneratingMoreExercises) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Elaborando nuevos casos inductivos...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generar Nuevos Ejercicios Inductivos del Tema", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 6. CHAT INTERACTIVO CON LA IA PARA PROFUNDIZAR O RESOLVER DUDAS DEL TEMA
            if (selectedTab == 0 || selectedTab == 2) {
                item {
                    InteractiveTopicChatSection(
                        topic = currentLesson.topic,
                        quickPrompts = viewModel.quickFollowUpPrompts,
                        messages = chatMessages,
                        inputText = chatInputText,
                        onInputChange = { chatInputText = it },
                        isChatLoading = isChatLoading,
                        onSendPrompt = { promptText ->
                            focusManager.clearFocus()
                            viewModel.sendTopicChatMessage(promptText)
                            chatInputText = ""
                        },
                        onSpeakMessage = { msgText -> speakText(msgText, slowReflectiveMode = false) }
                    )
                }
            }

            // 7. RETO DE VOZ — MÉTODO FEYNMAN EVALUADO POR IA
            if (selectedTab == 0 || selectedTab == 3) {
                item {
                    FeynmanVoiceLabCard(
                        topic = currentLesson.topic,
                        challenge = currentLesson.feynmanChallenge,
                        isListeningMic = isListeningMic,
                        isEvaluating = isEvaluatingFeynman,
                        result = feynmanResult,
                        onToggleMic = { toggleFeynmanMic() },
                        onSpeakPrompt = {
                            speakText(
                                "${currentLesson.feynmanChallenge.promptQuestion}. Pista: ${currentLesson.feynmanChallenge.guidingHint}",
                                slowReflectiveMode = false
                            )
                        },
                        onSpeakModelAnswer = {
                            speakText(currentLesson.feynmanChallenge.modelSimpleAnswer, slowReflectiveMode = false)
                        },
                        onSpeakFeedback = { fb -> speakText(fb, slowReflectiveMode = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LearnAnythingDiscoveryCard(
    depthLevels: List<String>,
    selectedDepth: String,
    onSelectDepth: (String) -> Unit,
    inputText: String,
    onInputChange: (String) -> Unit,
    suggestedTopics: List<String>,
    isLoading: Boolean,
    onGenerateClick: () -> Unit,
    onSuggestedTopicClick: (String) -> Unit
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
                        listOf(Color(0xFF2E1065), Color(0xFF4C1D95), Color(0xFF1E3A8A))
                    )
                )
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFC4B5FD).copy(alpha = 0.22f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Psychology,
                            contentDescription = null,
                            tint = Color(0xFFDDD6FE),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "LA MEJOR HERRAMIENTA EDUCATIVA DE LA HISTORIA",
                        color = Color(0xFFFDE047),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "¿Qué te gustaría aprender hoy?",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de Nivel de Profundidad (Básico, Intermedio, Experto)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                depthLevels.forEach { depth ->
                    val isSelected = depth == selectedDepth
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color(0xFF8B5CF6) else Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFFDDD6FE) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectDepth(depth) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "Nivel $depth",
                                color = Color.White,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = {
                    Text(
                        "Escribe cualquier tema (ej: física cuántica, ajedrez, nutrición, historia)...",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 13.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onGenerateClick() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color.White.copy(alpha = 0.12f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                    focusedBorderColor = Color(0xFFC4B5FD),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                    cursorColor = Color(0xFFC4B5FD)
                ),
                trailingIcon = {
                    if (inputText.isNotEmpty()) {
                        IconButton(onClick = { onInputChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar", tint = Color.White)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_learn_anything_topic_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onGenerateClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF8B5CF6),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_learn_anything_generate_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Crear Enseñanza Inductiva y Ejercicios",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Preguntas sugeridas listas para explorar:",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestedTopics) { chip ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isLoading) { onSuggestedTopicClick(chip) }
                    ) {
                        Text(
                            text = chip,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnAnythingTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    exercisesCount: Int,
    answeredCount: Int
) {
    val tabs = listOf(
        "✨ Todo",
        "🧠 Ejercicios ($answeredCount/$exercisesCount)",
        "💬 Chat del Tema",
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
                color = if (isSelected) Color(0xFF4C1D95) else MaterialTheme.colorScheme.surfaceVariant,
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
private fun GeneralInductiveLessonCard(
    lesson: InductiveTopicLesson,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onStopAudio: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F3FF)),
        border = BorderStroke(1.5.dp, Color(0xFFC4B5FD)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = Color(0xFF6D28D9),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "LECCIÓN GENERAL INDUCTIVA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF6D28D9)
                        )
                        Text(
                            text = "${lesson.topic} · Nivel ${lesson.depthLevel}",
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF2E1065),
                            fontSize = 15.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Controles de audio para escuchar la lección inductiva
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onSpeakNormal,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFEDE9FE),
                        contentColor = Color(0xFF4C1D95)
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔊 Escuchar Lección", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                    Text("🐢 Voz Pausada", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(
                    onClick = onStopAudio,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Detener audio", tint = Color(0xFF6D28D9))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Paso 1: Observación Concreta
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🔍 1. OBSERVACIÓN EN LA REALIDAD (DE LO PARTICULAR...)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF92400E)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lesson.hookObservation,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Paso 2: Descubrimiento de la Regla General
            Text(
                text = "🧠 2. DESCUBRIMIENTO DEL PRINCIPIO (...A LA LEY GENERAL)",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF4C1D95)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lesson.generalInductiveLesson,
                fontSize = 13.sp,
                color = Color(0xFF1F2937),
                lineHeight = 19.sp
            )

            if (lesson.corePrinciples.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "📌 CONCLUSIONES CLAVE QUE USARÁS EN LOS EJERCICIOS:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF5B21B6)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        lesson.corePrinciples.forEachIndexed { idx, principle ->
                            Row(
                                modifier = Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}. ",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF6D28D9)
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
            }
        }
    }
}

@Composable
private fun InductiveExercisesHeader(
    lesson: InductiveTopicLesson,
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
                    text = "Ejercicios con Guía Inductiva Previa",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF065F46),
                    fontSize = 14.sp
                )
                Text(
                    text = "Lee primero la pista inductiva para deducir la respuesta · Aciertos: $correct/$total",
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
private fun InductiveExerciseCard(
    number: Int,
    exercise: InductiveExerciseItem,
    selectedOption: Int?,
    onSelectOption: (Int) -> Unit,
    onSpeakInductiveTeaching: () -> Unit,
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
                    color = Color(0xFFEDE9FE)
                ) {
                    Text(
                        text = "Reto Inductivo #$number · ${exercise.conceptTitle}",
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF5B21B6),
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
                        tint = Color(0xFF5B21B6)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // CÁPSULA DE ENSEÑANZA INDUCTIVA PREVIA AL EJERCICIO
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(13.dp)) {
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
                                text = "PASO 1: ENSEÑANZA INDUCTIVA (OBSERVA Y DEDUCE)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                color = Color(0xFF92400E)
                            )
                        }
                        FilledTonalButton(
                            onClick = onSpeakInductiveTeaching,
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
                        text = exercise.inductiveTeachingBefore,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // PASO 2: LA PREGUNTA INTERACTIVA
            Text(
                text = "PASO 2: APLICA TU DEDUCCIÓN Y RESPONDE",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF4F46E5)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = exercise.question,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Opciones de respuesta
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

            // RETROALIMENTACIÓN DE LA RESPUESTA CON AUDIO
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
                                    "✅ ¡Deducción Inductiva Correcta!"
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
                            text = exercise.explanation,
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
private fun InteractiveTopicChatSection(
    topic: String,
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
        border = BorderStroke(1.dp, Color(0xFFC4B5FD)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Forum,
                    contentDescription = null,
                    tint = Color(0xFF6D28D9),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Chat Socrático e Inductivo sobre «$topic»",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF2E1065)
                    )
                    Text(
                        text = "Haz cualquier pregunta o toca una sugerencia para profundizar con la IA",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Chips de preguntas rápidas sobre el tema actual
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickPrompts) { prompt ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF3E8FF),
                        border = BorderStroke(1.dp, Color(0xFFD8B4FE)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isChatLoading) { onSendPrompt(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = Color(0xFF581C87),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Historial de mensajes del chat del tema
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
                            color = if (msg.isUser) Color(0xFF5B21B6) else Color(0xFFF5F3FF),
                            border = if (msg.isUser) null else BorderStroke(1.dp, Color(0xFFDDD6FE)),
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
                                                tint = Color(0xFF6D28D9)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Oír", fontSize = 11.sp, color = Color(0xFF6D28D9), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Campo para preguntar dudas adicionales al Tutor
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text("Pregunta tu duda sobre $topic...", fontSize = 13.sp)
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
                        .testTag("ai_learn_anything_chat_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = { if (inputText.isNotBlank()) onSendPrompt(inputText) },
                    enabled = inputText.isNotBlank() && !isChatLoading,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF6D28D9),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar pregunta")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeynmanVoiceLabCard(
    topic: String,
    challenge: FeynmanVoiceChallenge,
    isListeningMic: Boolean,
    isEvaluating: Boolean,
    result: FeynmanEvaluationResult?,
    onToggleMic: () -> Unit,
    onSpeakPrompt: () -> Unit,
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
                            text = "RETO DE VOZ · MÉTODO FEYNMAN CON IA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF047857)
                        )
                        Text(
                            text = "Explícalo con tus propias palabras",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF064E3B)
                        )
                    }
                }
                IconButton(
                    onClick = onSpeakPrompt,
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
                    text = "💡 Pista para estructurar tu voz: ${challenge.guidingHint}",
                    fontSize = 12.sp,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Conceptos clave a conectar en tu explicación:",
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
                    .testTag("ai_learn_anything_feynman_mic_button")
            ) {
                Icon(
                    if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isListeningMic) "Escuchando tu explicación... (Toca para terminar)" else "🎙️ Explicar con mi Voz para Evaluación IA",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = onSpeakModelAnswer) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("🔊 Oír ejemplo de explicación sencilla modelo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                text = "Claridad Inductiva (Feynman): ${result.clarityScorePercent}%",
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
                            text = "Tu explicación capturada: “${result.spokenText}”",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFF374151)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (isEvaluating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gemini IA está evaluando tu razonamiento...", fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "🤖 Retroalimentación del Tutor IA:\n${result.aiFeedback}",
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
