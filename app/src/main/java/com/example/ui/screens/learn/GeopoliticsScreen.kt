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
import com.example.viewmodel.CrisisChatMessage
import com.example.viewmodel.GeopoliticalDilemma
import com.example.viewmodel.GeopoliticalScenario
import com.example.viewmodel.GeopoliticsViewModel
import com.example.viewmodel.PressConferenceEvaluation
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeopoliticsScreen(
    onBack: () -> Unit,
    viewModel: GeopoliticsViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val selectedPerspective by viewModel.selectedPerspective.collectAsState()
    val scenarioQuery by viewModel.scenarioQuery.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingEscalation by viewModel.isGeneratingEscalation.collectAsState()
    val isChatLoading by viewModel.isChatLoading.collectAsState()
    val isEvaluatingPress by viewModel.isEvaluatingPress.collectAsState()
    val currentScenario by viewModel.currentScenario.collectAsState()
    val selectedDecisions by viewModel.selectedDecisions.collectAsState()
    val crisisChatMessages by viewModel.crisisChatMessages.collectAsState()
    val pressEvaluation by viewModel.pressEvaluation.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var chatInput by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }

    // TextToSpeech en Español para escuchar el Briefing y los Reportes de Inteligencia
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
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "geo_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        ttsEngine?.stop()
    }

    // SpeechRecognizer en Español para la Rueda de Prensa (Método Feynman)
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
                    "No se detectó tu declaración. Pulsa el micrófono y habla frente al podio.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            override fun onResults(results: Bundle?) {
                isRecordingVoice = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.evaluatePressConferenceSpeech(spoken)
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

    fun startPressRecording() {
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
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Rueda de Prensa: Explica el conflicto en 60s...")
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
            startPressRecording()
        } else {
            Toast.makeText(
                context,
                "Permiso de micrófono necesario para la Rueda de Prensa.",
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
            startPressRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val tabs = listOf(
        "🌍 Tu Tablero",
        "♟️ Toma el Mando",
        "💬 Sala de Crisis",
        "🎙️ Rueda de Prensa"
    )

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Geopolítica en Primera Persona",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ponte en los zapatos del poder (2025-2026)",
                            fontSize = 11.sp,
                            color = Color(0xFFFDE047),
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
                        modifier = Modifier.testTag("geo_back_button")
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
                                "${currentScenario.title}. ${currentScenario.roleBriefing}",
                                slowMode = false
                            )
                        },
                        modifier = Modifier.testTag("geo_top_speak_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar Briefing",
                            tint = Color(0xFFFDE047)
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
            // 1. PANEL DE SELECCIÓN DE ESCENARIO Y ROL ESTRATÉGICO
            item {
                GeopoliticsCommandHeader(
                    scenarioQuery = scenarioQuery,
                    onQueryChange = viewModel::updateScenarioQuery,
                    perspectiveLevels = viewModel.perspectiveLevels,
                    selectedPerspective = selectedPerspective,
                    onSelectPerspective = viewModel::selectPerspective,
                    suggestedScenarios = viewModel.suggestedScenarios,
                    isLoading = isLoading,
                    onGenerateScenario = { customTopic ->
                        focusManager.clearFocus()
                        stopSpeaking()
                        viewModel.generateGeopoliticalScenario(customTopic)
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
                            modifier = Modifier.testTag("geo_tab_$index"),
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
                            CircularProgressIndicator(color = Color(0xFFF59E0B))
                            Text(
                                text = "Simulando tablero geopolítico 2025-2026...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Recopilando reportes de inteligencia, causas estructurales y dilemas reales en segunda persona.",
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
                            BoardBriefingTabContent(
                                scenario = currentScenario,
                                onSpeakNormal = { text -> speakSpanish(text, slowMode = false) },
                                onSpeakSlow = { text -> speakSpanish(text, slowMode = true) },
                                onStopAudio = { stopSpeaking() },
                                onGoToDilemmas = { selectedTab = 1 }
                            )
                        }
                    }
                    1 -> {
                        item {
                            TakeCommandDilemmasTabContent(
                                scenario = currentScenario,
                                selectedDecisions = selectedDecisions,
                                isGeneratingEscalation = isGeneratingEscalation,
                                onSelectDecision = viewModel::selectDecision,
                                onResetDecisions = viewModel::resetDecisions,
                                onGenerateEscalation = viewModel::generateNewEscalationDilemmas,
                                onSpeakText = { text, slow -> speakSpanish(text, slow) }
                            )
                        }
                    }
                    2 -> {
                        item {
                            CrisisRoomChatTabContent(
                                scenarioTitle = currentScenario.title,
                                quickQuestions = viewModel.crisisQuickQuestions,
                                messages = crisisChatMessages,
                                chatInput = chatInput,
                                isChatLoading = isChatLoading,
                                onChatInputChange = { chatInput = it },
                                onSendMessage = { msg ->
                                    focusManager.clearFocus()
                                    viewModel.sendCrisisRoomMessage(msg)
                                    chatInput = ""
                                },
                                onSpeakText = { text -> speakSpanish(text, slowMode = false) }
                            )
                        }
                    }
                    3 -> {
                        item {
                            PressConferenceFeynmanTabContent(
                                scenario = currentScenario,
                                isRecordingVoice = isRecordingVoice,
                                isEvaluatingPress = isEvaluatingPress,
                                pressEvaluation = pressEvaluation,
                                onToggleMic = { requestOrStartVoiceRecording() },
                                onClearResult = viewModel::clearPressEvaluation,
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
private fun GeopoliticsCommandHeader(
    scenarioQuery: String,
    onQueryChange: (String) -> Unit,
    perspectiveLevels: List<String>,
    selectedPerspective: String,
    onSelectPerspective: (String) -> Unit,
    suggestedScenarios: List<String>,
    isLoading: Boolean,
    onGenerateScenario: (String?) -> Unit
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
                                listOf(Color(0xFF0F172A), Color(0xFF1E3A8A))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "¿Qué conflicto o suceso global quieres vivir y entender hoy?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Toma decisiones bajo presión y compáralas con lo que ocurrió en 2025-2026",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                }
            }

            // Selector de rol / perspectiva
            Text(
                text = "Rol y nivel de profundidad:",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF334155)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(perspectiveLevels) { level ->
                    val isSelected = level == selectedPerspective
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectPerspective(level) },
                        label = {
                            Text(
                                text = level,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1E3A8A),
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color(0xFFFDE047)
                        )
                    )
                }
            }

            // Campo libre de conflicto o país
            OutlinedTextField(
                value = scenarioQuery,
                onValueChange = onQueryChange,
                label = { Text("Escribe cualquier país, crisis, guerra comercial o evento...") },
                placeholder = { Text("Ej. Crisis del Mar Rojo, Canal de Panamá, Ártico, Chip War...") },
                singleLine = false,
                maxLines = 2,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onGenerateScenario(null) }),
                trailingIcon = {
                    if (scenarioQuery.isNotBlank()) {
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
                    .testTag("geo_topic_input")
            )

            Button(
                onClick = { onGenerateScenario(null) },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("geo_generate_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = null,
                    tint = Color(0xFFFDE047),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Entrar al Gabinete de Crisis con IA",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }

            // Escenarios recientes sugeridos (2025-2026)
            Text(
                text = "Escenarios calientes 2025-2026 (toca para asumir el mando):",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFF475569)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(suggestedScenarios) { suggested ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier
                            .widthIn(max = 270.dp)
                            .clickable { onGenerateScenario(suggested) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = Color(0xFF1E3A8A),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = suggested,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A),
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
private fun BoardBriefingTabContent(
    scenario: GeopoliticalScenario,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onStopAudio: () -> Unit,
    onGoToDilemmas: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Tarjeta Principal de Situación Actual en Primera/Segunda Persona
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B))
                    ) {
                        Text(
                            text = "CONFIDENCIAL • ${scenario.perspectiveLevel.uppercase()}",
                            color = Color(0xFFFDE047),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = scenario.title,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    color = Color.White,
                    lineHeight = 24.sp
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                Text(
                    text = "📍 TU SITUACIÓN ACTUAL EN EL TABLERO:",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = Color(0xFF38BDF8)
                )

                Text(
                    text = scenario.roleBriefing,
                    fontSize = 14.sp,
                    color = Color(0xFFE2E8F0),
                    lineHeight = 21.sp
                )

                // Controles de Audio TTS en Español: Normal y Pausado
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fullAudioScript = buildString {
                        append(scenario.title).append(". ")
                        append("Tu situación actual: ").append(scenario.roleBriefing).append(". ")
                        append("Causas profundas del conflicto: ")
                        scenario.keyDrivers.forEachIndexed { idx, driver ->
                            append("Causa ${idx + 1}: $driver. ")
                        }
                    }

                    Button(
                        onClick = { onSpeakNormal(fullAudioScript) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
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
                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pausado",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF93C5FD)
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

        // 3 Causas Profundas o Intereses Reales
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
                        imageVector = Icons.Default.AccountTree,
                        contentDescription = null,
                        tint = Color(0xFFB45309)
                    )
                    Text(
                        text = "3 Causas Profundas e Intereses Reales",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color(0xFF0F172A)
                    )
                }

                Text(
                    text = "Más allá de los discursos oficiales, estos son los factores estructurales (geografía, recursos, energía y seguridad) que mueven a cada actor:",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )

                scenario.keyDrivers.forEachIndexed { index, driver ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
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
                                    .background(Color(0xFF1E3A8A)),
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
                                text = driver,
                                fontSize = 13.sp,
                                color = Color(0xFF1E293B),
                                lineHeight = 19.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakNormal(driver) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar causa",
                                    tint = Color(0xFF1E3A8A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onGoToDilemmas,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pasar a «♟️ Toma el Mando» (${scenario.dilemmas.size} Dilemas Reales)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TakeCommandDilemmasTabContent(
    scenario: GeopoliticalScenario,
    selectedDecisions: Map<String, Int>,
    isGeneratingEscalation: Boolean,
    onSelectDecision: (String, Int) -> Unit,
    onResetDecisions: () -> Unit,
    onGenerateEscalation: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val totalDilemmas = scenario.dilemmas.size
    val answeredCount = selectedDecisions.size
    val optimalDecisionsCount = scenario.dilemmas.count { d ->
        selectedDecisions[d.id] == d.bestStrategicIndex
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Marcador de Decisiones Estratégicas
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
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
                        text = "Puntaje de Visión Estratégica",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Jugadas alineadas con la lógica geopolítica real: $optimalDecisionsCount de $totalDilemmas",
                        fontSize = 12.sp,
                        color = Color(0xFF93C5FD)
                    )
                }
                if (answeredCount > 0) {
                    TextButton(onClick = onResetDecisions) {
                        Text(
                            text = "Reiniciar",
                            color = Color(0xFFFDE047),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        scenario.dilemmas.forEachIndexed { index, dilemma ->
            DilemmaInteractiveCard(
                index = index + 1,
                dilemma = dilemma,
                selectedOption = selectedDecisions[dilemma.id],
                onSelectOption = { optIdx -> onSelectDecision(dilemma.id, optIdx) },
                onSpeakText = onSpeakText
            )
        }

        // Botón para generar nueva escalada o nuevos dilemas del conflicto
        Button(
            onClick = onGenerateEscalation,
            enabled = !isGeneratingEscalation,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("geo_generate_escalation_btn")
        ) {
            if (isGeneratingEscalation) {
                CircularProgressIndicator(
                    color = Color(0xFFFDE047),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Simulando nueva fase de escalada...",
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
                    text = "Generar Nuevo Escenario / Escalada",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DilemmaInteractiveCard(
    index: Int,
    dilemma: GeopoliticalDilemma,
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
                text = "$index. ${dilemma.phaseTitle}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = Color(0xFF0F172A)
            )

            // Cápsula Inductiva Previa: Reporte de Inteligencia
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
                                imageVector = Icons.Default.Radar,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "📡 Reporte de Inteligencia (Observa y Deduce)",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = Color(0xFF92400E)
                            )
                        }
                        IconButton(
                            onClick = {
                                onSpeakText(
                                    "${dilemma.intelligenceBrief}. ${dilemma.situationQuestion}",
                                    false
                                )
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar reporte de inteligencia",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = dilemma.intelligenceBrief,
                        fontSize = 13.sp,
                        color = Color(0xFF78350F),
                        lineHeight = 18.sp
                    )
                }
            }

            // Pregunta directa en primera persona
            Text(
                text = dilemma.situationQuestion,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = Color(0xFF1E293B),
                lineHeight = 20.sp
            )

            // 4 Opciones estratégicas
            dilemma.options.forEachIndexed { optIndex, optionText ->
                val isAnswered = selectedOption != null
                val isThisSelected = selectedOption == optIndex
                val isBestOption = optIndex == dilemma.bestStrategicIndex

                val bgColor = when {
                    !isAnswered -> Color(0xFFF8FAFC)
                    isBestOption -> Color(0xFFECFDF5)
                    isThisSelected && !isBestOption -> Color(0xFFFEF2F2)
                    else -> Color(0xFFF8FAFC)
                }

                val borderColor = when {
                    !isAnswered -> Color(0xFFCBD5E1)
                    isBestOption -> Color(0xFF10B981)
                    isThisSelected && !isBestOption -> Color(0xFFEF4444)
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
                        val optionLetter = ('A' + optIndex).toString()
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !isAnswered -> Color(0xFFE2E8F0)
                                        isBestOption -> Color(0xFF10B981)
                                        isThisSelected -> Color(0xFFEF4444)
                                        else -> Color(0xFFE2E8F0)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = optionLetter,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                color = if (isAnswered && (isBestOption || isThisSelected)) Color.White else Color(0xFF1E293B)
                            )
                        }

                        Text(
                            text = optionText,
                            fontSize = 13.sp,
                            color = Color(0xFF0F172A),
                            fontWeight = if (isAnswered && isBestOption) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Comparación inmediata con la realidad histórica 2025-2026
            AnimatedVisibility(visible = selectedOption != null) {
                val isOptimal = selectedOption == dilemma.bestStrategicIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isOptimal) Color(0xFFECFDF5) else Color(0xFFFFF7ED),
                    border = BorderStroke(
                        1.dp,
                        if (isOptimal) Color(0xFF10B981) else Color(0xFFF97316)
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
                                text = if (isOptimal) {
                                    "✅ Jugada Estratégica Coherente con el Tablero Real"
                                } else {
                                    "⚠️ Alto Riesgo Estratégico • Comparación con la Realidad"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isOptimal) Color(0xFF065F46) else Color(0xFF9A3412),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakText(dilemma.consequenceAndReality, false) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar análisis de realidad",
                                    tint = if (isOptimal) Color(0xFF065F46) else Color(0xFF9A3412),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = dilemma.consequenceAndReality,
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
private fun CrisisRoomChatTabContent(
    scenarioTitle: String,
    quickQuestions: List<String>,
    messages: List<CrisisChatMessage>,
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
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = Color(0xFF1E3A8A)
                )
                Column {
                    Text(
                        text = "Sala de Crisis • Asesor de Inteligencia IA",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Contextualizado en: $scenarioTitle",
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

            // Historial de mensajes de la Sala de Crisis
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
                            color = if (isUser) Color(0xFF1E3A8A) else Color(0xFFF1F5F9),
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
                                                contentDescription = "Escuchar asesor",
                                                tint = Color(0xFF1E3A8A),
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

            // Entrada de consulta al Asesor
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = { Text("Pregunta a tu Asesor de Inteligencia...") },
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
                        .testTag("geo_crisis_chat_input")
                )

                FilledIconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) onSendMessage(chatInput)
                    },
                    enabled = !isChatLoading && chatInput.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF1E3A8A)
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
private fun PressConferenceFeynmanTabContent(
    scenario: GeopoliticalScenario,
    isRecordingVoice: Boolean,
    isEvaluatingPress: Boolean,
    pressEvaluation: PressConferenceEvaluation?,
    onToggleMic: () -> Unit,
    onClearResult: () -> Unit,
    onSpeakText: (String, Boolean) -> Unit
) {
    val challenge = scenario.pressChallenge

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
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                ) {
                    Text(
                        text = "🎙️ RUEDA DE PRENSA EN VIVO • MÉTODO FEYNMAN (60 SEGUNDOS)",
                        color = Color(0xFF92400E),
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
                    text = "💡 Pista de tu Jefe de Gabinete: ${challenge.guidingHint}",
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    lineHeight = 18.sp
                )

                // Factores clave sugeridos
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Factores geopolíticos que la prensa espera escuchar:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(challenge.keyConcepts) { factor ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, Color(0xFF93C5FD))
                            ) {
                                Text(
                                    text = factor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E3A8A),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Botón de Micrófono para dar la Rueda de Prensa
                Button(
                    onClick = onToggleMic,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecordingVoice) Color(0xFFDC2626) else Color(0xFF0F172A)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("geo_press_mic_button")
                ) {
                    Icon(
                        imageVector = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color(0xFFFDE047)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRecordingVoice) {
                            "Grabando declaración... Toca para finalizar"
                        } else {
                            "Tomar el Podio y Hablar ante la Prensa"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Resultado de la Evaluación de la Rueda de Prensa
        if (pressEvaluation != null) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, Color(0xFF1E3A8A)),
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
                            text = "📊 Evaluación de tu Rueda de Prensa",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color(0xFF0F172A)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E3A8A)
                        ) {
                            Text(
                                text = "Claridad: ${pressEvaluation.clarityScorePercent}%",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = "Tu declaración transcrita: «${pressEvaluation.spokenText}»",
                        fontSize = 13.sp,
                        color = Color(0xFF334155)
                    )

                    // Factores cubiertos vs faltantes
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(pressEvaluation.matchedConcepts) { (concept, matched) ->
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
                        text = pressEvaluation.missingFactorFeedback,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFB45309)
                    )

                    if (isEvaluatingPress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "AISO IA está evaluando tu objetividad y profundidad diplomática...",
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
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
                                    text = "Dictamen del Analista Internacional IA:",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF1E3A8A)
                                )
                                IconButton(
                                    onClick = { onSpeakText(pressEvaluation.aiEvaluationText, false) },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar evaluación",
                                        tint = Color(0xFF1E3A8A),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = pressEvaluation.aiEvaluationText,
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
                        Text("Intentar nueva declaración")
                    }
                }
            }
        }

        // Comunicado Modelo Oficial para comparar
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
                        text = "🏛️ Declaración Estratégica Modelo (Referencia)",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )
                    IconButton(
                        onClick = { onSpeakText(challenge.modelPressStatement, false) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar declaración modelo",
                            tint = Color(0xFF1E3A8A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = challenge.modelPressStatement,
                    fontSize = 13.sp,
                    color = Color(0xFF334155),
                    lineHeight = 19.sp
                )
            }
        }
    }
}
