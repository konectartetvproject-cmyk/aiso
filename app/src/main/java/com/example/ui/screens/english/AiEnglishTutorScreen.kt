package com.example.ui.screens.english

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
import com.example.viewmodel.AiEnglishExerciseItem
import com.example.viewmodel.AiEnglishLesson
import com.example.viewmodel.AiEnglishTutorViewModel
import com.example.viewmodel.AiEnglishVocabItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiEnglishTutorScreen(
    onBack: () -> Unit,
    viewModel: AiEnglishTutorViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val selectedLevel by viewModel.selectedLevel.collectAsState()
    val topicQuery by viewModel.topicQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingExercises by viewModel.isGeneratingExercises.collectAsState()
    val isEvaluatingSpeech by viewModel.isEvaluatingSpeech.collectAsState()
    val currentLesson by viewModel.currentLesson.collectAsState()
    val selectedAnswers by viewModel.selectedAnswers.collectAsState()
    val pronunciationResult by viewModel.pronunciationResult.collectAsState()

    // Pestaña 0 = "✨ Todo (Ejercicios + Sonido)" muestra los ejercicios del tema inmediatamente en pantalla
    var selectedTab by remember { mutableIntStateOf(0) }
    var inputTopicText by remember { mutableStateOf("") }
    var activeChallengeIndex by remember { mutableIntStateOf(0) }
    var isListeningMic by remember { mutableStateOf(false) }

    // Motor TextToSpeech bilingüe (Inglés normal 1.0x, Inglés tortuga 0.62x y Español)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                isTtsReady = true
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakEnglish(text: String, slowTurtleMode: Boolean = false) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale.US
        engine.setPitch(1.0f)
        engine.setSpeechRate(if (slowTurtleMode) 0.62f else 0.98f)
        val cleanText = text.replace("___", "blank")
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "en_tts_${System.currentTimeMillis()}")
    }

    fun speakSpanish(text: String) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setPitch(1.0f)
        engine.setSpeechRate(1.0f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "es_tts_${System.currentTimeMillis()}")
    }

    // SpeechRecognizer para practicar pronunciación en inglés (en-US)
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

    fun startEnglishVoiceRecognition(targetSentenceEn: String) {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(context, "El reconocimiento de voz no está disponible en este dispositivo.", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.stop()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-US")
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
                val bestTranscript = matches?.firstOrNull().orEmpty()
                if (bestTranscript.isNotBlank()) {
                    viewModel.evaluatePronunciation(targetSentenceEn, bestTranscript)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try {
            isListeningMic = true
            recognizer.startListening(intent)
        } catch (e: Exception) {
            isListeningMic = false
        }
    }

    var pendingTargetForPermission by remember { mutableStateOf("") }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingTargetForPermission.isNotBlank()) {
            startEnglishVoiceRecognition(pendingTargetForPermission)
        } else if (!granted) {
            Toast.makeText(context, "Se requiere permiso de micrófono para evaluar tu pronunciación.", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestOrStartVoicePractice(targetSentenceEn: String) {
        if (isListeningMic) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {}
            isListeningMic = false
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startEnglishVoiceRecognition(targetSentenceEn)
        } else {
            pendingTargetForPermission = targetSentenceEn
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Aprende Inglés con IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Ejercicios con respuesta · Sonido interactivo · Voz",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_english_back_button")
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
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // CABECERA INTERACTIVA: "¿QUÉ TE GUSTARÍA APRENDER HOY?"
            item {
                AiPromptDiscoveryCard(
                    levels = viewModel.levels,
                    selectedLevel = selectedLevel,
                    onSelectLevel = { viewModel.selectLevel(it) },
                    inputText = inputTopicText,
                    onInputChange = { inputTopicText = it },
                    quickSuggestions = viewModel.quickTopicSuggestions,
                    isLoading = isLoading,
                    onGenerateClick = {
                        focusManager.clearFocus()
                        val chosen = inputTopicText.ifBlank { topicQuery.ifBlank { "Viajes y Aeropuerto" } }
                        activeChallengeIndex = 0
                        viewModel.generateLessonForTopic(chosen)
                    },
                    onQuickSuggestionClick = { suggestion ->
                        focusManager.clearFocus()
                        inputTopicText = suggestion.replace(Regex("^[✈️💼🍽️🗣️📊🧩⏳🎤]+\\s*"), "")
                        activeChallengeIndex = 0
                        viewModel.generateLessonForTopic(suggestion)
                    }
                )
            }

            // INDICADOR DE CARGA CUANDO GEMINI ESTÁ ELABORANDO LOS EJERCICIOS Y LA LECCIÓN
            if (isLoading) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFEEF2FF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = Color(0xFF4F46E5),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Elaborando ejercicios y lección sobre «${inputTopicText.ifBlank { topicQuery }}»...",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E1B4B),
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Creando preguntas interactivas con respuesta, vocabulario con sonido y reto de voz.",
                                    color = Color(0xFF4338CA),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // PESTAÑAS INTERACTIVAS (Por defecto 0 = "✨ Todo" muestra Ejercicios + Vocabulario + Pronunciación)
            item {
                LessonSectionTabs(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    exercisesCount = currentLesson.exercises.size,
                    answeredCount = selectedAnswers.size
                )
            }

            // BANNER DE BIENVENIDA DEL TEMA ACTUAL
            item {
                TutorGreetingBanner(
                    lesson = currentLesson,
                    onSpeakSpanish = { speakSpanish(currentLesson.tutorGreetingEs) }
                )
            }

            // SECCIÓN 1: EJERCICIOS INTERACTIVOS CON RESPUESTA SOBRE EL TEMA SOLICITADO
            // Se muestra inmediatamente en "✨ Todo" (selectedTab == 0) y en "🧠 Ejercicios" (selectedTab == 1)
            if (selectedTab == 0 || selectedTab == 1) {
                item {
                    ExercisesScoreHeader(
                        lesson = currentLesson,
                        selectedAnswers = selectedAnswers,
                        onReset = { viewModel.resetExercises() }
                    )
                }

                itemsIndexed(currentLesson.exercises, key = { _, ex -> ex.id }) { index, exercise ->
                    InteractiveExerciseCard(
                        number = index + 1,
                        exercise = exercise,
                        selectedOption = selectedAnswers[exercise.id],
                        onSelectOption = { optIndex ->
                            viewModel.selectAnswer(exercise.id, optIndex)
                            val completedSentence = if (exercise.sentenceEn.contains("___")) {
                                exercise.sentenceEn.replace("___", exercise.options[exercise.correctIndex])
                            } else {
                                exercise.sentenceEn
                            }
                            speakEnglish(completedSentence, slowTurtleMode = false)
                        },
                        onSpeakSentenceNormal = {
                            val sentenceToSpeak = if (selectedAnswers.containsKey(exercise.id) && exercise.sentenceEn.contains("___")) {
                                exercise.sentenceEn.replace("___", exercise.options[exercise.correctIndex])
                            } else {
                                exercise.sentenceEn
                            }
                            speakEnglish(sentenceToSpeak, slowTurtleMode = false)
                        },
                        onSpeakSentenceTurtle = {
                            val sentenceToSpeak = if (selectedAnswers.containsKey(exercise.id) && exercise.sentenceEn.contains("___")) {
                                exercise.sentenceEn.replace("___", exercise.options[exercise.correctIndex])
                            } else {
                                exercise.sentenceEn
                            }
                            speakEnglish(sentenceToSpeak, slowTurtleMode = true)
                        },
                        onTapWord = { word ->
                            val clean = word.replace("_", "").trim()
                            if (clean.isNotEmpty()) speakEnglish(clean, slowTurtleMode = false)
                        },
                        onSpeakExplanationEs = { speakSpanish(exercise.explanationEs) }
                    )
                }

                item {
                    Button(
                        onClick = { viewModel.generateMoreExercisesForCurrentTopic() },
                        enabled = !isGeneratingExercises && !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("generate_more_english_exercises_button")
                    ) {
                        if (isGeneratingExercises) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Elaborando nuevos ejercicios sobre «${currentLesson.topic}»...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generar Más Ejercicios sobre «${currentLesson.topic}»", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // SECCIÓN 2: VOCABULARIO Y FRASES CON SONIDO + TAP-TO-SPEAK
            // Se muestra en "✨ Todo" (selectedTab == 0) y en "🔊 Vocabulario" (selectedTab == 2)
            if (selectedTab == 0 || selectedTab == 2) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF0FDF4),
                        border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = Color(0xFF047857)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Vocabulario y Sonido: ${currentLesson.topic}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = Color(0xFF065F46)
                                )
                                Text(
                                    text = "Escucha a velocidad Normal o Tortuga (🐢) y toca cada palabra para oírla.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF047857)
                                )
                            }
                        }
                    }
                }

                itemsIndexed(currentLesson.vocabItems) { index, item ->
                    InteractiveVocabSoundCard(
                        index = index + 1,
                        item = item,
                        onSpeakNormal = { speakEnglish(item.english, slowTurtleMode = false) },
                        onSpeakTurtle = { speakEnglish(item.english, slowTurtleMode = true) },
                        onSpeakExample = { speakEnglish(item.exampleEn, slowTurtleMode = false) },
                        onSpeakSpanish = { speakSpanish("${item.spanish}. Ejemplo: ${item.exampleEs}. ${item.tipEs}") },
                        onTapSingleWord = { word -> speakEnglish(word, slowTurtleMode = false) }
                    )
                }
            }

            // SECCIÓN 3: LABORATORIO DE PRONUNCIACIÓN CON MICRÓFONO E IA
            // Se muestra en "✨ Todo" (selectedTab == 0) y en "🎙️ Pronunciación IA" (selectedTab == 3)
            if (selectedTab == 0 || selectedTab == 3) {
                item {
                    val challenges = currentLesson.pronunciationChallenges
                    val safeIdx = activeChallengeIndex.coerceIn(0, (challenges.size - 1).coerceAtLeast(0))
                    val currentChallenge = challenges.getOrNull(safeIdx)

                    if (currentChallenge != null) {
                        PronunciationVoiceLabCard(
                            challengesCount = challenges.size,
                            activeIndex = safeIdx,
                            challenge = currentChallenge,
                            isListeningMic = isListeningMic,
                            isEvaluatingSpeech = isEvaluatingSpeech,
                            result = pronunciationResult,
                            onSelectChallengeIndex = { idx ->
                                activeChallengeIndex = idx
                                viewModel.clearPronunciationResult()
                            },
                            onSpeakNormal = { speakEnglish(currentChallenge.targetEn, slowTurtleMode = false) },
                            onSpeakTurtle = { speakEnglish(currentChallenge.targetEn, slowTurtleMode = true) },
                            onTapSingleWord = { word -> speakEnglish(word, slowTurtleMode = false) },
                            onToggleMic = { requestOrStartVoicePractice(currentChallenge.targetEn) },
                            onSpeakCoachFeedback = { feedback -> speakSpanish(feedback) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiPromptDiscoveryCard(
    levels: List<String>,
    selectedLevel: String,
    onSelectLevel: (String) -> Unit,
    inputText: String,
    onInputChange: (String) -> Unit,
    quickSuggestions: List<String>,
    isLoading: Boolean,
    onGenerateClick: () -> Unit,
    onQuickSuggestionClick: (String) -> Unit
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
                        listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF065F46))
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF34D399).copy(alpha = 0.2f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "TUTOR DE INGLÉS CON GEMINI IA",
                            color = Color(0xFF6EE7B7),
                            fontSize = 11.sp,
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
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de Nivel (Básico, Intermedio, Avanzado)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                levels.forEach { level ->
                    val isSelected = level == selectedLevel
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) Color(0xFF10B981) else Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectLevel(level) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = level,
                                color = Color.White,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Campo de texto para escribir qué quiere aprender hoy
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = {
                    Text(
                        "Escribe cualquier tema (ej: viajes, medicina, fútbol, restaurante)...",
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
                    focusedBorderColor = Color(0xFF34D399),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                    cursorColor = Color(0xFF34D399)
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
                    .testTag("ai_english_topic_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onGenerateClick,
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_english_generate_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Elaborar Ejercicios y Lección con IA",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "O toca un tema rápido para generar sus ejercicios ahora:",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickSuggestions) { chip ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isLoading) { onQuickSuggestionClick(chip) }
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
private fun LessonSectionTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    exercisesCount: Int,
    answeredCount: Int
) {
    val tabs = listOf(
        "✨ Todo",
        "🧠 Ejercicios ($answeredCount/$exercisesCount)",
        "🔊 Vocabulario",
        "🎙️ Voz IA"
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(tabs) { index, title ->
            val isSelected = selectedTab == index
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) Color(0xFF312E81) else MaterialTheme.colorScheme.surfaceVariant,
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
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorGreetingBanner(
    lesson: AiEnglishLesson,
    onSpeakSpanish: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFECFDF5),
        border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Default.School,
                        contentDescription = null,
                        tint = Color(0xFF047857),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tema: ${lesson.topic} · Nivel ${lesson.level}",
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF065F46),
                        fontSize = 14.sp
                    )
                }
                IconButton(
                    onClick = onSpeakSpanish,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar bienvenida",
                        tint = Color(0xFF047857)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lesson.tutorGreetingEs,
                color = Color(0xFF064E3B),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "💡 Tip interactivo: Toca cualquier palabra en inglés de las tarjetas para escuchar cómo suena palabra por palabra.",
                color = Color(0xFF047857),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveVocabSoundCard(
    index: Int,
    item: AiEnglishVocabItem,
    onSpeakNormal: () -> Unit,
    onSpeakTurtle: () -> Unit,
    onSpeakExample: () -> Unit,
    onSpeakSpanish: () -> Unit,
    onTapSingleWord: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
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
                    color = Color(0xFFEEF2FF)
                ) {
                    Text(
                        text = "Expresión #$index",
                        color = Color(0xFF4338CA),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Controles de sonido: Normal, Tortuga (Lento) y Español
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = onSpeakNormal,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFE0E7FF),
                            contentColor = Color(0xFF3730A3)
                        ),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Audio normal", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Normal", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = onSpeakTurtle,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFFEF3C7),
                            contentColor = Color(0xFF92400E)
                        ),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("🐢 Lento", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = onSpeakSpanish,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFD1FAE5),
                            contentColor = Color(0xFF065F46)
                        ),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("🇪🇸 ES", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Frase principal en inglés
            Text(
                text = item.english,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Pronunciación figurada
            Text(
                text = "🗣️ Pronunciación: ${item.phonetics}",
                color = Color(0xFF4F46E5),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Traducción al español
            Text(
                text = "🇪🇸 ${item.spanish}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Palabras tocables (Tap-to-Speak)
            Text(
                text = "👆 Toca cualquier palabra para oír su sonido individual:",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            val words = remember(item.english) {
                item.english.split(Regex("\\s+")).filter { it.isNotBlank() }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                words.forEach { word ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF3F4F6),
                        border = BorderStroke(1.dp, Color(0xFFD1D5DB)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val cleanWord = word.replace(Regex("[^A-Za-z0-9']"), "")
                                onTapSingleWord(cleanWord.ifBlank { word })
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = word,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF1F2937)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ejemplo en contexto con audio
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "EJEMPLO EN CONTEXTO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = onSpeakExample,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Oír ejemplo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "“${item.exampleEn}”",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.exampleEs,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.tipEs.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "💡 Consejo del Tutor: ${item.tipEs}",
                    fontSize = 12.sp,
                    color = Color(0xFF047857),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ExercisesScoreHeader(
    lesson: AiEnglishLesson,
    selectedAnswers: Map<String, Int>,
    onReset: () -> Unit
) {
    val total = lesson.exercises.size
    val answered = selectedAnswers.size
    val correct = lesson.exercises.count { ex -> selectedAnswers[ex.id] == ex.correctIndex }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFEEF2FF),
        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ejercicios con Respuesta: ${lesson.topic}",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1E1B4B),
                    fontSize = 14.sp
                )
                Text(
                    text = "Aciertos: $correct de $total · Respondidos: $answered/$total",
                    color = Color(0xFF4338CA),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveExerciseCard(
    number: Int,
    exercise: AiEnglishExerciseItem,
    selectedOption: Int?,
    onSelectOption: (Int) -> Unit,
    onSpeakSentenceNormal: () -> Unit,
    onSpeakSentenceTurtle: () -> Unit,
    onTapWord: (String) -> Unit,
    onSpeakExplanationEs: () -> Unit
) {
    val isAnswered = selectedOption != null
    val isUserCorrect = selectedOption == exercise.correctIndex

    Card(
        shape = RoundedCornerShape(18.dp),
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
                Text(
                    text = "Ejercicio #$number",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4F46E5),
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = onSpeakSentenceNormal,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Oír frase", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onSpeakSentenceTurtle,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFFEF3C7),
                            contentColor = Color(0xFF92400E)
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("🐢 Lento", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = exercise.questionEs,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Oración en inglés con palabras tocables
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    val displayedSentence = if (isAnswered && exercise.sentenceEn.contains("___")) {
                        exercise.sentenceEn.replace("___", "[${exercise.options[exercise.correctIndex]}]")
                    } else {
                        exercise.sentenceEn
                    }
                    Text(
                        text = displayedSentence,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color(0xFF1E293B)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val words = remember(displayedSentence) {
                        displayedSentence.split(Regex("\\s+")).filter { it.isNotBlank() }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        words.forEach { w ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFE0E7FF).copy(alpha = 0.6f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onTapWord(w.replace("[", "").replace("]", "")) }
                            ) {
                                Text(
                                    text = "🔊 $w",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF3730A3),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Opciones interactivas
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
                            fontSize = 14.sp,
                            color = Color(0xFF1F2937),
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnswered) {
                            if (isThisCorrect) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Correcto", tint = Color(0xFF059669))
                            } else if (isThisSelected) {
                                Icon(Icons.Default.Cancel, contentDescription = "Incorrecto", tint = Color(0xFFDC2626))
                            }
                        }
                    }
                }
            }

            // RESPUESTA EXPLICADA Y AUDIO DE RETROALIMENTACIÓN
            AnimatedVisibility(visible = isAnswered) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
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
                                text = if (isUserCorrect) "✅ ¡Respuesta Correcta!" else "💡 Respuesta Correcta: ${exercise.options[exercise.correctIndex]}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isUserCorrect) Color(0xFF065F46) else Color(0xFF92400E)
                            )
                            IconButton(
                                onClick = onSpeakExplanationEs,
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
                            text = exercise.explanationEs,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PronunciationVoiceLabCard(
    challengesCount: Int,
    activeIndex: Int,
    challenge: com.example.viewmodel.AiEnglishPronunciationChallenge,
    isListeningMic: Boolean,
    isEvaluatingSpeech: Boolean,
    result: com.example.viewmodel.PronunciationEvaluationResult?,
    onSelectChallengeIndex: (Int) -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakTurtle: () -> Unit,
    onTapSingleWord: (String) -> Unit,
    onToggleMic: () -> Unit,
    onSpeakCoachFeedback: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Selector de frase de reto (1, 2, 3)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (i in 0 until challengesCount) {
                    val isSelected = i == activeIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) Color(0xFF047857) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectChallengeIndex(i) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "Reto de Voz #${i + 1}",
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "ESCUCHA Y PRONUNCIA EN VOZ ALTA",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF047857)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = challenge.targetEn,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "🗣️ ${challenge.phonetics}",
                color = Color(0xFF4F46E5),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "🇪🇸 ${challenge.spanishMeaning}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Botones para oír modelo normal o tortuga
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onSpeakNormal,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔊 Oír Normal", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                FilledTonalButton(
                    onClick = onSpeakTurtle,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFFEF3C7),
                        contentColor = Color(0xFF92400E)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("🐢 Oír Lento (Tortuga)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Palabras individuales tocables
            Text(
                text = "👆 Toca cualquier palabra para practicar su sonido exacto:",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            val words = remember(challenge.targetEn) {
                challenge.targetEn.split(Regex("\\s+")).filter { it.isNotBlank() }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                words.forEach { w ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF3F4F6),
                        border = BorderStroke(1.dp, Color(0xFFD1D5DB)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val cleanW = w.replace(Regex("[^A-Za-z0-9']"), "")
                                onTapSingleWord(cleanW.ifBlank { w })
                            }
                    ) {
                        Text(
                            text = "🔊 $w",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF1F2937),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 Consejo Fonético: ${challenge.focusTipEs}",
                    fontSize = 12.sp,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botón principal del Micrófono
            Button(
                onClick = onToggleMic,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListeningMic) Color(0xFFDC2626) else Color(0xFF059669)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("ai_english_mic_button")
            ) {
                Icon(
                    if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isListeningMic) "Escuchando en inglés... (Toca para detener)" else "🎙️ Grabar mi Pronunciación en Inglés",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }

            // Resultado de la Evaluación de Pronunciación por IA
            if (result != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (result.accuracyPercent >= 75) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                    border = BorderStroke(
                        1.5.dp,
                        if (result.accuracyPercent >= 75) Color(0xFF10B981) else Color(0xFFF59E0B)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Precisión Fonética: ${result.accuracyPercent}%",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = if (result.accuracyPercent >= 75) Color(0xFF065F46) else Color(0xFF92400E)
                            )
                            IconButton(
                                onClick = { onSpeakCoachFeedback(result.aiCoachFeedbackEs) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar evaluación",
                                    tint = Color(0xFF047857)
                                )
                            }
                        }

                        Text(
                            text = "Lo que se escuchó: “${result.spokenSentence}”",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = Color(0xFF374151)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Análisis palabra por palabra (toca una palabra para oírla):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF374151)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            result.matchedWords.forEach { (word, matched) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (matched) Color(0xFFD1FAE5) else Color(0xFFFEF3C7),
                                    border = BorderStroke(
                                        1.dp,
                                        if (matched) Color(0xFF10B981) else Color(0xFFF59E0B)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val clean = word.replace(Regex("[^A-Za-z0-9']"), "")
                                            onTapSingleWord(clean.ifBlank { word })
                                        }
                                ) {
                                    Text(
                                        text = if (matched) "✓ $word" else "🔊 $word",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (matched) Color(0xFF065F46) else Color(0xFF92400E),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isEvaluatingSpeech) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gemini IA está analizando tu pronunciación...", fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "🤖 Evaluación del Tutor IA:\n${result.aiCoachFeedbackEs}",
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
