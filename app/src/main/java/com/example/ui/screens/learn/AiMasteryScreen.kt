package com.example.ui.screens.learn

import android.Manifest
import android.content.ClipData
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.AiMasteryViewModel
import com.example.viewmodel.AiMentorChatMessage
import com.example.viewmodel.AiPersonalizedCourse
import com.example.viewmodel.AiPitchEvaluation
import com.example.viewmodel.AiStudioExercise
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMasteryScreen(
    onBack: () -> Unit,
    viewModel: AiMasteryViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val userRole by viewModel.userRole.collectAsState()
    val userGoal by viewModel.userGoal.collectAsState()
    val selectedLevel by viewModel.selectedLevel.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingMoreExercises by viewModel.isGeneratingMoreExercises.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val isEvaluatingPitch by viewModel.isEvaluatingPitch.collectAsState()
    val currentCourse by viewModel.currentCourse.collectAsState()
    val selectedAnswers by viewModel.selectedAnswers.collectAsState()
    val mentorChatMessages by viewModel.mentorChatMessages.collectAsState()
    val pitchEvaluation by viewModel.pitchEvaluation.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var isQuestionnaireExpanded by remember { mutableStateOf(true) }
    var chatInput by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }

    // TextToSpeech en Español
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = engine?.setLanguage(Locale("es", "ES"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine?.setLanguage(Locale.getDefault())
                }
                isTtsReady = true
            }
        }
        ttsEngine = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakSpanish(text: String, slowMode: Boolean = false) {
        val engine = ttsEngine ?: return
        if (!isTtsReady) {
            Toast.makeText(context, "Preparando voz en español...", Toast.LENGTH_SHORT).show()
            return
        }
        engine.setLanguage(Locale("es", "ES"))
        engine.setSpeechRate(if (slowMode) 0.76f else 1.0f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ai_mastery_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        ttsEngine?.stop()
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(
            context,
            "¡Prompt Maestro copiado al portapapeles! Listo para usar en AI Studio.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // SpeechRecognizer en Español para el Pitch de tu App IA (Método Feynman)
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isRecordingVoice = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isRecordingVoice = false
            }
            override fun onError(error: Int) {
                isRecordingVoice = false
                Toast.makeText(
                    context,
                    "No se detectó tu voz. Toca el micrófono y presenta tu idea de app o web con IA.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            override fun onResults(results: Bundle?) {
                isRecordingVoice = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.evaluateAiPitchSpeech(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
        speechRecognizer?.setRecognitionListener(listener)
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startVoiceRecording() {
        if (speechRecognizer == null) {
            Toast.makeText(
                context,
                "El reconocimiento de voz no está disponible en este dispositivo.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        stopSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Presenta tu proyecto con AI Studio...")
        }
        try {
            speechRecognizer.startListening(intent)
            isRecordingVoice = true
        } catch (e: Exception) {
            isRecordingVoice = false
            Toast.makeText(context, "Error al iniciar el micrófono.", Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            Toast.makeText(
                context,
                "Permiso de micrófono necesario para evaluar tu Pitch.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestOrStartVoiceRecording() {
        if (isRecordingVoice) {
            speechRecognizer?.stopListening()
            isRecordingVoice = false
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val tabs = listOf(
        "🚀 Tu Ruta IA",
        "🧠 Retos AI Studio",
        "💬 Mentor AI Studio",
        "🎙️ Tu Pitch IA"
    )

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Aprende sobre IA & AI Studio",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Crea Apps Android, Sitios Web y Herramientas a tu medida",
                            fontSize = 11.sp,
                            color = Color(0xFF67E8F9),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            stopSpeaking()
                            onBack()
                        },
                        modifier = Modifier.testTag("ai_mastery_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            speakSpanish(
                                "${currentCourse.customTitle}. ${currentCourse.powerOfAiStudioLesson}",
                                slowMode = false
                            )
                        },
                        modifier = Modifier.testTag("ai_mastery_top_speak_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar lección de IA",
                            tint = Color(0xFF67E8F9)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F172A)
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. CUESTIONARIO PERSONALIZADO: LO QUE HACES Y LO QUE TE GUSTARÍA CREAR CON IA
            item {
                AiProfileQuestionnaireCard(
                    userRole = userRole,
                    onRoleChange = viewModel::updateUserRole,
                    suggestedRoles = viewModel.suggestedRoles,
                    userGoal = userGoal,
                    onGoalChange = viewModel::updateUserGoal,
                    suggestedGoals = viewModel.suggestedGoals,
                    experienceLevels = viewModel.experienceLevels,
                    selectedLevel = selectedLevel,
                    onSelectLevel = viewModel::selectExperienceLevel,
                    isExpanded = isQuestionnaireExpanded,
                    onToggleExpand = { isQuestionnaireExpanded = !isQuestionnaireExpanded },
                    isLoading = isLoading,
                    onGeneratePersonalizedCourse = {
                        focusManager.clearFocus()
                        stopSpeaking()
                        viewModel.generatePersonalizedAiCourse()
                    }
                )
            }

            // 2. PESTAÑAS MODULARES (4 MÓDULOS)
            item {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = Color(0xFF0F172A),
                    edgePadding = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            modifier = Modifier.testTag("ai_mastery_tab_$index"),
                            text = {
                                Text(
                                    text = title,
                                    fontWeight = if (selectedTab == index) FontWeight.ExtraBold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFF38BDF8))
                            Text(
                                text = "Diseñando tu clase personalizada de AI Studio...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Adaptando ejemplos, arquitectura de prompts y ejercicios para tu rol como $userRole.",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                when (selectedTab) {
                    0 -> {
                        item {
                            AiRouteLessonTabContent(
                                course = currentCourse,
                                onSpeakNormal = { text -> speakSpanish(text, slowMode = false) },
                                onSpeakSlow = { text -> speakSpanish(text, slowMode = true) },
                                onStopAudio = { stopSpeaking() },
                                onCopyMasterPrompt = { promptText ->
                                    copyToClipboard("Prompt Maestro AI Studio", promptText)
                                },
                                onGoToExercises = { selectedTab = 1 }
                            )
                        }
                    }
                    1 -> {
                        item {
                            AiStudioExercisesTabContent(
                                course = currentCourse,
                                selectedAnswers = selectedAnswers,
                                isGeneratingMore = isGeneratingMoreExercises,
                                onSelectOption = viewModel::selectExerciseAnswer,
                                onResetExercises = viewModel::resetExercises,
                                onGenerateMore = viewModel::generateMoreAiExercises,
                                onSpeakText = { text, slow -> speakSpanish(text, slow) }
                            )
                        }
                    }
                    2 -> {
                        item {
                            AiStudioMentorChatTabContent(
                                courseTitle = currentCourse.customTitle,
                                quickQuestions = viewModel.quickArchitectQuestions,
                                messages = mentorChatMessages,
                                chatInput = chatInput,
                                isChatLoading = isChatLoading,
                                onChatInputChange = { chatInput = it },
                                onSendMessage = { msg ->
                                    focusManager.clearFocus()
                                    viewModel.sendArchitectChatMessage(msg)
                                    chatInput = ""
                                },
                                onSpeakText = { text -> speakSpanish(text, slowMode = false) }
                            )
                        }
                    }
                    3 -> {
                        item {
                            AiPitchFeynmanTabContent(
                                course = currentCourse,
                                isRecordingVoice = isRecordingVoice,
                                isEvaluatingPitch = isEvaluatingPitch,
                                evaluation = pitchEvaluation,
                                onToggleMic = { requestOrStartVoiceRecording() },
                                onClearResult = viewModel::clearPitchEvaluation,
                                onSpeakText = { text, slow -> speakSpanish(text, slow) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProfileQuestionnaireCard(
    userRole: String,
    onRoleChange: (String) -> Unit,
    suggestedRoles: List<String>,
    userGoal: String,
    onGoalChange: (String) -> Unit,
    suggestedGoals: List<String>,
    experienceLevels: List<String>,
    selectedLevel: String,
    onSelectLevel: (String) -> Unit,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    isLoading: Boolean,
    onGeneratePersonalizedCourse: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0F172A), Color(0xFF0284C7))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF67E8F9),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Personaliza tu Enseñanza de AI Studio",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Cuéntanos qué haces y qué quieres crear (Apps, Sitios Web, IA)",
                            fontSize = 12.sp,
                            color = Color(0xFF475569)
                        )
                    }
                }
                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expandir o contraer cuestionario",
                        tint = Color(0xFF0284C7)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // PREGUNTA 1: ¿A QUÉ TE DEDICAS?
                    Text(
                        text = "1. ¿A qué te dedicas o cuál es tu actividad actual?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(suggestedRoles) { roleChip ->
                            val cleanChip = roleChip.replace(Regex("^[💼🎓🎤💻🏥🎨]+\\s*"), "")
                            val isSelected = userRole.equals(cleanChip, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onRoleChange(roleChip) },
                                label = {
                                    Text(
                                        text = roleChip,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0284C7),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = userRole,
                        onValueChange = onRoleChange,
                        label = { Text("Tu profesión, oficio o área de estudio") },
                        placeholder = { Text("Ej. Abogado, Profesor, Comerciante, Creador...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_mastery_role_input")
                    )

                    // PREGUNTA 2: ¿QUÉ TE GUSTARÍA HACER O CREAR CON IA?
                    Text(
                        text = "2. ¿Qué te gustaría crear o lograr con AI Studio?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(suggestedGoals) { goalChip ->
                            val cleanGoal = goalChip.replace(Regex("^[📱🌐🤖📈📚]+\\s*"), "")
                            val isSelected = userGoal.equals(cleanGoal, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onGoalChange(goalChip) },
                                label = {
                                    Text(
                                        text = goalChip,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0F172A),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = userGoal,
                        onValueChange = onGoalChange,
                        label = { Text("¿Qué App, Sitio Web o herramienta te gustaría crear?") },
                        placeholder = { Text("Ej. Una app para mis clientes con citas y tutor IA...") },
                        singleLine = false,
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onGeneratePersonalizedCourse() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_mastery_goal_input")
                    )

                    // PREGUNTA 3: NIVEL DE EXPERIENCIA
                    Text(
                        text = "3. Tu experiencia actual creando con IA:",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(experienceLevels) { level ->
                            val isSelected = level == selectedLevel
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectLevel(level) },
                                label = {
                                    Text(
                                        text = level,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF4338CA),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Button(
                        onClick = onGeneratePersonalizedCourse,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ai_mastery_generate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Generar mi Clase Personalizada de AI Studio",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiRouteLessonTabContent(
    course: AiPersonalizedCourse,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onStopAudio: () -> Unit,
    onCopyMasterPrompt: (String) -> Unit,
    onGoToExercises: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1. Lección Principal sobre el Poder de AI Studio para su perfil
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0284C7).copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8))
                ) {
                    Text(
                        text = "CLASE PERSONALIZADA • ${course.experienceLevel.uppercase()}",
                        color = Color(0xFF67E8F9),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = course.customTitle,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    color = Color.White,
                    lineHeight = 24.sp
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                Text(
                    text = "⚡ EL PODER DE AI STUDIO APLICADO A LO QUE HACES:",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = Color(0xFF38BDF8)
                )

                Text(
                    text = course.powerOfAiStudioLesson,
                    fontSize = 14.sp,
                    color = Color(0xFFE2E8F0),
                    lineHeight = 21.sp
                )

                // Controles TextToSpeech en español: Normal y Pausado
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fullAudioScript = buildString {
                        append(course.customTitle).append(". ")
                        append(course.powerOfAiStudioLesson).append(". ")
                        append("Tus tres pasos para construirlo en AI Studio: ")
                        course.stepByStepBlueprint.forEachIndexed { idx, step ->
                            append("Paso ${idx + 1}: $step. ")
                        }
                    }

                    Button(
                        onClick = { onSpeakNormal(fullAudioScript) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Audio Normal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onSpeakSlow(fullAudioScript) },
                        border = BorderStroke(1.dp, Color(0xFF67E8F9)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = Color(0xFF67E8F9),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pausado",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF67E8F9)
                        )
                    }

                    IconButton(onClick = onStopAudio) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = "Detener audio",
                            tint = Color(0xFFF87171)
                        )
                    }
                }
            }
        }

        // 2. Hoja de Ruta de 3 Pasos en AI Studio
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeveloperMode,
                        contentDescription = null,
                        tint = Color(0xFF0284C7)
                    )
                    Text(
                        text = "Tus 3 Pasos para Crear tu App o Web en AI Studio",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color(0xFF0F172A)
                    )
                }

                course.stepByStepBlueprint.forEachIndexed { index, step ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0284C7)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                text = step,
                                fontSize = 13.sp,
                                color = Color(0xFF0F172A),
                                lineHeight = 19.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakNormal(step) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar paso",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Tarjeta de Prompt Maestro Personalizado listo para copiar y usar en AI Studio
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
            border = BorderStroke(1.5.dp, Color(0xFF818CF8)),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = Color(0xFFFDE047)
                        )
                        Text(
                            text = "Tu Prompt Maestro para AI Studio",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = { onSpeakNormal(course.masterPromptTemplate) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar prompt maestro",
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "Copia esta plantilla diseñada a tu medida y pégala en AI Studio para que construya tu proyecto paso a paso:",
                    fontSize = 12.sp,
                    color = Color(0xFFC7D2FE)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.dp, Color(0xFF4338CA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = course.masterPromptTemplate,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFE0E7FF),
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onCopyMasterPrompt(course.masterPromptTemplate) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Copiar Prompt Maestro",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = onGoToExercises,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Practicar Retos",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiStudioExercisesTabContent(
    course: AiPersonalizedCourse,
    selectedAnswers: Map<String, Int>,
    isGeneratingMore: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onResetExercises: () -> Unit,
    onGenerateMore: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val total = course.exercises.size
    val answered = selectedAnswers.size
    val correct = course.exercises.count { ex ->
        selectedAnswers[ex.id] == ex.correctIndex
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Laboratorio Práctico de AI Studio",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Retos superados para tu proyecto: $correct de $total",
                        fontSize = 12.sp,
                        color = Color(0xFF67E8F9)
                    )
                }
                if (answered > 0) {
                    TextButton(onClick = onResetExercises) {
                        Text(
                            text = "Reiniciar",
                            color = Color(0xFFFDE047),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        course.exercises.forEachIndexed { index, exercise ->
            AiStudioExerciseCard(
                index = index + 1,
                exercise = exercise,
                selectedOption = selectedAnswers[exercise.id],
                onSelectOption = { optIdx -> onSelectOption(exercise.id, optIdx) },
                onSpeakText = onSpeakText
            )
        }

        Button(
            onClick = onGenerateMore,
            enabled = !isGeneratingMore,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("ai_mastery_more_exercises_btn")
        ) {
            if (isGeneratingMore) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Generando nuevos retos para tu proyecto...",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFDE047)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generar más retos para mi proyecto",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun AiStudioExerciseCard(
    index: Int,
    exercise: AiStudioExercise,
    selectedOption: Int?,
    onSelectOption: (Int) -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "$index. ${exercise.skillTitle}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )

            // Cápsula Inductiva Previa
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF0F9FF),
                border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "💡 Laboratorio AI Studio: Observa y Deduce",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFF0369A1)
                            )
                        }
                        IconButton(
                            onClick = {
                                onSpeakText(
                                    "${exercise.inductiveHint}. ${exercise.question}",
                                    false
                                )
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar pista de AI Studio",
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = exercise.inductiveHint,
                        fontSize = 13.sp,
                        color = Color(0xFF0C4A6E),
                        lineHeight = 18.sp
                    )
                }
            }

            Text(
                text = exercise.question,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF1E293B),
                lineHeight = 20.sp
            )

            exercise.options.forEachIndexed { optIndex, optionText ->
                val isAnswered = selectedOption != null
                val isThisSelected = selectedOption == optIndex
                val isCorrectOption = optIndex == exercise.correctIndex

                val bgColor = when {
                    !isAnswered -> Color(0xFFF8FAFC)
                    isCorrectOption -> Color(0xFFECFDF5)
                    isThisSelected && !isCorrectOption -> Color(0xFFFEF2F2)
                    else -> Color(0xFFF8FAFC)
                }

                val borderColor = when {
                    !isAnswered -> Color(0xFFCBD5E1)
                    isCorrectOption -> Color(0xFF10B981)
                    isThisSelected && !isCorrectOption -> Color(0xFFEF4444)
                    else -> Color(0xFFE2E8F0)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.5.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isAnswered) { onSelectOption(optIndex) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val letter = ('A' + optIndex).toString()
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !isAnswered -> Color(0xFFE2E8F0)
                                        isCorrectOption -> Color(0xFF10B981)
                                        isThisSelected -> Color(0xFFEF4444)
                                        else -> Color(0xFFE2E8F0)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = if (isAnswered && (isCorrectOption || isThisSelected)) Color.White else Color(0xFF1E293B)
                            )
                        }

                        Text(
                            text = optionText,
                            fontSize = 13.sp,
                            color = Color(0xFF0F172A),
                            fontWeight = if (isAnswered && isCorrectOption) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = selectedOption != null) {
                val isCorrect = selectedOption == exercise.correctIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCorrect) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                    border = BorderStroke(
                        1.dp,
                        if (isCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isCorrect) {
                                    "✅ ¡Criterio de Creador en AI Studio!"
                                } else {
                                    "💡 Cómo funciona realmente en AI Studio:"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isCorrect) Color(0xFF065F46) else Color(0xFF991B1B),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakText(exercise.explanation, false) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar explicación",
                                    tint = if (isCorrect) Color(0xFF065F46) else Color(0xFF991B1B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = exercise.explanation,
                            fontSize = 13.sp,
                            color = Color(0xFF1E293B),
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiStudioMentorChatTabContent(
    courseTitle: String,
    quickQuestions: List<String>,
    messages: List<AiMentorChatMessage>,
    chatInput: String,
    isChatLoading: Boolean,
    onChatInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakText: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.IntegrationInstructions,
                    contentDescription = null,
                    tint = Color(0xFF0284C7)
                )
                Column {
                    Text(
                        text = "Mentor Arquitecto de AI Studio",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Te ayudo a diseñar prompts, pantallas y funciones para: $courseTitle",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickQuestions) { q ->
                    AssistChip(
                        onClick = { onSendMessage(q) },
                        label = {
                            Text(
                                text = q,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                messages.forEach { msg ->
                    val isUser = msg.isUser
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 14.dp,
                                bottomStart = if (isUser) 14.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 14.dp
                            ),
                            color = if (isUser) Color(0xFF0284C7) else Color(0xFFF0F9FF),
                            border = if (isUser) null else BorderStroke(1.dp, Color(0xFFBAE6FD)),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.text,
                                    fontSize = 13.sp,
                                    color = if (isUser) Color.White else Color(0xFF0F172A),
                                    lineHeight = 19.sp
                                )
                                if (!isUser) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = { onSpeakText(msg.text) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Escuchar mentor AI Studio",
                                                tint = Color(0xFF0284C7),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = { Text("Pregunta cómo crear una función o mejorar tu prompt...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (chatInput.isNotBlank()) onSendMessage(chatInput)
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_mastery_chat_input")
                )

                FilledIconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) onSendMessage(chatInput)
                    },
                    enabled = !isChatLoading && chatInput.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF0284C7)
                    ),
                    modifier = Modifier.size(48.dp)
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
}

@Composable
private fun AiPitchFeynmanTabContent(
    course: AiPersonalizedCourse,
    isRecordingVoice: Boolean,
    isEvaluatingPitch: Boolean,
    evaluation: AiPitchEvaluation?,
    onToggleMic: () -> Unit,
    onClearResult: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val challenge = course.pitchChallenge

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFE0F2FE),
                    border = BorderStroke(1.dp, Color(0xFF0284C7))
                ) {
                    Text(
                        text = "🎙️ PITCH DE TU PROYECTO IA • MÉTODO FEYNMAN",
                        color = Color(0xFF0369A1),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = challenge.promptQuestion,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = Color(0xFF0F172A),
                    lineHeight = 22.sp
                )

                Text(
                    text = "💡 Guía del Arquitecto: ${challenge.guidingHint}",
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    lineHeight = 18.sp
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Conceptos clave de AI Studio para incluir en tu Pitch:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(challenge.keyConcepts) { concept ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF0F9FF),
                                border = BorderStroke(1.dp, Color(0xFF38BDF8))
                            ) {
                                Text(
                                    text = concept,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0369A1),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onToggleMic,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecordingVoice) Color(0xFFDC2626) else Color(0xFF0284C7)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("ai_mastery_pitch_mic_btn")
                ) {
                    Icon(
                        imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRecordingVoice) {
                            "Escuchando tu Pitch... Toca para finalizar"
                        } else {
                            "Presentar mi Idea de App/Web con mi Voz"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }

        if (evaluation != null) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📊 Evaluación de tu Pitch de Creador IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color(0xFF0F172A)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0284C7)
                        ) {
                            Text(
                                text = "Claridad: ${evaluation.clarityScorePercent}%",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = "Tu Pitch transcrito: «${evaluation.spokenText}»",
                        fontSize = 13.sp,
                        color = Color(0xFF334155)
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(evaluation.matchedConcepts) { (concept, matched) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (matched) Color(0xFFECFDF5) else Color(0xFFFEF3C7),
                                border = BorderStroke(
                                    1.dp,
                                    if (matched) Color(0xFF10B981) else Color(0xFFF59E0B)
                                )
                            ) {
                                Text(
                                    text = if (matched) "✅ $concept" else "⚠️ $concept",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (matched) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = evaluation.missingConceptsNote,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0369A1)
                    )

                    if (isEvaluatingPitch) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "AISO IA está analizando el potencial de tu proyecto en AI Studio...",
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Consejo del Arquitecto IA:",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF0369A1)
                                )
                                IconButton(
                                    onClick = { onSpeakText(evaluation.aiFeedback, false) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar feedback",
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = evaluation.aiFeedback,
                                fontSize = 13.sp,
                                color = Color(0xFF0F172A),
                                lineHeight = 19.sp
                            )
                        }
                    }

                    TextButton(
                        onClick = onClearResult,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Grabar un nuevo Pitch")
                    }
                }
            }
        }

        // Pitch Modelo de Referencia
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🚀 Pitch Modelo de Creador AI Studio (Referencia)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )
                    IconButton(
                        onClick = { onSpeakText(challenge.modelPitchAnswer, false) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar pitch modelo",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = challenge.modelPitchAnswer,
                    fontSize = 13.sp,
                    color = Color(0xFF334155),
                    lineHeight = 19.sp
                )
            }
        }
    }
}
