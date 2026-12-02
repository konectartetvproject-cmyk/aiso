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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.viewmodel.AiLearnAnythingViewModel
import com.example.viewmodel.FeynmanEvaluationResult
import com.example.viewmodel.FeynmanVoiceChallenge
import com.example.viewmodel.InductiveExerciseItem
import com.example.viewmodel.InductiveTopicLesson
import com.example.viewmodel.TopicChatMessage
import java.util.Locale

// Paleta limpia sobre fondo blanco con alto contraste
private val BgPageWhite = Color(0xFFF8FAFC)
private val CardPureWhite = Color(0xFFFFFFFF)
private val TextNavyDark = Color(0xFF0F172A)
private val TextSlateBody = Color(0xFF334155)
private val TextSlateMuted = Color(0xFF64748B)
private val BorderSlateLight = Color(0xFFE2E8F0)
private val AccentIndigo = Color(0xFF4F46E5)
private val AccentIndigoSoft = Color(0xFFEEF2FF)
private val AccentIndigoBorder = Color(0xFFC7D2FE)
private val AccentEmerald = Color(0xFF059669)
private val AccentEmeraldSoft = Color(0xFFECFDF5)
private val AccentEmeraldBorder = Color(0xFFA7F3D0)
private val AccentAmber = Color(0xFFD97706)
private val AccentAmberSoft = Color(0xFFFFFBEB)
private val AccentAmberBorder = Color(0xFFFDE68A)

private enum class MicCaptureTarget {
    TOPIC_INPUT,
    AISO_CHALLENGE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiLearnAnythingScreen(
    onBack: () -> Unit,
    viewModel: AiLearnAnythingViewModel = viewModel()
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val topicInput by viewModel.topicInput.collectAsState()
    val selectedDepth by viewModel.selectedDepth.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingExercises by viewModel.isGeneratingExercises.collectAsState()
    val loadingStageText by viewModel.loadingStageText.collectAsState()
    val statusBannerMessage by viewModel.statusBannerMessage.collectAsState()
    val currentLesson by viewModel.currentLesson.collectAsState()
    val selectedAnswers by viewModel.selectedAnswers.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val chatInput by viewModel.chatInput.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val feynmanResult by viewModel.feynmanResult.collectAsState()
    val isEvaluatingFeynman by viewModel.isEvaluatingFeynman.collectAsState()

    var isSpeakingTts by remember { mutableStateOf(false) }
    var isListeningMic by remember { mutableStateOf(false) }
    var micTarget by remember { mutableStateOf(MicCaptureTarget.TOPIC_INPUT) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var aisoWrittenInput by rememberSaveable(currentLesson.topic) { mutableStateOf("") }

    // TextToSpeech para escuchar tanto la lección inductiva como cada ejercicio
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale("es", "ES")
                instance?.setSpeechRate(1.02f)
            }
        }
        instance
    }

    fun speakText(textToRead: String) {
        val cleanText = textToRead
            .replace("*", "")
            .replace("#", "")
            .replace("«", "")
            .replace("»", "")
            .trim()
        if (cleanText.isNotBlank()) {
            tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "ai_learn_anything_tts")
            isSpeakingTts = true
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        isSpeakingTts = false
    }

    // SpeechRecognizer para dictar tema o explicar en el Reto AISO
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer, tts) {
        val listener = object : RecognitionListener {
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
            }

            override fun onResults(results: Bundle?) {
                isListeningMic = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (spoken.isNotBlank()) {
                    when (micTarget) {
                        MicCaptureTarget.TOPIC_INPUT -> {
                            viewModel.updateTopicInput(spoken)
                            viewModel.generateTopicSession(
                                customTopic = spoken,
                                customDepth = selectedDepth
                            )
                        }
                        MicCaptureTarget.AISO_CHALLENGE -> {
                            aisoWrittenInput = spoken
                            viewModel.evaluateFeynmanVoiceExplanation(spoken)
                        }
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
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

    fun startMicCapture(target: MicCaptureTarget) {
        if (speechRecognizer == null) {
            Toast.makeText(
                context,
                "El reconocimiento de voz no está disponible en este dispositivo",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        stopSpeaking()
        micTarget = target
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (target == MicCaptureTarget.TOPIC_INPUT) {
                    "Di el tema que quieres aprender hoy..."
                } else {
                    "Explica el tema con tus propias palabras (Reto AISO)..."
                }
            )
        }
        try {
            speechRecognizer.startListening(intent)
            isListeningMic = true
        } catch (_: Exception) {
            isListeningMic = false
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startMicCapture(micTarget)
        } else {
            Toast.makeText(
                context,
                "Concede permiso de micrófono para usar tu voz con AISO IA",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestOrToggleMic(target: MicCaptureTarget) {
        if (isListeningMic) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            isListeningMic = false
            return
        }
        micTarget = target
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            startMicCapture(target)
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val quickFollowUpPrompts = remember(currentLesson.topic) {
        listOf(
            "Dame una analogía cotidiana sobre ${currentLesson.topic}",
            "¿Cuál es el error más común al entender ${currentLesson.topic}?",
            "Ponme un caso práctico real de ${currentLesson.topic}",
            "Explícamelo como si tuviera 10 años"
        )
    }

    val tabs = listOf(
        "✨ Todo",
        "🧠 Ejercicios (${selectedAnswers.size}/${currentLesson.exercises.size})",
        "🎙️ Reto AISO",
        "💬 Tutor IA"
    )

    Scaffold(
        containerColor = BgPageWhite,
        topBar = {
            Column(modifier = Modifier.background(CardPureWhite)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Aprende Lo Que Sea · AISO IA",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = TextNavyDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Paquetes de ejercicios listos al instante + Reto AISO",
                                fontSize = 11.sp,
                                color = AccentIndigo,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                stopSpeaking()
                                onBack()
                            },
                            modifier = Modifier.testTag("ai_learn_anything_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = TextNavyDark
                            )
                        }
                    },
                    actions = {
                        if (isSpeakingTts) {
                            IconButton(
                                onClick = { stopSpeaking() },
                                modifier = Modifier.testTag("ai_learn_anything_stop_tts_button")
                            ) {
                                Icon(
                                    Icons.Default.VolumeOff,
                                    contentDescription = "Detener voz",
                                    tint = Color(0xFFDC2626)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val fullAudioScript = buildString {
                                    append("Tema: ${currentLesson.topic}. ")
                                    append("Observación inicial: ${currentLesson.hookObservation}. ")
                                    append("Lección inductiva: ${currentLesson.generalInductiveLesson}. ")
                                    currentLesson.exercises.firstOrNull()?.let { firstEx ->
                                        append("Primer ejercicio inductivo: ${firstEx.inductiveTeachingBefore} ")
                                        append("Pregunta: ${firstEx.question}")
                                    }
                                }
                                speakText(fullAudioScript)
                            },
                            modifier = Modifier.testTag("ai_learn_anything_speak_lesson_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar lección en voz alta",
                                tint = AccentIndigo
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CardPureWhite,
                        titleContentColor = TextNavyDark
                    )
                )

                // Barra de pestañas fija arriba sobre fondo blanco limpio para cambiar al instante
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 16.dp,
                    containerColor = CardPureWhite,
                    contentColor = AccentIndigo,
                    divider = { HorizontalDivider(color = BorderSlateLight) }
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = title,
                                    fontWeight = if (selectedTab == idx) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (selectedTab == idx) AccentIndigo else TextSlateMuted
                                )
                            },
                            modifier = Modifier.testTag("ai_learn_anything_tab_$idx")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(BgPageWhite)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Si el usuario está en la pestaña "🧠 Ejercicios" (selectedTab == 1),
            // mostramos DIRECTO ARRIBA los paquetes de ejercicios listos y las tarjetas de ejercicios
            // sin poner la tarjeta larga de teoría encima.
            if (selectedTab == 1) {
                item {
                    ReadyExercisePacksSelectorCard(
                        currentTopic = currentLesson.topic,
                        suggestedTopics = viewModel.suggestedTopics,
                        isLoading = isLoading || isGeneratingExercises,
                        loadingStageText = loadingStageText,
                        onSelectTopicPack = { chosen ->
                            stopSpeaking()
                            viewModel.selectSuggestedTopic(chosen)
                        }
                    )
                }

                item {
                    InductiveExercisesHeader(
                        lesson = currentLesson,
                        selectedAnswers = selectedAnswers,
                        onReset = { viewModel.resetExercisesState() }
                    )
                }

                itemsIndexed(
                    items = currentLesson.exercises,
                    key = { _, item -> item.id }
                ) { index, exercise ->
                    InductiveExerciseCard(
                        number = index + 1,
                        exercise = exercise,
                        selectedOption = selectedAnswers[exercise.id],
                        onSelectOption = { optIndex ->
                            viewModel.selectExerciseOption(exercise.id, optIndex)
                        },
                        onSpeakInductiveTeaching = {
                            speakText("Enseñanza inductiva previa: ${exercise.inductiveTeachingBefore}")
                        },
                        onSpeakQuestion = {
                            speakText("${exercise.inductiveTeachingBefore}. Pregunta: ${exercise.question}")
                        },
                        onSpeakExplanation = {
                            speakText(exercise.explanation)
                        }
                    )
                }

                item {
                    GenerateMoreExercisesSection(
                        topic = currentLesson.topic,
                        isGenerating = isLoading || isGeneratingExercises,
                        onGenerateMore = {
                            stopSpeaking()
                            viewModel.generateMoreInductiveExercises()
                        },
                        onGoToAisoChallenge = {
                            selectedTab = 2
                        }
                    )
                }
            } else {
                // En las pestañas "✨ Todo" (0), "🎙️ Reto AISO" (2) y "💬 Tutor IA" (3):
                if (selectedTab == 0) {
                    item {
                        TopicSelectorWhiteHeroCard(
                            topicInput = topicInput,
                            onTopicInputChange = viewModel::updateTopicInput,
                            selectedDepth = selectedDepth,
                            depthLevels = viewModel.depthLevels,
                            onSelectDepth = viewModel::selectDepthLevel,
                            suggestedTopics = viewModel.suggestedTopics,
                            onSelectSuggestedTopic = { chosen ->
                                focusManager.clearFocus()
                                stopSpeaking()
                                viewModel.selectSuggestedTopic(chosen)
                            },
                            isListeningMic = isListeningMic && micTarget == MicCaptureTarget.TOPIC_INPUT,
                            onToggleMicTopic = { requestOrToggleMic(MicCaptureTarget.TOPIC_INPUT) },
                            isLoading = isLoading,
                            exercisesCount = currentLesson.exercises.size,
                            onGenerateLesson = {
                                focusManager.clearFocus()
                                stopSpeaking()
                                viewModel.generateTopicSession()
                            },
                            onOpenReadyExercises = {
                                selectedTab = 1
                            },
                            onOpenAisoChallenge = {
                                selectedTab = 2
                            }
                        )
                    }
                }

                if (isLoading || isGeneratingExercises) {
                    item {
                        InductiveLoadingProgressCard(
                            topic = topicInput.ifBlank { currentLesson.topic },
                            stageText = loadingStageText
                        )
                    }
                }

                if (!statusBannerMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AccentAmberSoft,
                            border = BorderStroke(1.dp, AccentAmberBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lightbulb,
                                    contentDescription = null,
                                    tint = AccentAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusBannerMessage.orEmpty(),
                                    fontSize = 12.sp,
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 1. Lección General Inductiva (solo en pestaña "✨ Todo")
                if (selectedTab == 0) {
                    item {
                        GeneralInductiveLessonCard(
                            lesson = currentLesson,
                            onSpeakLesson = {
                                speakText("${currentLesson.hookObservation}. ${currentLesson.generalInductiveLesson}")
                            },
                            onOpenExercisesTab = {
                                selectedTab = 1
                            }
                        )
                    }

                    // Ejercicios también visibles en la vista completa "✨ Todo"
                    item {
                        InductiveExercisesHeader(
                            lesson = currentLesson,
                            selectedAnswers = selectedAnswers,
                            onReset = { viewModel.resetExercisesState() }
                        )
                    }

                    itemsIndexed(
                        items = currentLesson.exercises,
                        key = { _, item -> item.id }
                    ) { index, exercise ->
                        InductiveExerciseCard(
                            number = index + 1,
                            exercise = exercise,
                            selectedOption = selectedAnswers[exercise.id],
                            onSelectOption = { optIndex ->
                                viewModel.selectExerciseOption(exercise.id, optIndex)
                            },
                            onSpeakInductiveTeaching = {
                                speakText("Enseñanza inductiva previa: ${exercise.inductiveTeachingBefore}")
                            },
                            onSpeakQuestion = {
                                speakText("${exercise.inductiveTeachingBefore}. Pregunta: ${exercise.question}")
                            },
                            onSpeakExplanation = {
                                speakText(exercise.explanation)
                            }
                        )
                    }

                    item {
                        GenerateMoreExercisesSection(
                            topic = currentLesson.topic,
                            isGenerating = isLoading || isGeneratingExercises,
                            onGenerateMore = {
                                stopSpeaking()
                                viewModel.generateMoreInductiveExercises()
                            },
                            onGoToAisoChallenge = {
                                selectedTab = 2
                            }
                        )
                    }
                }

                // 2. Reto AISO (Voz y Texto con Método AISO) en Todo (0) y en Reto AISO (2)
                if (selectedTab == 0 || selectedTab == 2) {
                    if (selectedTab == 2) {
                        item {
                            ReadyExercisePacksSelectorCard(
                                currentTopic = currentLesson.topic,
                                suggestedTopics = viewModel.suggestedTopics,
                                isLoading = isLoading,
                                loadingStageText = loadingStageText,
                                onSelectTopicPack = { chosen ->
                                    stopSpeaking()
                                    viewModel.selectSuggestedTopic(chosen)
                                }
                            )
                        }
                    }

                    item {
                        AisoChallengeLabCard(
                            topic = currentLesson.topic,
                            challenge = currentLesson.feynmanChallenge,
                            writtenText = aisoWrittenInput,
                            onWrittenTextChange = { aisoWrittenInput = it },
                            isListeningMic = isListeningMic && micTarget == MicCaptureTarget.AISO_CHALLENGE,
                            isEvaluating = isEvaluatingFeynman,
                            result = feynmanResult,
                            onToggleMic = { requestOrToggleMic(MicCaptureTarget.AISO_CHALLENGE) },
                            onEvaluateWritten = {
                                focusManager.clearFocus()
                                if (aisoWrittenInput.isNotBlank()) {
                                    viewModel.evaluateFeynmanVoiceExplanation(aisoWrittenInput)
                                }
                            },
                            onSpeakPrompt = { speakText(currentLesson.feynmanChallenge.promptQuestion) },
                            onSpeakModelAnswer = { speakText(currentLesson.feynmanChallenge.modelSimpleAnswer) },
                            onSpeakFeedback = { fb -> speakText(fb) }
                        )
                    }
                }

                // 3. Chat Socrático con el Tutor IA en Todo (0) y en Tutor IA (3)
                if (selectedTab == 0 || selectedTab == 3) {
                    item {
                        InteractiveTopicChatSection(
                            topic = currentLesson.topic,
                            quickPrompts = quickFollowUpPrompts,
                            messages = chatMessages,
                            inputText = chatInput,
                            onInputChange = viewModel::updateChatInput,
                            isChatLoading = isChatLoading,
                            onSendPrompt = { promptText ->
                                focusManager.clearFocus()
                                viewModel.sendTopicQuestion(promptText)
                            },
                            onSpeakMessage = { msg -> speakText(msg) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

/**
 * Selector rápido de paquetes de ejercicios listos al instante (0 ms) que aparece
 * arriba del todo en la pestaña "🧠 Ejercicios" y en "🎙️ Reto AISO".
 */
@Composable
private fun ReadyExercisePacksSelectorCard(
    currentTopic: String,
    suggestedTopics: List<String>,
    isLoading: Boolean,
    loadingStageText: String,
    onSelectTopicPack: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BorderSlateLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color = AccentIndigoSoft,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "PAQUETES DE EJERCICIOS LISTOS AL INSTANTE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentIndigo
                        )
                        Text(
                            text = "Tema activo: $currentTopic",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextNavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Toca cualquier paquete para abrir sus 4 ejercicios interactivos sin esperar carga:",
                fontSize = 11.sp,
                color = TextSlateMuted,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestedTopics) { topic ->
                    val isSelected = currentTopic.equals(topic, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) AccentIndigo else BgPageWhite,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AccentIndigo else BorderSlateLight
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTopicPack(topic) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Quiz,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else AccentIndigo,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = topic,
                                color = if (isSelected) Color.White else TextNavyDark,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (isLoading && loadingStageText.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = AccentIndigo
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = loadingStageText,
                        fontSize = 11.sp,
                        color = AccentIndigo,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta principal con diseño blanco limpio de alto contraste para elegir o escribir
 * cualquier tema y saltar directo a los Ejercicios o al Reto AISO.
 */
@Composable
private fun TopicSelectorWhiteHeroCard(
    topicInput: String,
    onTopicInputChange: (String) -> Unit,
    selectedDepth: String,
    depthLevels: List<String>,
    onSelectDepth: (String) -> Unit,
    suggestedTopics: List<String>,
    onSelectSuggestedTopic: (String) -> Unit,
    isListeningMic: Boolean,
    onToggleMicTopic: () -> Unit,
    isLoading: Boolean,
    exercisesCount: Int,
    onGenerateLesson: () -> Unit,
    onOpenReadyExercises: () -> Unit,
    onOpenAisoChallenge: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BorderSlateLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AccentIndigoSoft,
                        border = BorderStroke(1.dp, AccentIndigoBorder),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Psychology,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "APRENDIZAJE INDUCTIVO + MÉTODO AISO",
                            color = AccentIndigo,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "¿Qué tema quieres dominar hoy?",
                            color = TextNavyDark,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Botones de acceso rápido a Ejercicios Listos y Reto AISO
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenReadyExercises,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AccentEmeraldSoft,
                        contentColor = AccentEmerald
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ver $exercisesCount Ejercicios Listos",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onOpenAisoChallenge,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = AccentIndigoSoft,
                        contentColor = AccentIndigo
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ir al Reto AISO",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Buscador / entrada de cualquier tema con micrófono integrado
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = onTopicInputChange,
                    placeholder = {
                        Text(
                            "Escribe cualquier tema (ej. Física Cuántica, Oratoria, Finanzas...)",
                            color = TextSlateMuted,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onGenerateLesson() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextNavyDark,
                        unfocusedTextColor = TextNavyDark,
                        focusedContainerColor = BgPageWhite,
                        unfocusedContainerColor = BgPageWhite,
                        focusedBorderColor = AccentIndigo,
                        unfocusedBorderColor = BorderSlateLight,
                        cursorColor = AccentIndigo
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_learn_anything_topic_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = onToggleMicTopic,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListeningMic) Color(0xFFDC2626) else AccentIndigoSoft,
                        contentColor = if (isListeningMic) Color.White else AccentIndigo
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_learn_anything_mic_topic_button")
                ) {
                    Icon(
                        if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Dictar tema por voz"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Selector de nivel de profundidad
            Text(
                text = "Nivel de profundidad:",
                color = TextSlateBody,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                depthLevels.forEach { level ->
                    val isSelected = selectedDepth == level
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectDepth(level) },
                        label = {
                            Text(
                                text = level,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentIndigo,
                            selectedLabelColor = Color.White,
                            containerColor = BgPageWhite,
                            labelColor = TextSlateBody
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = BorderSlateLight,
                            selectedBorderColor = AccentIndigo
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Paquetes de temas sugeridos (carga instantánea 0 ms)
            Text(
                text = "Paquetes instantáneos con ejercicios listos (0 ms):",
                color = TextSlateBody,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestedTopics) { suggestion ->
                    val isCurrent = topicInput.equals(suggestion, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isCurrent) AccentIndigoSoft else BgPageWhite,
                        border = BorderStroke(1.dp, if (isCurrent) AccentIndigo else BorderSlateLight),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectSuggestedTopic(suggestion) }
                    ) {
                        Text(
                            text = suggestion,
                            color = if (isCurrent) AccentIndigo else TextNavyDark,
                            fontSize = 12.sp,
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onGenerateLesson,
                enabled = !isLoading && topicInput.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentIndigo,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_learn_anything_generate_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Personalizando tema con AISO IA...",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Generar Lección + Ejercicios con AISO IA",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun InductiveLoadingProgressCard(
    topic: String,
    stageText: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        border = BorderStroke(1.dp, AccentIndigoBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = AccentIndigo
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stageText.ifBlank { "AISO IA está preparando «$topic»..." },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = TextNavyDark
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AccentIndigo,
                trackColor = AccentIndigoSoft
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Mientras tanto ya puedes resolver los ejercicios interactivos listos abajo.",
                fontSize = 11.sp,
                color = TextSlateMuted
            )
        }
    }
}

@Composable
private fun GeneralInductiveLessonCard(
    lesson: InductiveTopicLesson,
    onSpeakLesson: () -> Unit,
    onOpenExercisesTab: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BorderSlateLight),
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
                        color = AccentIndigoSoft,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.School,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "LECCIÓN INDUCTIVA · ${lesson.depthLevel.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentIndigo
                        )
                        Text(
                            text = lesson.topic,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = TextNavyDark
                        )
                    }
                }
                IconButton(onClick = onSpeakLesson) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar lección inductiva",
                        tint = AccentIndigo
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Paso 1: Observación Concreta
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AccentAmberSoft,
                border = BorderStroke(1.dp, AccentAmberBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🔍 1. OBSERVACIÓN EN LA REALIDAD (CASO CONCRETO)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF92400E)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lesson.hookObservation,
                        fontSize = 13.sp,
                        color = TextNavyDark,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Paso 2: Descubrimiento de la Regla General
            Text(
                text = "🧠 2. DESCUBRIMIENTO DEL PRINCIPIO GENERAL",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentIndigo
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = lesson.generalInductiveLesson,
                fontSize = 13.sp,
                color = TextSlateBody,
                lineHeight = 19.sp
            )

            if (lesson.corePrinciples.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BgPageWhite,
                    border = BorderStroke(1.dp, BorderSlateLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "📌 PRINCIPIOS CLAVE QUE APLICARÁS EN LOS EJERCICIOS:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentIndigo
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
                                    color = AccentIndigo
                                )
                                Text(
                                    text = principle,
                                    fontSize = 12.sp,
                                    color = TextNavyDark,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenExercisesTab,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AccentIndigo),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Quiz, contentDescription = null, tint = AccentIndigo, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Abrir Modo Solo Ejercicios (${lesson.exercises.size} listos)",
                    color = AccentIndigo,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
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
    val total = lesson.exercises.size.coerceAtLeast(1)
    val answered = selectedAnswers.size
    val correct = lesson.exercises.count { ex -> selectedAnswers[ex.id] == ex.correctIndex }
    val progress = (answered.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardPureWhite,
        border = BorderStroke(1.5.dp, AccentEmeraldBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EJERCICIOS INTERACTIVOS · ${lesson.topic.uppercase()}",
                        fontWeight = FontWeight.ExtraBold,
                        color = AccentEmerald,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Explicación paso a paso al elegir cada respuesta · Aciertos: $correct/${lesson.exercises.size}",
                        color = TextNavyDark,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
                if (answered > 0) {
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AccentEmerald),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reiniciar", fontSize = 12.sp, color = AccentEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AccentEmerald,
                trackColor = AccentEmeraldSoft
            )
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
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = if (isAnswered) 1.5.dp else 1.dp,
            color = when {
                !isAnswered -> BorderSlateLight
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
                    color = AccentIndigoSoft,
                    border = BorderStroke(1.dp, AccentIndigoBorder)
                ) {
                    Text(
                        text = "Ejercicio #$number · ${exercise.conceptTitle}",
                        fontWeight = FontWeight.ExtraBold,
                        color = AccentIndigo,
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
                        tint = AccentIndigo
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // CÁPSULA DE ENSEÑANZA INDUCTIVA PREVIA AL EJERCICIO
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AccentAmberSoft,
                border = BorderStroke(1.dp, AccentAmberBorder),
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
                                tint = AccentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PISTA INDUCTIVA PREVIA (OBSERVA Y DEDUCE)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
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
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Oír pista", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = exercise.inductiveTeachingBefore,
                        fontSize = 13.sp,
                        color = TextNavyDark,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // LA PREGUNTA INTERACTIVA
            Text(
                text = "ELIGE TU RESPUESTA PARA VER LA EXPLICACIÓN PASO A PASO:",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentIndigo
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = exercise.question,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = TextNavyDark,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Opciones de respuesta (permite tocar o cambiar para explorar pero marca inmediatamente la explicación)
            exercise.options.forEachIndexed { optIdx, optionText ->
                val isThisSelected = selectedOption == optIdx
                val isThisCorrect = optIdx == exercise.correctIndex

                val bgColor = when {
                    !isAnswered -> BgPageWhite
                    isThisCorrect -> Color(0xFFD1FAE5)
                    isThisSelected && !isThisCorrect -> Color(0xFFFEE2E2)
                    else -> BgPageWhite
                }

                val borderColor = when {
                    !isAnswered -> BorderSlateLight
                    isThisCorrect -> Color(0xFF10B981)
                    isThisSelected -> Color(0xFFEF4444)
                    else -> BorderSlateLight
                }

                val optionLetter = ('A' + optIdx)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectOption(optIdx) }
                        .testTag("ai_learn_anything_ex_${number}_opt_$optIdx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isAnswered && isThisCorrect -> AccentEmerald
                                    isAnswered && isThisSelected -> Color(0xFFDC2626)
                                    else -> AccentIndigoSoft
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = optionLetter.toString(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isAnswered && (isThisCorrect || isThisSelected)) Color.White else AccentIndigo
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = optionText,
                                fontWeight = if (isThisCorrect && isAnswered) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = TextNavyDark,
                                lineHeight = 18.sp
                            )
                        }
                        if (isAnswered) {
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isThisCorrect) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Correcto",
                                    tint = AccentEmerald
                                )
                            } else if (isThisSelected) {
                                Icon(
                                    Icons.Default.Cancel,
                                    contentDescription = "Incorrecto",
                                    tint = Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                }
            }

            // EXPLICACIÓN PASO A PASO INMEDIATA AL ELEGIR RESPUESTA
            AnimatedVisibility(visible = isAnswered) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isUserCorrect) AccentEmeraldSoft else AccentAmberSoft,
                    border = BorderStroke(
                        1.5.dp,
                        if (isUserCorrect) Color(0xFF10B981) else Color(0xFFF59E0B)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isUserCorrect) {
                                    "✅ ¡Deducción Correcta! Explicación paso a paso:"
                                } else {
                                    "💡 Respuesta Correcta (${('A' + exercise.correctIndex)}): Explicación paso a paso"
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
                                    contentDescription = "Escuchar explicación paso a paso",
                                    tint = if (isUserCorrect) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = exercise.explanation,
                            fontSize = 13.sp,
                            color = TextNavyDark,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerateMoreExercisesSection(
    topic: String,
    isGenerating: Boolean,
    onGenerateMore: () -> Unit,
    onGoToAisoChallenge: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onGenerateMore,
            enabled = !isGenerating,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentIndigo,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("ai_learn_anything_more_exercises_button")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isGenerating) {
                    "Generando nuevos ejercicios..."
                } else {
                    "Generar +4 Nuevos Ejercicios de «$topic»"
                },
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onGoToAisoChallenge,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, AccentEmerald),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = AccentEmerald)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Practicar ahora en el Reto AISO (Voz o Texto)",
                color = AccentEmerald,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
    }
}

/**
 * Tarjeta del Reto AISO (antes llamado Reto Feynman).
 * Permite evaluar la explicación del usuario tanto por VOZ con micrófono como ESCRIBIENDO TEXTO,
 * midiendo Claridad, Ejemplo/Historia y Estructura con el Método AISO.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AisoChallengeLabCard(
    topic: String,
    challenge: FeynmanVoiceChallenge,
    writtenText: String,
    onWrittenTextChange: (String) -> Unit,
    isListeningMic: Boolean,
    isEvaluating: Boolean,
    result: FeynmanEvaluationResult?,
    onToggleMic: () -> Unit,
    onEvaluateWritten: () -> Unit,
    onSpeakPrompt: () -> Unit,
    onSpeakModelAnswer: () -> Unit,
    onSpeakFeedback: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.5.dp, AccentEmeraldBorder),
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
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AccentEmeraldSoft,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RETO AISO · CLARIDAD, EJEMPLO Y ESTRUCTURA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentEmerald
                        )
                        Text(
                            text = "Demuestra tu dominio con el Método AISO",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = TextNavyDark
                        )
                    }
                }
                IconButton(
                    onClick = onSpeakPrompt,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar Reto AISO",
                        tint = AccentEmerald
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Los 3 pilares del Método AISO que se evalúan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AisoPillarBadge(
                    number = "1",
                    title = "Concepto Claro",
                    modifier = Modifier.weight(1f)
                )
                AisoPillarBadge(
                    number = "2",
                    title = "Ejemplo / Historia",
                    modifier = Modifier.weight(1f)
                )
                AisoPillarBadge(
                    number = "3",
                    title = "Aplicación Real",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = challenge.promptQuestion,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = TextNavyDark,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AccentAmberSoft,
                border = BorderStroke(1.dp, AccentAmberBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 Guía del Método AISO: ${challenge.guidingHint}",
                    fontSize = 12.sp,
                    color = Color(0xFF92400E),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Conceptos clave a conectar en tu Reto AISO:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSlateMuted
            )
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                challenge.keyConcepts.forEach { concept ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentEmeraldSoft,
                        border = BorderStroke(1.dp, AccentEmeraldBorder)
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

            // OPCIÓN 1: Evaluar por VOZ con Micrófono
            Button(
                onClick = onToggleMic,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListeningMic) Color(0xFFDC2626) else AccentEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_learn_anything_feynman_mic_button")
            ) {
                Icon(
                    if (isListeningMic) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isListeningMic) {
                        "Escuchando tu Reto AISO... (Toca para terminar)"
                    } else {
                        "🎙️ Realizar Reto AISO con mi Voz"
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // OPCIÓN 2: Evaluar ESCRIBIENDO TEXTO
            OutlinedTextField(
                value = writtenText,
                onValueChange = onWrittenTextChange,
                placeholder = {
                    Text(
                        "O escribe aquí tu explicación de «$topic» con un ejemplo sencillo...",
                        fontSize = 13.sp,
                        color = TextSlateMuted
                    )
                },
                minLines = 3,
                maxLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextNavyDark,
                    unfocusedTextColor = TextNavyDark,
                    focusedContainerColor = BgPageWhite,
                    unfocusedContainerColor = BgPageWhite,
                    focusedBorderColor = AccentIndigo,
                    unfocusedBorderColor = BorderSlateLight
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_learn_anything_aiso_text_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onEvaluateWritten,
                enabled = writtenText.isNotBlank() && !isEvaluating,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentIndigo,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_learn_anything_aiso_evaluate_text_button")
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Evaluar mi Explicación Escrita con Método AISO",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            TextButton(onClick = onSpeakModelAnswer) {
                Icon(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = AccentIndigo,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "🔊 Oír ejemplo de explicación modelo AISO",
                    fontSize = 12.sp,
                    color = AccentIndigo,
                    fontWeight = FontWeight.Bold
                )
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AccentEmeraldSoft,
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
                                text = "Puntuación Reto AISO: ${result.clarityScorePercent}%",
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
                                    contentDescription = "Escuchar evaluación AISO",
                                    tint = AccentEmerald
                                )
                            }
                        }

                        Text(
                            text = "Tu explicación evaluada: “${result.spokenText}”",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = TextSlateBody
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (isEvaluating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentEmerald
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "AISO IA está perfeccionando tu evaluación...",
                                    fontSize = 12.sp,
                                    color = TextNavyDark
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        Text(
                            text = "🤖 Evaluación AISO IA (Claridad, Ejemplo y Estructura):\n${result.aiFeedback}",
                            fontSize = 13.sp,
                            color = TextNavyDark,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AisoPillarBadge(
    number: String,
    title: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BgPageWhite,
        border = BorderStroke(1.dp, BorderSlateLight),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = AccentEmeraldSoft,
                modifier = Modifier.size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = number,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AccentEmerald
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = TextNavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        colors = CardDefaults.cardColors(containerColor = CardPureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BorderSlateLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AccentIndigoSoft,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Forum,
                            contentDescription = null,
                            tint = AccentIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Tutor AISO IA sobre «$topic»",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = TextNavyDark
                    )
                    Text(
                        text = "Pregunta cualquier duda o pide ejemplos adicionales al instante",
                        fontSize = 11.sp,
                        color = TextSlateMuted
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
                        color = AccentIndigoSoft,
                        border = BorderStroke(1.dp, AccentIndigoBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !isChatLoading) { onSendPrompt(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = AccentIndigo,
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
                            color = if (msg.isUser) AccentIndigo else BgPageWhite,
                            border = if (msg.isUser) null else BorderStroke(1.dp, BorderSlateLight),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.text,
                                    fontSize = 13.sp,
                                    color = if (msg.isUser) Color.White else TextNavyDark,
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
                                                tint = AccentIndigo
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Oír",
                                                fontSize = 11.sp,
                                                color = AccentIndigo,
                                                fontWeight = FontWeight.Bold
                                            )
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
                        Text(
                            "Pregunta tu duda sobre $topic...",
                            fontSize = 13.sp,
                            color = TextSlateMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) onSendPrompt(inputText)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextNavyDark,
                        unfocusedTextColor = TextNavyDark,
                        focusedContainerColor = BgPageWhite,
                        unfocusedContainerColor = BgPageWhite,
                        focusedBorderColor = AccentIndigo,
                        unfocusedBorderColor = BorderSlateLight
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
                        containerColor = AccentIndigo,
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
