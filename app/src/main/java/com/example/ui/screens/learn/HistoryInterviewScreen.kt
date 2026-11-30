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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.HistoricalEraDilemma
import com.example.viewmodel.HistoricalInterviewProfile
import com.example.viewmodel.HistoryFeynmanEvaluation
import com.example.viewmodel.HistoryInterviewViewModel
import com.example.viewmodel.InterviewChatMessage
import java.util.Locale

private enum class VoiceTargetMode {
    INTERVIEW_QUESTION,
    FEYNMAN_SUMMARY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryInterviewScreen(
    onBack: () -> Unit,
    viewModel: HistoryInterviewViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val selectedTone by viewModel.selectedTone.collectAsState()
    val characterQuery by viewModel.characterQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingMoreDilemmas by viewModel.isGeneratingMoreDilemmas.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val isEvaluatingFeynman by viewModel.isEvaluatingFeynman.collectAsState()
    val currentProfile by viewModel.currentProfile.collectAsState()
    val selectedDecisions by viewModel.selectedDecisions.collectAsState()
    val interviewMessages by viewModel.interviewMessages.collectAsState()
    val feynmanEvaluation by viewModel.feynmanEvaluation.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var chatInput by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var activeVoiceTarget by remember { mutableStateOf(VoiceTargetMode.FEYNMAN_SUMMARY) }

    // TextToSpeech en Español para dar voz al Personaje Histórico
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
            Toast.makeText(context, "Preparando voz histórica...", Toast.LENGTH_SHORT).show()
            return
        }
        engine.setLanguage(Locale("es", "ES"))
        engine.setSpeechRate(if (slowMode) 0.76f else 1.0f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hist_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        ttsEngine?.stop()
    }

    // SpeechRecognizer tanto para hacer preguntas por voz en la Entrevista Viva como para el Reto Feynman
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
                    "No se detectó tu voz. Toca el micrófono y habla con claridad.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            override fun onResults(results: Bundle?) {
                isRecordingVoice = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    when (activeVoiceTarget) {
                        VoiceTargetMode.INTERVIEW_QUESTION -> {
                            viewModel.sendInterviewMessage(spoken)
                        }
                        VoiceTargetMode.FEYNMAN_SUMMARY -> {
                            viewModel.evaluateHistoryFeynmanSpeech(spoken)
                        }
                    }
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

    fun startVoiceListening(targetMode: VoiceTargetMode) {
        if (speechRecognizer == null) {
            Toast.makeText(
                context,
                "El reconocimiento de voz no está disponible en este dispositivo.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        activeVoiceTarget = targetMode
        stopSpeaking()
        val promptLabel = when (targetMode) {
            VoiceTargetMode.INTERVIEW_QUESTION -> "Hazle tu pregunta con tu voz al personaje..."
            VoiceTargetMode.FEYNMAN_SUMMARY -> "Resume el aporte histórico del personaje..."
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, promptLabel)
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
            startVoiceListening(activeVoiceTarget)
        } else {
            Toast.makeText(
                context,
                "Permiso de micrófono necesario para usar la función de voz.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestOrStartVoiceRecording(targetMode: VoiceTargetMode) {
        if (isRecordingVoice) {
            speechRecognizer?.stopListening()
            isRecordingVoice = false
            return
        }
        activeVoiceTarget = targetMode
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceListening(targetMode)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val tabs = listOf(
        "🏛️ Encuentro",
        "⚖️ Dilemas de su Época",
        "💬 Entrevista Viva",
        "🎙️ Reto Feynman"
    )

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Entrevista a la Historia",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Conversa con mentes maestras y resuelve sus dilemas",
                            fontSize = 11.sp,
                            color = Color(0xFFFDE68A),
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
                        modifier = Modifier.testTag("history_interview_back_btn")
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
                                "${currentProfile.characterName}. ${currentProfile.welcomeMonologue}",
                                slowMode = false
                            )
                        },
                        modifier = Modifier.testTag("history_interview_top_speak_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar al personaje",
                            tint = Color(0xFFFDE68A)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1E1B4B)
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
            // 1. PANEL DE SELECCIÓN DE PERSONAJE Y TONO
            item {
                HistoryCharacterSelectorCard(
                    characterQuery = characterQuery,
                    onQueryChange = viewModel::updateCharacterQuery,
                    toneStyles = viewModel.toneStyles,
                    selectedTone = selectedTone,
                    onSelectTone = viewModel::selectTone,
                    suggestedCharacters = viewModel.suggestedCharacters,
                    isLoading = isLoading,
                    onGenerateCharacter = { customChar ->
                        focusManager.clearFocus()
                        stopSpeaking()
                        viewModel.generateHistoricalInterview(customChar)
                    }
                )
            }

            // 2. PESTAÑAS MODULARES (4 MÓDULOS)
            item {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = Color(0xFF1E1B4B),
                    edgePadding = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            modifier = Modifier.testTag("history_interview_tab_$index"),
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
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFFFDE68A))
                            Text(
                                text = "Viajando en el tiempo con IA...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Reconstruyendo la voz, los modelos mentales y los dilemas reales de su época en primera persona.",
                                fontSize = 12.sp,
                                color = Color(0xFFC7D2FE)
                            )
                        }
                    }
                }
            } else {
                when (selectedTab) {
                    0 -> {
                        item {
                            CharacterEncounterTabContent(
                                profile = currentProfile,
                                onSpeakNormal = { text -> speakSpanish(text, slowMode = false) },
                                onSpeakSlow = { text -> speakSpanish(text, slowMode = true) },
                                onStopAudio = { stopSpeaking() },
                                onGoToDilemmas = { selectedTab = 1 }
                            )
                        }
                    }
                    1 -> {
                        item {
                            EraDilemmasTabContent(
                                profile = currentProfile,
                                selectedDecisions = selectedDecisions,
                                isGeneratingMore = isGeneratingMoreDilemmas,
                                onSelectOption = viewModel::selectDilemmaDecision,
                                onResetDilemmas = viewModel::resetDilemmas,
                                onGenerateMore = viewModel::generateMoreEraDilemmas,
                                onSpeakText = { text, slow -> speakSpanish(text, slow) }
                            )
                        }
                    }
                    2 -> {
                        item {
                            LiveHistoricalInterviewTabContent(
                                characterName = currentProfile.characterName,
                                quickQuestions = viewModel.quickInterviewQuestions,
                                messages = interviewMessages,
                                chatInput = chatInput,
                                isChatLoading = isChatLoading,
                                isRecordingVoice = isRecordingVoice && activeVoiceTarget == VoiceTargetMode.INTERVIEW_QUESTION,
                                onChatInputChange = { chatInput = it },
                                onSendMessage = { msg ->
                                    focusManager.clearFocus()
                                    viewModel.sendInterviewMessage(msg)
                                    chatInput = ""
                                },
                                onToggleVoiceQuestion = {
                                    requestOrStartVoiceRecording(VoiceTargetMode.INTERVIEW_QUESTION)
                                },
                                onSpeakText = { text -> speakSpanish(text, slowMode = false) }
                            )
                        }
                    }
                    3 -> {
                        item {
                            HistoryFeynmanVoiceTabContent(
                                profile = currentProfile,
                                isRecordingVoice = isRecordingVoice && activeVoiceTarget == VoiceTargetMode.FEYNMAN_SUMMARY,
                                isEvaluatingFeynman = isEvaluatingFeynman,
                                evaluation = feynmanEvaluation,
                                onToggleMic = {
                                    requestOrStartVoiceRecording(VoiceTargetMode.FEYNMAN_SUMMARY)
                                },
                                onClearResult = viewModel::clearFeynmanEvaluation,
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
private fun HistoryCharacterSelectorCard(
    characterQuery: String,
    onQueryChange: (String) -> Unit,
    toneStyles: List<String>,
    selectedTone: String,
    onSelectTone: (String) -> Unit,
    suggestedCharacters: List<String>,
    isLoading: Boolean,
    onGenerateCharacter: (String?) -> Unit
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1E1B4B), Color(0xFF4338CA))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.HistoryEdu,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "¿Con qué personaje de la historia quieres conversar hoy?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Descubre cómo pensaban los grandes científicos, filósofos, líderes e inventores",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                }
            }

            // Selector de tono
            Text(
                text = "Tono de la conversación:",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF334155)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(toneStyles) { tone ->
                    val isSelected = tone == selectedTone
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectTone(tone) },
                        label = {
                            Text(
                                text = tone,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF312E81),
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color(0xFFFDE68A)
                        )
                    )
                }
            }

            // Campo libre de personaje histórico
            OutlinedTextField(
                value = characterQuery,
                onValueChange = onQueryChange,
                label = { Text("Escribe cualquier personaje histórico...") },
                placeholder = { Text("Ej. Albert Einstein, Cleopatra, Marco Aurelio, Ada Lovelace...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onGenerateCharacter(null) }),
                trailingIcon = {
                    if (characterQuery.isNotBlank()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Limpiar"
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_character_input")
            )

            Button(
                onClick = { onGenerateCharacter(null) },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1B4B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("history_generate_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFDE68A),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Iniciar Encuentro Histórico con IA",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }

            // Personajes sugeridos listos para tocar
            Text(
                text = "Mentes maestras sugeridas (toca para entrevistar):",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF475569)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(suggestedCharacters) { character ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFEEF2FF),
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .clickable { onGenerateCharacter(character) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = Color(0xFF312E81),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = character,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E1B4B),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterEncounterTabContent(
    profile: HistoricalInterviewProfile,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onStopAudio: () -> Unit,
    onGoToDilemmas: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Monólogo de Bienvenida en Primera Persona
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, Color(0xFFFBBF24))
                ) {
                    Text(
                        text = "HISTORIA VIVA EN 1.ª PERSONA • TONO ${profile.toneStyle.uppercase()}",
                        color = Color(0xFFFDE68A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = profile.characterName,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    color = Color.White,
                    lineHeight = 24.sp
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                Text(
                    text = "🗣️ SALUDO Y VISIÓN EN PRIMERA PERSONA:",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = Color(0xFFFDE68A)
                )

                Text(
                    text = "«${profile.welcomeMonologue}»",
                    fontSize = 14.sp,
                    color = Color(0xFFE0E7FF),
                    lineHeight = 21.sp
                )

                // Controles TextToSpeech en español: Normal y Pausado
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fullCharacterAudio = buildString {
                        append(profile.characterName).append(". ")
                        append(profile.welcomeMonologue).append(". ")
                        append("Mis tres modelos mentales: ")
                        profile.mentalModels.forEachIndexed { idx, model ->
                            append("Principio ${idx + 1}: $model. ")
                        }
                    }

                    Button(
                        onClick = { onSpeakNormal(fullCharacterAudio) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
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
                        onClick = { onSpeakSlow(fullCharacterAudio) },
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = Color(0xFFC7D2FE),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pausado",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC7D2FE)
                        )
                    }

                    IconButton(onClick = onStopAudio) {
                        Icon(
                            imageVector = Icons.Default.StopCircle,
                            contentDescription = "Detener audio",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        }

        // 3 Modelos Mentales del Personaje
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
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = Color(0xFF4338CA)
                    )
                    Text(
                        text = "Sus 3 Modelos Mentales y Forma de Pensar",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color(0xFF0F172A)
                    )
                }

                profile.mentalModels.forEachIndexed { index, mentalModel ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFEEF2FF),
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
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
                                    .background(Color(0xFF312E81)),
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
                                text = mentalModel,
                                fontSize = 13.sp,
                                color = Color(0xFF1E293B),
                                lineHeight = 19.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakNormal(mentalModel) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar modelo mental",
                                    tint = Color(0xFF312E81),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onGoToDilemmas,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF312E81)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Balance,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Vivir los «⚖️ Dilemas de su Época» (${profile.eraDilemmas.size})",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EraDilemmasTabContent(
    profile: HistoricalInterviewProfile,
    selectedDecisions: Map<String, Int>,
    isGeneratingMore: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onResetDilemmas: () -> Unit,
    onGenerateMore: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val total = profile.eraDilemmas.size
    val answered = selectedDecisions.size
    val matchedCount = profile.eraDilemmas.count { d ->
        selectedDecisions[d.id] == d.correctIndex
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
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
                        text = "Sintonía con la Mente del Personaje",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Decisiones históricas acertadas: $matchedCount de $total",
                        fontSize = 12.sp,
                        color = Color(0xFFFDE68A)
                    )
                }
                if (answered > 0) {
                    TextButton(onClick = onResetDilemmas) {
                        Text(
                            text = "Reiniciar",
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        profile.eraDilemmas.forEachIndexed { index, dilemma ->
            HistoricalDilemmaCard(
                index = index + 1,
                dilemma = dilemma,
                selectedOption = selectedDecisions[dilemma.id],
                onSelectOption = { optIdx -> onSelectOption(dilemma.id, optIdx) },
                onSpeakText = onSpeakText
            )
        }

        Button(
            onClick = onGenerateMore,
            enabled = !isGeneratingMore,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E1B4B)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("history_more_dilemmas_btn")
        ) {
            if (isGeneratingMore) {
                CircularProgressIndicator(
                    color = Color(0xFFFDE68A),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Reconstruyendo nuevos dilemas de su vida...",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFDE68A)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Plantear otro dilema histórico",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun HistoricalDilemmaCard(
    index: Int,
    dilemma: HistoricalEraDilemma,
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
                text = "$index. ${dilemma.dilemmaTitle}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )

            // Cápsula Inductiva Previa: Contexto de mi Época
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFF59E0B)),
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
                                imageVector = Icons.Default.HistoryEdu,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "📜 Contexto de mi Época: Observa y Deduce",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFF92400E)
                            )
                        }
                        IconButton(
                            onClick = {
                                onSpeakText(
                                    "${dilemma.historicalContext}. ${dilemma.dilemmaQuestion}",
                                    false
                                )
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar contexto histórico",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = dilemma.historicalContext,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        lineHeight = 18.sp
                    )
                }
            }

            // Pregunta directa del personaje
            Text(
                text = dilemma.dilemmaQuestion,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF1E293B),
                lineHeight = 20.sp
            )

            // 4 Opciones
            dilemma.options.forEachIndexed { optIndex, optionText ->
                val isAnswered = selectedOption != null
                val isThisSelected = selectedOption == optIndex
                val isCorrectOption = optIndex == dilemma.correctIndex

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

            // Reflexión del Personaje en Primera Persona
            AnimatedVisibility(visible = selectedOption != null) {
                val isCorrect = selectedOption == dilemma.correctIndex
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
                                    "✅ ¡Tomaste la misma decisión histórica que yo!"
                                } else {
                                    "🏛️ Lo que decidí realmente en mi época:"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isCorrect) Color(0xFF065F46) else Color(0xFF991B1B),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakText(dilemma.characterReflection, false) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar reflexión histórica",
                                    tint = if (isCorrect) Color(0xFF065F46) else Color(0xFF991B1B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "«${dilemma.characterReflection}»",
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
private fun LiveHistoricalInterviewTabContent(
    characterName: String,
    quickQuestions: List<String>,
    messages: List<InterviewChatMessage>,
    chatInput: String,
    isChatLoading: Boolean,
    isRecordingVoice: Boolean,
    onChatInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onToggleVoiceQuestion: () -> Unit,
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
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = Color(0xFF312E81)
                )
                Column {
                    Text(
                        text = "Entrevista Viva (Texto y Voz)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "En diálogo directo con: $characterName",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                }
            }

            // Preguntas rápidas sugeridas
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

            // Mensajes de la entrevista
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
                            color = if (isUser) Color(0xFF312E81) else Color(0xFFEEF2FF),
                            border = if (isUser) null else BorderStroke(1.dp, Color(0xFFC7D2FE)),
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
                                                contentDescription = "Escuchar respuesta del personaje",
                                                tint = Color(0xFF312E81),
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

            // Campo de texto + Micrófono para entrevistar por voz o texto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledIconButton(
                    onClick = onToggleVoiceQuestion,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isRecordingVoice) Color(0xFFDC2626) else Color(0xFFEEF2FF)
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("history_interview_voice_ask_btn")
                ) {
                    Icon(
                        imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Preguntar con voz",
                        tint = if (isRecordingVoice) Color.White else Color(0xFF312E81)
                    )
                }

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = { Text("Escribe o dicta tu pregunta al personaje...") },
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
                        .testTag("history_interview_chat_input")
                )

                FilledIconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) onSendMessage(chatInput)
                    },
                    enabled = !isChatLoading && chatInput.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF312E81)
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
private fun HistoryFeynmanVoiceTabContent(
    profile: HistoricalInterviewProfile,
    isRecordingVoice: Boolean,
    isEvaluatingFeynman: Boolean,
    evaluation: HistoryFeynmanEvaluation?,
    onToggleMic: () -> Unit,
    onClearResult: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val challenge = profile.feynmanChallenge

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
                    color = Color(0xFFEEF2FF),
                    border = BorderStroke(1.dp, Color(0xFF4338CA))
                ) {
                    Text(
                        text = "🎙️ RETO FEYNMAN HISTÓRICO • SÍNTESIS CON TU VOZ",
                        color = Color(0xFF312E81),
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
                    text = "💡 Guía: ${challenge.guidingHint}",
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    lineHeight = 18.sp
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Conceptos clave de su legado para mencionar:",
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
                                color = Color(0xFFEEF2FF),
                                border = BorderStroke(1.dp, Color(0xFF818CF8))
                            ) {
                                Text(
                                    text = concept,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF312E81),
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
                        containerColor = if (isRecordingVoice) Color(0xFFDC2626) else Color(0xFF1E1B4B)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("history_feynman_mic_btn")
                ) {
                    Icon(
                        imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRecordingVoice) {
                            "Escuchando tu resumen... Toca para finalizar"
                        } else {
                            "Explicar su Legado con mi Voz"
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
                border = BorderStroke(1.5.dp, Color(0xFF312E81)),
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
                            text = "📊 Evaluación Histórica Feynman",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color(0xFF0F172A)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF312E81)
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
                        text = "Tu síntesis: «${evaluation.spokenText}»",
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
                        color = Color(0xFF4338CA)
                    )

                    if (isEvaluatingFeynman) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "El personaje está evaluando tu síntesis histórica...",
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFEEF2FF),
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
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
                                    text = "Respuesta del Personaje Histórico:",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF312E81)
                                )
                                IconButton(
                                    onClick = { onSpeakText(evaluation.aiFeedback, false) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar evaluación",
                                        tint = Color(0xFF312E81),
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
                        Text("Intentar otra explicación")
                    }
                }
            }
        }

        // Síntesis Histórica Modelo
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
                        text = "🏛️ Síntesis Histórica Modelo (Referencia)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )
                    IconButton(
                        onClick = { onSpeakText(challenge.modelHistoricalSummary, false) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar síntesis modelo",
                            tint = Color(0xFF312E81),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = challenge.modelHistoricalSummary,
                    fontSize = 13.sp,
                    color = Color(0xFF334155),
                    lineHeight = 19.sp
                )
            }
        }
    }
}
