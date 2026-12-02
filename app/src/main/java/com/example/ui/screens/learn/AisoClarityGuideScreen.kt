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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AisoClarityGuideRepository
import com.example.model.ClarityExerciseSpec
import com.example.model.ClarityFlowMapCard
import com.example.model.ClarityModelSpeech
import com.example.viewmodel.AisoClarityGuideViewModel
import com.example.viewmodel.ClarityFacilitatorFeedback
import java.util.Locale

// Paleta editorial de la guía "Los secretos del orador exitoso"
private val GuidePageBg = Color(0xFFF8FAFC)
private val GuidePaperWhite = Color(0xFFFFFFFF)
private val GuideNavyTitle = Color(0xFF1B2B40)
private val GuideTealSub = Color(0xFF2B5B6C)
private val GuideBodyText = Color(0xFF263238)
private val GuideMutedSlate = Color(0xFF64748B)
private val GuideSoftBoxBg = Color(0xFFF1F5F8)
private val GuideSoftBorder = Color(0xFFCBD5E1)
private val GuideEmerald = Color(0xFF059669)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AisoClarityGuideScreen(
    onBack: () -> Unit,
    viewModel: AisoClarityGuideViewModel = viewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.initializeIfNeeded(context)
    }

    val selectedChapterIndex by viewModel.selectedChapterIndex.collectAsState()
    val exerciseAnswers by viewModel.exerciseAnswers.collectAsState()
    val feedbackByExercise by viewModel.feedbackByExercise.collectAsState()
    val evaluatingExercises by viewModel.evaluatingExercises.collectAsState()
    val practicedTwisters by viewModel.practicedTwisters.collectAsState()
    val selectedStagePoint by viewModel.selectedStagePoint.collectAsState()
    val isExportingPdf by viewModel.isExportingPdf.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val chapters = AisoClarityGuideRepository.chapters
    val activeChapter = chapters.getOrElse(selectedChapterIndex) { chapters.first() }

    val completedCount = remember(exerciseAnswers) {
        exerciseAnswers.values.count { it.isNotBlank() }
    }
    val totalExercises = AisoClarityGuideRepository.exercisesById.size

    // TextToSpeech para escuchar teoría, ejemplos, poemas y trabalenguas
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

    fun speakText(text: String, rate: Float = 0.96f) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(rate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "clarity_guide_tts_${System.currentTimeMillis()}")
    }

    // Reconocimiento de voz para dictar o practicar cualquier ejercicio o trabalenguas
    var activeVoiceTargetId by remember { mutableStateOf<String?>(null) }
    var lastSpokenTwisterTranscript by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var activeTwisterListeningNumber by remember { mutableStateOf<Int?>(null) }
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

    fun startSpeechListening(forExerciseId: String?, forTwisterNum: Int?) {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(context, "Reconocimiento de voz no disponible en este dispositivo.", Toast.LENGTH_SHORT).show()
            return
        }
        tts?.stop()
        activeVoiceTargetId = forExerciseId
        activeTwisterListeningNumber = forTwisterNum

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                activeVoiceTargetId = null
                activeTwisterListeningNumber = null
                Toast.makeText(context, "No se detectó voz con claridad. Intenta nuevamente.", Toast.LENGTH_SHORT).show()
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty()
                val exId = activeVoiceTargetId
                val twNum = activeTwisterListeningNumber
                activeVoiceTargetId = null
                activeTwisterListeningNumber = null

                if (transcript.isNotBlank()) {
                    if (exId != null) {
                        viewModel.appendVoiceDictationToExercise(context, exId, transcript)
                    } else if (twNum != null) {
                        lastSpokenTwisterTranscript = twNum to transcript
                        if (!practicedTwisters.contains(twNum)) {
                            viewModel.toggleTwisterPracticed(context, twNum)
                        }
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            activeVoiceTargetId = null
            activeTwisterListeningNumber = null
        }
    }

    var pendingExerciseForMic by remember { mutableStateOf<String?>(null) }
    var pendingTwisterForMic by remember { mutableStateOf<Int?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechListening(pendingExerciseForMic, pendingTwisterForMic)
        } else {
            Toast.makeText(context, "Concede permiso de micrófono para dictar o practicar con voz.", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerVoiceForExercise(exerciseId: String) {
        pendingExerciseForMic = exerciseId
        pendingTwisterForMic = null
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startSpeechListening(exerciseId, null)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun triggerVoiceForTwister(twisterNumber: Int) {
        pendingExerciseForMic = null
        pendingTwisterForMic = twisterNumber
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startSpeechListening(null, twisterNumber)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.writeWorkbookPdfToCustomUri(context, uri) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        containerColor = GuidePageBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Los secretos del orador exitoso",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.5.sp,
                            color = GuideNavyTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Guía práctica de oratoria • $completedCount/$totalExercises ejercicios realizados",
                            fontSize = 11.sp,
                            color = GuideTealSub,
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
                        modifier = Modifier.testTag("clarity_guide_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = GuideNavyTitle
                        )
                    }
                },
                actions = {
                    if (completedCount > 0) {
                        TextButton(
                            onClick = {
                                viewModel.exportCompletedWorkbookToDownloads(context) { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            enabled = !isExportingPdf,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("clarity_export_pdf_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Descargar mis ejercicios realizados",
                                tint = GuideNavyTitle,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mis ejercicios",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GuideNavyTitle
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GuidePaperWhite
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(GuidePageBg)
                .padding(innerPadding)
        ) {
            HorizontalDivider(color = GuideSoftBorder, thickness = 1.dp)

            // Selector horizontal de los 10 Capítulos (Págs. 1 a 22)
            Surface(
                color = GuidePaperWhite,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(chapters) { index, chapter ->
                        val isSelected = index == selectedChapterIndex
                        Surface(
                            onClick = {
                                tts?.stop()
                                viewModel.selectChapter(index)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) GuideNavyTitle else GuideSoftBoxBg,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) GuideNavyTitle else GuideSoftBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = chapter.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else GuideNavyTitle
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSelected) Color.White.copy(alpha = 0.2f) else Color.White
                                ) {
                                    Text(
                                        text = chapter.pageRange,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else GuideTealSub,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Alertas de error o estado
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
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
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color(0xFF991B1B),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = GuideEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusMessage.orEmpty(),
                            fontSize = 12.sp,
                            color = Color(0xFF065F46),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearStatus() },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color(0xFF065F46),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Contenido del Capítulo Activo
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (selectedChapterIndex) {
                    0 -> {
                        item {
                            Chapter0CoverAndMethodology(
                                onSpeak = { speakText(it) }
                            )
                        }
                    }
                    1 -> {
                        item {
                            Chapter1MapsOfSpeech(
                                onSpeak = { speakText(it) }
                            )
                        }
                    }
                    2 -> {
                        item {
                            Chapter2TheElevenSteps(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    3 -> {
                        item {
                            Chapter3AisoMethodAndModelSpeeches(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    4 -> {
                        item {
                            Chapter4MySpeechWorksheet(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) },
                                onEvaluateFullSpeech = { viewModel.evaluateFullElevenStepsSpeech(context) }
                            )
                        }
                    }
                    5 -> {
                        item {
                            Chapter5OpeningTechniques(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    6 -> {
                        item {
                            Chapter6ClosingTechniques(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    7 -> {
                        item {
                            Chapter7PersuadeAndEmotionalIntelligence(
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    8 -> {
                        item {
                            Chapter8VoiceHandsAndNinePoints(
                                selectedStagePoint = selectedStagePoint,
                                onSelectStagePoint = { r, c -> viewModel.selectStagePoint(r, c) },
                                exerciseAnswers = exerciseAnswers,
                                feedbackByExercise = feedbackByExercise,
                                evaluatingExercises = evaluatingExercises,
                                activeVoiceTargetId = activeVoiceTargetId,
                                onUpdateAnswer = { id, text -> viewModel.updateExerciseAnswer(context, id, text) },
                                onDictateVoice = { id -> triggerVoiceForExercise(id) },
                                onSpeakText = { speakText(it) },
                                onRequestAiCorrection = { spec -> viewModel.requestLiveFacilitatorCorrection(context, spec) }
                            )
                        }
                    }
                    9 -> {
                        item {
                            Chapter9PoemsAndFiftyTongueTwisters(
                                practicedTwisters = practicedTwisters,
                                activeTwisterListeningNumber = activeTwisterListeningNumber,
                                lastSpokenTwisterTranscript = lastSpokenTwisterTranscript,
                                onToggleTwisterPracticed = { num -> viewModel.toggleTwisterPracticed(context, num) },
                                onPracticeTwisterMic = { num -> triggerVoiceForTwister(num) },
                                onSpeakText = { text, rate -> speakText(text, rate) }
                            )
                        }
                    }
                }

                // Navegación inferior entre capítulos + botón de descarga de PDF
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
                        border = BorderStroke(1.dp, GuideSoftBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (selectedChapterIndex > 0) {
                                            tts?.stop()
                                            viewModel.selectChapter(selectedChapterIndex - 1)
                                        }
                                    },
                                    enabled = selectedChapterIndex > 0,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Anterior", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Text(
                                    text = "${activeChapter.pageRange} • Cap. ${selectedChapterIndex + 1}/10",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GuideMutedSlate
                                )

                                Button(
                                    onClick = {
                                        if (selectedChapterIndex < chapters.lastIndex) {
                                            tts?.stop()
                                            viewModel.selectChapter(selectedChapterIndex + 1)
                                        }
                                    },
                                    enabled = selectedChapterIndex < chapters.lastIndex,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GuideNavyTitle)
                                ) {
                                    Text("Siguiente", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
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
}

@Composable
private fun PageHeaderLabel(
    pageText: String,
    kicker: String,
    title: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = kicker.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = GuideNavyTitle,
                letterSpacing = 0.8.sp
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = GuideSoftBoxBg,
                border = BorderStroke(1.dp, GuideSoftBorder)
            ) {
                Text(
                    text = pageText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = GuideTealSub,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GuideNavyTitle,
            lineHeight = 28.sp
        )
    }
}

/**
 * Componente interactivo para todos los ejercicios escritos y orales de la guía.
 */
@Composable
private fun InteractiveWorkbookExerciseCard(
    spec: ClarityExerciseSpec,
    currentAnswer: String,
    feedback: ClarityFacilitatorFeedback?,
    isEvaluating: Boolean,
    isListeningVoice: Boolean,
    onAnswerChange: (String) -> Unit,
    onDictateVoice: () -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
        border = BorderStroke(1.5.dp, GuideTealSub.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = GuideNavyTitle
                    ) {
                        Text(
                            text = "EJERCICIO • PÁG. ${spec.pageNumber}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = spec.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = GuideNavyTitle
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fórmula destacada tal cual aparece en el PDF
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GuideSoftBoxBg,
                border = BorderStroke(1.dp, GuideSoftBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = spec.formulaText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (spec.modelExample.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "EJEMPLO DE LA GUÍA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GuideTealSub
                            )
                            IconButton(
                                onClick = { onSpeakText(spec.modelExample) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar ejemplo",
                                    tint = GuideTealSub,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = spec.modelExample,
                            fontSize = 13.sp,
                            color = GuideBodyText,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "MI EJEMPLO — ${spec.instruction}",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = GuideBodyText
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = currentAnswer,
                onValueChange = onAnswerChange,
                placeholder = {
                    Text(
                        text = spec.placeholder,
                        fontSize = 12.sp,
                        color = GuideMutedSlate
                    )
                },
                minLines = spec.minLines,
                maxLines = 8,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GuideNavyTitle,
                    unfocusedBorderColor = GuideSoftBorder,
                    focusedTextColor = GuideNavyTitle,
                    unfocusedTextColor = GuideNavyTitle,
                    focusedContainerColor = Color(0xFFFCFDFE),
                    unfocusedContainerColor = Color(0xFFFCFDFE)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workbook_input_${spec.id}")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Controles interactivos: Dictar con Voz, Escuchar mi ejemplo y Corrección en Vivo AISO IA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDictateVoice,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isListeningVoice) Color(0xFFFEE2E2) else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isListeningVoice) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Dictar por voz",
                        tint = if (isListeningVoice) Color(0xFFDC2626) else GuideNavyTitle,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isListeningVoice) "Escuchando..." else "Dictar Voz",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isListeningVoice) Color(0xFFDC2626) else GuideNavyTitle
                    )
                }

                if (currentAnswer.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onSpeakText(currentAnswer) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar mi texto",
                            tint = GuideTealSub,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Escuchar",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = GuideTealSub
                        )
                    }
                }

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onRequestAiCorrection()
                    },
                    enabled = !isEvaluating && currentAnswer.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuideNavyTitle,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isEvaluating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Revisando...", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Corrección AISO IA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Retroalimentación en vivo: "Una prioridad por ronda"
            if (feedback != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CORRECCIÓN EN VIVO AISO IA (1 PRIORIDAD POR RONDA)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF065F46)
                            )
                            IconButton(
                                onClick = { onSpeakText("${feedback.whatAlreadyWorks}. Prioridad para esta ronda: ${feedback.onePriorityImprovement}. Ensaya así: ${feedback.suggestedRehearsalText}") },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar corrección",
                                    tint = Color(0xFF065F46),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = "✓ Lo que ya funciona: ${feedback.whatAlreadyWorks}",
                            fontSize = 12.sp,
                            color = Color(0xFF064E3B),
                            lineHeight = 17.sp
                        )
                        Text(
                            text = "★ Prioridad de esta ronda: ${feedback.onePriorityImprovement}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857),
                            lineHeight = 17.sp
                        )
                        if (feedback.suggestedRehearsalText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Propuesta para ensayar en voz alta:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GuideTealSub
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = feedback.suggestedRehearsalText,
                                        fontSize = 12.5.sp,
                                        color = GuideNavyTitle,
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * CAPÍTULO 0 (Páginas 1 y 2): Portada Oficial y Metodología de la Academia
 */
@Composable
private fun Chapter0CoverAndMethodology(
    onSpeak: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 1: Portada oficial de Los secretos del orador exitoso
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(4.dp)
                        .background(GuideNavyTitle)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "A I S O",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "LOS SECRETOS DEL\nORADOR EXITOSO",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = GuideNavyTitle,
                    lineHeight = 34.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Guía práctica de oratoria",
                    fontSize = 18.sp,
                    color = GuideTealSub,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Cuaderno de formación y ejercicios",
                    fontSize = 14.sp,
                    color = GuideTealSub
                )
                Spacer(modifier = Modifier.height(32.dp))
                HorizontalDivider(color = GuideSoftBorder)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Carlos Enrique Lopez Adames",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Presidente fundador de AISO",
                    fontSize = 13.sp,
                    color = GuideTealSub
                )
            }
        }

        // PÁGINA 2: La Metodología de la Academia
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PageHeaderLabel(
                        pageText = "Pág. 2",
                        kicker = "LA METODOLOGÍA DE LA ACADEMIA",
                        title = "Por qué en AISO aprendemos practicando"
                    )
                }

                val p1 = "Desde 2017, AISO acerca el poder de la oratoria a la vida personal, laboral y profesional. Tiene sedes en Valencia, Caracas, Maracay, Lechería, Barquisimeto y Barinas, y sigue expandiéndose. Durante la pandemia, sus clases virtuales llegaron a Latinoamérica, Estados Unidos y Europa. Más de 7000 personas se han formado con una metodología que combina teoría y práctica."
                val p2 = "Saber cómo se organiza un discurso es solo el comienzo: expresarlo ante otros requiere hacerlo. Por eso la práctica ocupa el centro de cada clase. Cada ejercicio trabaja una parte de la comunicación y, en la corrección en vivo, el facilitador observa, propone una mejora y te deja ensayarla de nuevo. Por ejemplo, si pasas del concepto a una historia sin conectarlos, te pedirá una frase puente; la dices, repites el fragmento y compruebas si se entiende mejor. Trabajamos una prioridad por ronda para cambiar algo concreto y conservar lo que ya funciona."
                val p3 = "Estas habilidades sirven para exponer, participar en reuniones, explicar propuestas y conversar en familia, estudio, trabajo y comunidad. Este cuaderno prepara el trabajo oral: escribe tus ideas, ensaya, recibe una observación y vuelve a intentarlo. No necesitas sentirte completamente seguro para empezar."

                Text(text = p1, fontSize = 14.sp, color = GuideBodyText, lineHeight = 21.sp)
                Text(text = p2, fontSize = 14.sp, color = GuideBodyText, lineHeight = 21.sp)
                Text(text = p3, fontSize = 14.sp, color = GuideBodyText, lineHeight = 21.sp)

                OutlinedButton(
                    onClick = { onSpeak("$p1 $p2 $p3") },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = GuideNavyTitle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escuchar Metodología AISO", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GuideNavyTitle)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Qué entrenamos en las clases",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )

                val pillars = listOf(
                    "Improvisación y creatividad" to "Temas inesperados para producir ideas y sostener un discurso con poca preparación. En la ficción puedes inventar personajes e historias; en una exposición factual, los datos se verifican.",
                    "Trabalenguas y pronunciación" to "Empieza despacio, conserva las terminaciones y acelera solo si el mensaje sigue claro. La meta es hacerse entender, no borrar tu acento ni competir en velocidad.",
                    "Temas distópicos o polémicos" to "Imaginar una sociedad sin libros o defender una postura inesperada te obliga a buscar razones y anticipar preguntas. Defiende las ideas de tu papel sin atacar a las personas.",
                    "Once pasos e interacción" to "Un recorrido para entrar, iniciar, desarrollar y cerrar. Con esa estructura clara te quedan recursos para atender al público, aclarar dudas y ajustar la explicación."
                )

                pillars.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (title, desc) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GuideSoftBoxBg,
                                border = BorderStroke(1.dp, GuideSoftBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp,
                                        color = GuideNavyTitle
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = desc,
                                        fontSize = 12.sp,
                                        color = GuideBodyText,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Nota al pie con barra lateral igual que en la página 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(34.dp)
                            .background(GuideTealSub)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "En las páginas siguientes encontrarás mapas, textos modelo y ejercicios. Combina la preparación escrita con la práctica en clase.",
                        fontSize = 12.5.sp,
                        fontStyle = FontStyle.Italic,
                        color = GuideBodyText
                    )
                }
            }
        }
    }
}

/**
 * CAPÍTULO 1 (Páginas 3 y 4): Mapas del Discurso (Inicio, Método AISO, Conclusión y Los Once Pasos)
 */
@Composable
private fun Chapter1MapsOfSpeech(
    onSpeak: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 3: Cómo empezar y cómo desarrollar
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 3",
                    kicker = "MAPAS DEL DISCURSO",
                    title = "Cómo empezar y cómo desarrollar"
                )

                Text(
                    text = "Cuatro técnicas de inicio",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )

                // Cuadrícula 2x2 de las 4 técnicas de inicio tal cual la página 3
                AisoClarityGuideRepository.openingTechniqueMaps.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { card ->
                            FlowMapDiagramCard(
                                card = card,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Text(
                    text = "Preguntas, frases, datos e historias abren el encuentro por caminos distintos. Cada técnica se desarrolla con ejemplo en las páginas de ejercicios.",
                    fontSize = 12.5.sp,
                    color = GuideMutedSlate,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "El método AISO",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )

                // Diagrama de 3 columnas: 1 CONCEPTO -> 2 HISTORIA -> 3 TÉCNICAS O CONSEJOS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AisoMethodPhaseBox(
                        number = "1",
                        title = "CONCEPTO",
                        subtitle = "Comprender",
                        bullets = listOf("Qué es", "Qué lo caracteriza", "Por qué importa"),
                        modifier = Modifier.weight(1f)
                    )
                    AisoMethodPhaseBox(
                        number = "2",
                        title = "HISTORIA",
                        subtitle = "Dar vida a la idea",
                        bullets = listOf("Una situación", "Lo que sucede", "Su relación con el concepto"),
                        modifier = Modifier.weight(1f)
                    )
                    AisoMethodPhaseBox(
                        number = "3",
                        title = "TÉCNICAS O CONSEJOS",
                        subtitle = "Llevarlo a la práctica",
                        bullets = listOf("Qué podemos hacer", "Cómo hacerlo", "Razones y límites"),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "INICIO → DESARROLLO → CONCLUSIÓN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "El concepto hace comprender el tema; la historia lo muestra en una situación; las técnicas o consejos ofrecen cómo aplicarlo. Las transiciones explican la relación entre fases.",
                    fontSize = 12.5.sp,
                    color = GuideMutedSlate,
                    lineHeight = 18.sp
                )
            }
        }

        // PÁGINA 4: Cómo cerrar y el recorrido completo (Cuatro técnicas de conclusión + Los once pasos)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 4",
                    kicker = "MAPAS DEL DISCURSO",
                    title = "Cómo cerrar y el recorrido completo"
                )

                Text(
                    text = "Cuatro técnicas de conclusión",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )

                AisoClarityGuideRepository.closingTechniqueMaps.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { card ->
                            FlowMapDiagramCard(
                                card = card,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Text(
                    text = "La dinámica propone una actividad, el énfasis destaca las ideas centrales, la invitación ofrece una acción y la visualización presenta un futuro posible.",
                    fontSize = 12.5.sp,
                    color = GuideMutedSlate,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Los once pasos",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GuideNavyTitle
                    )
                    TextButton(
                        onClick = {
                            val allStepsText = AisoClarityGuideRepository.elevenStepsSummary
                                .joinToString(". ") { "Paso ${it.first}: ${it.second}" }
                            onSpeak("Los once pasos del método AISO. $allStepsText")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = GuideTealSub,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Escuchar los 11 pasos", fontSize = 11.sp, color = GuideTealSub, fontWeight = FontWeight.Bold)
                    }
                }

                // Mapa vertical con flechas de los 11 pasos igual a la página 4
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AisoClarityGuideRepository.elevenStepsSummary.forEachIndexed { idx, (num, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GuideSoftBoxBg,
                            border = BorderStroke(1.dp, GuideSoftBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = GuideNavyTitle,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$num",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = label,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GuideNavyTitle
                                )
                            }
                        }
                        if (idx < AisoClarityGuideRepository.elevenStepsSummary.lastIndex) {
                            Text(
                                text = "↓",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = GuideTealSub
                            )
                        }
                    }
                }

                // Recuadro inferior: Cómo usar los once pasos
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GuideSoftBoxBg,
                    border = BorderStroke(1.dp, GuideSoftBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Cómo usar los once pasos",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = GuideNavyTitle
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Una presentación empieza antes de la primera frase y termina después de la última. Usa los pasos como guía de ensayo, no como un guion rígido: si ya te presentaron, si hablas sentado o a distancia, adapta cada paso sin perder su intención.",
                            fontSize = 13.sp,
                            color = GuideBodyText,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowMapDiagramCard(
    card: ClarityFlowMapCard,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GuideSoftBoxBg,
        border = BorderStroke(1.dp, GuideSoftBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = GuideNavyTitle
                ) {
                    Text(
                        text = card.numberBadge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = card.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            card.steps.forEachIndexed { idx, step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(GuideMutedSlate)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = step,
                        fontSize = 12.sp,
                        color = GuideBodyText,
                        lineHeight = 15.sp
                    )
                }
                if (idx < card.steps.lastIndex) {
                    Text(
                        text = "↓",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GuideTealSub,
                        modifier = Modifier.padding(start = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AisoMethodPhaseBox(
    number: String,
    title: String,
    subtitle: String,
    bullets: List<String>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GuideSoftBoxBg,
        border = BorderStroke(1.dp, GuideSoftBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Surface(
                shape = CircleShape,
                color = GuideNavyTitle,
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = number,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = GuideNavyTitle
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = GuideBodyText
            )
            Spacer(modifier = Modifier.height(4.dp))
            bullets.forEach { b ->
                Text(
                    text = b,
                    fontSize = 11.sp,
                    color = GuideBodyText,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

/**
 * CAPÍTULO 2 (Páginas 5 y 6): Los Once Pasos — Preparar el encuentro, presentarte, desarrollar y cerrar
 */
@Composable
private fun Chapter2TheElevenSteps(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 5: Preparar el encuentro y presentarte
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 5",
                    kicker = "LOS ONCE PASOS",
                    title = "Preparar el encuentro y presentarte"
                )

                // Pasos 1, 2 y 3
                AisoClarityGuideRepository.elevenStepsDetailedPage5.take(3).forEach { (num, title, body) ->
                    StepNumberedParagraph(number = num, boldTitle = title, body = body)
                }

                // Ejercicio 1 de la Página 5
                AisoClarityGuideRepository.exercisesById["p5_formula_1_3"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }

                // Pasos 4 y 5
                AisoClarityGuideRepository.elevenStepsDetailedPage5.drop(3).forEach { (num, title, body) ->
                    StepNumberedParagraph(number = num, boldTitle = title, body = body)
                }

                // Ejercicio 2 de la Página 5
                AisoClarityGuideRepository.exercisesById["p5_formula_4_5"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }
            }
        }

        // PÁGINA 6: Desarrollar y cerrar
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 6",
                    kicker = "LOS ONCE PASOS",
                    title = "Desarrollar y cerrar"
                )

                // Pasos 6 y 7
                AisoClarityGuideRepository.elevenStepsDetailedPage6.take(2).forEach { (num, title, body) ->
                    StepNumberedParagraph(number = num, boldTitle = title, body = body)
                }

                // Ejercicio 1 de la Página 6
                AisoClarityGuideRepository.exercisesById["p6_formula_6_7"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }

                // Pasos 8, 9, 10 y 11
                AisoClarityGuideRepository.elevenStepsDetailedPage6.drop(2).forEach { (num, title, body) ->
                    StepNumberedParagraph(number = num, boldTitle = title, body = body)
                }

                // Ejercicio 2 de la Página 6
                AisoClarityGuideRepository.exercisesById["p6_formula_8_11"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepNumberedParagraph(
    number: Int,
    boldTitle: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = GuideNavyTitle,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "$number",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = boldTitle,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.5.sp,
                color = GuideNavyTitle
            )
            Text(
                text = body,
                fontSize = 13.5.sp,
                color = GuideBodyText,
                lineHeight = 20.sp
            )
        }
    }
}

/**
 * CAPÍTULO 3 (Páginas 7 a 10): El Método AISO, La interacción con el público y Discursos Modelo 1 y 2
 */
@Composable
private fun Chapter3AisoMethodAndModelSpeeches(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 7: El Método AISO (Concepto -> Historia -> Técnicas o consejos)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 7",
                    kicker = "EL MÉTODO AISO",
                    title = "Concepto → Historia → Técnicas o consejos"
                )

                Text(
                    text = "Un tema parece enorme hasta que encuentras un recorrido para explicarlo. Primero ayudas a comprender, luego lo conectas con una situación y al final ofreces cómo aplicarlo. El método organiza el paso 7 (desarrollo); no sustituye la apertura ni el cierre de los once pasos.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "1 · Concepto",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Explica con palabras sencillas qué es el tema, sus características relevantes y por qué importa. Selecciona un enfoque: no todo lo que existe sobre el tema, sino lo que sirve a esta intervención. Una característica observable se describe; una cifra, una propiedad médica o una conclusión científica necesitan respaldo.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "2 · Historia",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Lleva la idea a una situación: experiencia propia, escena hipotética identificada como tal o episodio documentado, siempre relacionada con el concepto. Cuenta quién participa, qué sucede y qué deja. No atribuyas a personas reales palabras no documentadas, y en tus recuerdos distingue lo que pasó de lo que interpretas hoy. Una historia ilustra; no demuestra una regla universal.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "3 · Técnicas o consejos",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Ofrece acciones que el público pueda probar. Una técnica explica cómo hacer algo; un consejo orienta una decisión. En lugar de «sean mejores», explica cómo comprobar que entendiste una pregunta. Da una razón y, si corresponde, un límite: no conviertas el entusiasmo en promesas.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "Las transiciones",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Concepto → historia: «Para ver esta idea en una situación concreta…». Si no encuentras el puente, quizá necesitas otra historia. Historia → consejos: «A partir de esta escena, propongo…» o «¿Cómo llevamos esta idea a la práctica?». No extraigas una recomendación que el relato no sostiene.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                // Ejercicio interactivo "Tu práctica" de la Página 7
                AisoClarityGuideRepository.exercisesById["p7_metodo_aiso_practica"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }
            }
        }

        // PÁGINA 8: La interacción con el público
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 8",
                    kicker = "EL MÉTODO AISO EN EL ENCUENTRO",
                    title = "La interacción con el público"
                )

                Text(
                    text = "Una IA puede ayudarte a redactar un texto; el valor del orador está en escuchar a quienes están presentes y responder a lo que ocurre. Interactuar permite comprobar si una idea se entiende y adaptarla. Cada intervención debe ayudar a comprender o aplicar el tema, no ser una pregunta por obligación.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                val interactionBlocks = listOf(
                    "De lo general a un caso concreto" to "Pregunta: «¿Les ha pasado tener una idea clara que se desordenó al explicarla?». Invita sin imponer: «¿Alguien quisiera compartir un caso?» y, si alguien se ofrece: «¿Qué fue lo más difícil de explicar?».",
                    "Proponer una actividad breve" to "«En parejas, expliquen en una frase qué aporta una pausa; luego escuchemos dos ejemplos». Explica el propósito y permite observar a quien prefiera no intervenir.",
                    "Escuchar a una o varias personas" to "Pide otra perspectiva («¿Quién lo resolvió distinto?»). No termines la frase del participante; resume («Entonces te ayudó ordenar primero la idea principal»), comprueba y conecta con el contenido.",
                    "Retomar el hilo con respeto" to "Agradece y muestra qué añade el aporte. Si se aleja del tema: «Es interesante; terminemos esta idea y lo retomamos después». Reparte turnos, cuida el tiempo y nunca expongas o ridiculices a nadie."
                )

                interactionBlocks.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { (title, desc) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GuideSoftBoxBg,
                                border = BorderStroke(1.dp, GuideSoftBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = GuideNavyTitle
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = desc,
                                        fontSize = 12.sp,
                                        color = GuideBodyText,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // DISCURSOS MODELO 1 Y 2 (Páginas 8, 9 y 10)
        AisoClarityGuideRepository.modelSpeeches.forEach { speech ->
            ModelSpeechCard(
                speech = speech,
                onSpeak = onSpeakText
            )
        }
    }
}

@Composable
private fun ModelSpeechCard(
    speech: ClarityModelSpeech,
    onSpeak: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
        border = BorderStroke(1.dp, GuideSoftBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PageHeaderLabel(
                pageText = speech.pages,
                kicker = "DISCURSO MODELO ${speech.number}",
                title = speech.title
            )

            OutlinedButton(
                onClick = {
                    onSpeak(
                        "Discurso modelo ${speech.number}: ${speech.title}. " +
                            "${speech.saludoInicioNombreTema} ${speech.concepto} ${speech.historia} ${speech.tecnicasOConsejos} ${speech.conclusionYGracias}"
                    )
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = GuideNavyTitle,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Escuchar Discurso Modelo ${speech.number} Completo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GuideNavyTitle
                )
            }

            val sections = listOf(
                "SALUDO, INICIO, NOMBRE Y TEMA" to speech.saludoInicioNombreTema,
                "CONCEPTO" to speech.concepto,
                "HISTORIA" to speech.historia,
                "TÉCNICAS O CONSEJOS" to speech.tecnicasOConsejos,
                "CONCLUSIÓN Y GRACIAS" to speech.conclusionYGracias
            )

            sections.forEach { (header, text) ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = header,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GuideNavyTitle,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = text,
                        fontSize = 13.5.sp,
                        color = GuideBodyText,
                        lineHeight = 20.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(38.dp)
                        .background(GuideTealSub)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = speech.didacticalNote,
                    fontSize = 12.5.sp,
                    fontStyle = FontStyle.Italic,
                    color = GuideBodyText
                )
            }
        }
    }
}

/**
 * CAPÍTULO 4 (Páginas 10 y 11): MI DISCURSO · 1 DE 2 y 2 DE 2 (Ensayo completo de los once pasos)
 */
@Composable
private fun Chapter4MySpeechWorksheet(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit,
    onEvaluateFullSpeech: () -> Unit
) {
    val page10Ids = listOf(
        "p10_mi_discurso_1", "p10_mi_discurso_2", "p10_mi_discurso_3",
        "p10_mi_discurso_4", "p10_mi_discurso_5", "p10_mi_discurso_6"
    )
    val page11Ids = listOf(
        "p11_mi_discurso_7_concepto", "p11_mi_discurso_7_historia", "p11_mi_discurso_7_consejos",
        "p11_mi_discurso_8", "p11_mi_discurso_9", "p11_mi_discurso_10",
        "p11_mi_discurso_11", "p11_mi_discurso_ajuste"
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PageHeaderLabel(
                    pageText = "Págs. 10–11",
                    kicker = "MI DISCURSO · 1 DE 2 Y 2 DE 2",
                    title = "Ensayo completo de los once pasos"
                )
                Text(
                    text = "Usa el mismo tema y la misma audiencia en ambas hojas. Describe tus acciones y escribe las palabras que te servirán para el ensayo oral.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onEvaluateFullSpeech,
                        enabled = !evaluatingExercises.contains("p11_mi_discurso_ajuste"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GuideNavyTitle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Evaluar Mis 11 Pasos con AISO IA",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val combined = (page10Ids + page11Ids.dropLast(1))
                                .mapNotNull { exerciseAnswers[it]?.takeIf { s -> s.isNotBlank() } }
                                .joinToString(". ")
                            if (combined.isNotBlank()) {
                                onSpeakText(combined)
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = GuideTealSub,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Oír Todo", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GuideTealSub)
                    }
                }
            }
        }

        // Hoja 1 de 2 (Página 10)
        Text(
            text = "MI DISCURSO · 1 DE 2 (Pág. 10)",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GuideNavyTitle
        )
        page10Ids.forEach { id ->
            AisoClarityGuideRepository.exercisesById[id]?.let { spec ->
                InteractiveWorkbookExerciseCard(
                    spec = spec,
                    currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                    feedback = feedbackByExercise[spec.id],
                    isEvaluating = evaluatingExercises.contains(spec.id),
                    isListeningVoice = activeVoiceTargetId == spec.id,
                    onAnswerChange = { onUpdateAnswer(spec.id, it) },
                    onDictateVoice = { onDictateVoice(spec.id) },
                    onSpeakText = onSpeakText,
                    onRequestAiCorrection = { onRequestAiCorrection(spec) }
                )
            }
        }

        // Hoja 2 de 2 (Página 11)
        Text(
            text = "MI DISCURSO · 2 DE 2 — Desarrollo, cierre y nuevo ensayo (Pág. 11)",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = GuideNavyTitle
        )
        page11Ids.forEach { id ->
            AisoClarityGuideRepository.exercisesById[id]?.let { spec ->
                InteractiveWorkbookExerciseCard(
                    spec = spec,
                    currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                    feedback = feedbackByExercise[spec.id],
                    isEvaluating = evaluatingExercises.contains(spec.id),
                    isListeningVoice = activeVoiceTargetId == spec.id,
                    onAnswerChange = { onUpdateAnswer(spec.id, it) },
                    onDictateVoice = { onDictateVoice(spec.id) },
                    onSpeakText = onSpeakText,
                    onRequestAiCorrection = { onRequestAiCorrection(spec) }
                )
            }
        }
    }
}

/**
 * CAPÍTULO 5 (Páginas 12 y 13): Técnicas de Inicio (Preguntas, Frases, Datos e Historias)
 */
@Composable
private fun Chapter5OpeningTechniques(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    val ids = listOf(
        "p12_inicio_preguntas",
        "p12_inicio_frases",
        "p13_inicio_datos",
        "p13_inicio_historias"
    )
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                PageHeaderLabel(
                    pageText = "Págs. 12–13",
                    kicker = "TÉCNICAS DE INICIO",
                    title = "Preguntas, Frases, Datos e Historias"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Practica cada una de las cuatro fórmulas de inicio del cuaderno. Escucha el ejemplo oficial, escribe o dicta «MI EJEMPLO» y solicita la corrección en vivo de AISO IA.",
                    fontSize = 13.sp,
                    color = GuideBodyText,
                    lineHeight = 19.sp
                )
            }
        }

        ids.forEach { id ->
            AisoClarityGuideRepository.exercisesById[id]?.let { spec ->
                InteractiveWorkbookExerciseCard(
                    spec = spec,
                    currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                    feedback = feedbackByExercise[spec.id],
                    isEvaluating = evaluatingExercises.contains(spec.id),
                    isListeningVoice = activeVoiceTargetId == spec.id,
                    onAnswerChange = { onUpdateAnswer(spec.id, it) },
                    onDictateVoice = { onDictateVoice(spec.id) },
                    onSpeakText = onSpeakText,
                    onRequestAiCorrection = { onRequestAiCorrection(spec) }
                )
            }
        }
    }
}

/**
 * CAPÍTULO 6 (Páginas 14 y 15): Técnicas de Conclusión (Dinámica, Énfasis, Invitación y Visualización)
 */
@Composable
private fun Chapter6ClosingTechniques(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    val ids = listOf(
        "p14_conclusion_dinamica",
        "p14_conclusion_enfasis",
        "p15_conclusion_invitacion",
        "p15_conclusion_visualizacion"
    )
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                PageHeaderLabel(
                    pageText = "Págs. 14–15",
                    kicker = "TÉCNICAS DE CONCLUSIÓN",
                    title = "Dinámica, Énfasis, Invitación y Visualización"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Practica las cuatro técnicas de cierre del cuaderno: anunciar la conclusión, aplicar la técnica elegida y decir gracias.",
                    fontSize = 13.sp,
                    color = GuideBodyText,
                    lineHeight = 19.sp
                )
            }
        }

        ids.forEach { id ->
            AisoClarityGuideRepository.exercisesById[id]?.let { spec ->
                InteractiveWorkbookExerciseCard(
                    spec = spec,
                    currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                    feedback = feedbackByExercise[spec.id],
                    isEvaluating = evaluatingExercises.contains(spec.id),
                    isListeningVoice = activeVoiceTargetId == spec.id,
                    onAnswerChange = { onUpdateAnswer(spec.id, it) },
                    onDictateVoice = { onDictateVoice(spec.id) },
                    onSpeakText = onSpeakText,
                    onRequestAiCorrection = { onRequestAiCorrection(spec) }
                )
            }
        }
    }
}

/**
 * CAPÍTULO 7 (Páginas 16 y 17): Persuadir y convencer + Inteligencia emocional al comunicar
 */
@Composable
private fun Chapter7PersuadeAndEmotionalIntelligence(
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 16: Persuadir y convencer
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 16",
                    kicker = "DOS ENFOQUES PARA COMUNICAR",
                    title = "Persuadir y convencer"
                )
                Text(
                    text = "Los separamos para practicar, aunque en la realidad se combinan. Los ejemplos comerciales son hipotéticos.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText
                )

                listOf("p16_persuadir", "p16_convencer").forEach { id ->
                    AisoClarityGuideRepository.exercisesById[id]?.let { spec ->
                        InteractiveWorkbookExerciseCard(
                            spec = spec,
                            currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                            feedback = feedbackByExercise[spec.id],
                            isEvaluating = evaluatingExercises.contains(spec.id),
                            isListeningVoice = activeVoiceTargetId == spec.id,
                            onAnswerChange = { onUpdateAnswer(spec.id, it) },
                            onDictateVoice = { onDictateVoice(spec.id) },
                            onSpeakText = onSpeakText,
                            onRequestAiCorrection = { onRequestAiCorrection(spec) }
                        )
                    }
                }
            }
        }

        // PÁGINA 17: Inteligencia emocional al comunicar y Gestión de participantes conflictivos
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 17",
                    kicker = "CONOCERME Y CONECTAR CON LOS DEMÁS",
                    title = "Inteligencia emocional al comunicar"
                )

                Text(
                    text = "Inteligencia emocional es reconocer y comprender las emociones propias y ajenas para orientar la conducta. No es dejar de sentir, sino elegir una respuesta que cuide el mensaje, la relación y el objetivo. Si los nervios te aceleran, haz una pausa, respira y retoma la idea. En lo cotidiano, separa lo que ocurrió de tu interpretación: «Me preocupó ese comentario; quisiera entender qué quisiste decir».",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )
                Text(
                    text = "Inteligencia intrapersonal es comprender lo que ocurre dentro de ti: emociones, motivos, fortalezas y dificultades. Antes de exponer, define tu propósito; durante, si te aceleras o pierdes el hilo, vuelve a la idea central; después, reconoce un avance y una mejora sin juzgar tu valor por un error.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )
                Text(
                    text = "Inteligencia interpersonal es comprender a los demás y relacionarte con ellos: escuchar, reconocer otras perspectivas y adaptar tu explicación, sin tener que estar de acuerdo con todo ni adivinar pensamientos por un gesto. Escucha la duda completa, resume y responde con un ejemplo; ante un desacuerdo, reconoce la preocupación y sostén tu argumento con respeto.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "Gestión de participantes conflictivos",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )
                Text(
                    text = "Una interrupción también es un momento de comunicación con todo el público, y tu forma de responder muestra cómo conduces el encuentro.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText
                )

                val conflictPrinciples = listOf(
                    "Conserva el autocontrol" to "Pausa antes de responder, tono sereno, sin competir en volumen ni devolver descalificaciones. Atiende la conducta, no etiquetes a la persona: la firmeza es un límite claro, no humillar.",
                    "Transforma la tensión" to "Usa el asunto para aclarar una idea o dar un ejemplo y luego retoma el recorrido.",
                    "Busca lo que aporta" to "Detrás de una crítica puede haber una duda o una expectativa distinta. Pregunta por el punto concreto; reconocer algo válido muestra apertura sin aceptar ataques.",
                    "Cuida el tiempo y al grupo" to "Si se prolonga: «Respondo este punto y continuamos para que todos participen». No necesitas ganar la discusión, sino sostener un espacio para aprender."
                )

                conflictPrinciples.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { (title, desc) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = GuideSoftBoxBg,
                                border = BorderStroke(1.dp, GuideSoftBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = title,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = GuideNavyTitle
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = desc,
                                        fontSize = 12.sp,
                                        color = GuideBodyText,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }

                AisoClarityGuideRepository.exercisesById["p17_participante_conflictivo"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }
            }
        }
    }
}

/**
 * CAPÍTULO 8 (Páginas 18 y 19): Voz y confianza + Manos y movimiento con propósito (Los nueve puntos del escenario)
 */
@Composable
private fun Chapter8VoiceHandsAndNinePoints(
    selectedStagePoint: Pair<Int, Int>,
    onSelectStagePoint: (Int, Int) -> Unit,
    exerciseAnswers: Map<String, String>,
    feedbackByExercise: Map<String, ClarityFacilitatorFeedback>,
    evaluatingExercises: Set<String>,
    activeVoiceTargetId: String?,
    onUpdateAnswer: (String, String) -> Unit,
    onDictateVoice: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRequestAiCorrection: (ClarityExerciseSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 18: Haz que tu voz acompañe el mensaje
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 18",
                    kicker = "VOZ Y CONFIANZA",
                    title = "Haz que tu voz acompañe el mensaje"
                )
                Text(
                    text = "Modular es elegir cómo suena lo que dices según tu intención, el contexto y el público. No cambies la voz constantemente: varíala cuando ayude a comprender o sentir el mensaje.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text("Tono: expresa la intención", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = GuideNavyTitle)
                Text(
                    text = "Combina altura e intención: una pregunta curiosa, una bienvenida cálida, una conclusión decidida. Di «Podemos hacerlo» con duda y luego con confianza: mismas palabras, otro mensaje. Busca naturalidad, sin tonos extremos.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text("Velocidad: da tiempo para comprender", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = GuideNavyTitle)
                Text(
                    text = "Baja el ritmo en ideas nuevas, cifras e instrucciones; acelera un poco al narrar acciones, con buena articulación. Haz pausas junto a lo importante: «La decisión es esta: [pausa] empezar hoy». La pausa también deja pensar al público.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text("Volumen: llega sin gritar", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = GuideNavyTitle)
                Text(
                    text = "Ajústalo al espacio, el ruido y el micrófono, y comprueba que te oigan al fondo. Más energía destaca una idea; bajar el volumen da cercanía si sigue siendo audible. Firmeza no es gritar.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                AisoClarityGuideRepository.exercisesById["p18_ensayo_voz"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }

                Text("Gestionar el miedo escénico", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = GuideNavyTitle)
                Text(
                    text = "Prepara la idea principal y ensaya el inicio en voz alta, primero ante una persona y luego ante grupos mayores. Antes de empezar, apoya bien los pies y respira con comodidad. Si te aceleras, pausa y retoma con una frase sencilla. Centra tu atención en lo que quieres aportar: puedes comunicar bien aunque sientas nervios, y la práctica te ayuda a conocerlos y gestionarlos, aunque no prometa que desaparezcan.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )
            }
        }

        // PÁGINA 19: Manos y movimiento con propósito + Los nueve puntos del escenario
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 19",
                    kicker = "PRESENCIA Y CONEXIÓN",
                    title = "Manos y movimiento con propósito"
                )

                // Los 3 gestos de la Página 19: Palma abierta · Gesto de OK · Pinza
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val gestures = listOf(
                        Triple("Palma abierta", "Acompaña una invitación con apertura y naturalidad", Icons.Default.PanTool),
                        Triple("Gesto de OK", "Señala acuerdo donde es apropiado (cuidar contexto cultural)", Icons.Default.ThumbUpOffAlt),
                        Triple("Pinza", "Pulgar e índice unidos para destacar un detalle preciso", Icons.Default.TouchApp)
                    )
                    gestures.forEach { (title, desc, icon) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GuideSoftBoxBg,
                            border = BorderStroke(1.dp, GuideSoftBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = title,
                                    tint = GuideNavyTitle,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = title,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = GuideNavyTitle,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = desc,
                                    fontSize = 10.5.sp,
                                    color = GuideBodyText,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Usa gestos naturales, visibles y acordes con tus palabras. No son un código universal: la palma abierta acompaña una invitación; el OK señala acuerdo donde es apropiado, pero puede ofender en otros contextos; la pinza (pulgar e índice) destaca un detalle. Evita repetir un gesto por costumbre.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                Text(
                    text = "Los nueve puntos del escenario (Toca un punto para explorar su uso)",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GuideNavyTitle
                )

                // Cuadrícula interactiva 3x3 de Los nueve puntos del escenario tal cual la Página 19
                val rows = listOf("FONDO", "MEDIO", "FRENTE")
                val cols = listOf("IZQUIERDA", "CENTRO", "DERECHA")

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GuideSoftBoxBg,
                    border = BorderStroke(1.5.dp, GuideSoftBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.width(68.dp))
                            cols.forEach { colName ->
                                Text(
                                    text = colName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GuideNavyTitle,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        rows.forEachIndexed { rIdx, rowName ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rowName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GuideNavyTitle,
                                    modifier = Modifier.width(68.dp)
                                )
                                cols.indices.forEach { cIdx ->
                                    val isSelected = selectedStagePoint.first == rIdx && selectedStagePoint.second == cIdx
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            onClick = { onSelectStagePoint(rIdx, cIdx) },
                                            shape = CircleShape,
                                            color = if (isSelected) GuideNavyTitle else Color.White,
                                            border = BorderStroke(
                                                2.dp,
                                                if (isSelected) GuideTealSub else GuideNavyTitle.copy(alpha = 0.4f)
                                            ),
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = "$rowName ${cols[cIdx]}",
                                                    tint = if (isSelected) Color.White else GuideNavyTitle,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Puntos del Público (Vista desde la sala hacia el escenario)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(13) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(GuideMutedSlate.copy(alpha = 0.45f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PÚBLICO · Vista desde la sala hacia el escenario",
                        fontSize = 11.sp,
                        color = GuideMutedSlate,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Explicación dinámica del punto seleccionado en la cuadrícula 3x3
                val selectedRowName = rows.getOrElse(selectedStagePoint.first) { "MEDIO" }
                val selectedColName = cols.getOrElse(selectedStagePoint.second) { "CENTRO" }
                val stageTip = when (selectedStagePoint) {
                    1 to 1 -> "CENTRO MEDIO: Posición base ideal para iniciar tu exposición y presentar la idea central con equilibrio."
                    2 to 0 -> "FRENTE IZQUIERDA: Excelente en el ensayo oficial para acercarte y desarrollar un ejemplo o historia mirando al público."
                    2 to 2 -> "FRENTE DERECHA: Recomendado en el ensayo de la guía para detenerte y pronunciar el cierre o conclusión."
                    2 to 1 -> "FRENTE CENTRO: Máxima cercanía con el público; ideal para una invitación directa o pregunta reflexiva."
                    else -> "$selectedRowName $selectedColName: Desplázate hacia este punto al cambiar de idea y detente con firmeza para desarrollarla."
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "📍 $stageTip",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = GuideNavyTitle,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "Imagina tres franjas (frente, medio y fondo) y tres posiciones laterales. Explóralas al ensayar para ganar soltura; al exponer usa solo las que ayuden al mensaje. Desplázate al cambiar de idea y detente para desarrollarla: acércate al frente para una invitación o usa un lateral para un ejemplo, siempre mirando al público. Adapta el recorrido al espacio y a tu comodidad.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                AisoClarityGuideRepository.exercisesById["p19_ensayo_escenario"]?.let { spec ->
                    InteractiveWorkbookExerciseCard(
                        spec = spec,
                        currentAnswer = exerciseAnswers[spec.id].orEmpty(),
                        feedback = feedbackByExercise[spec.id],
                        isEvaluating = evaluatingExercises.contains(spec.id),
                        isListeningVoice = activeVoiceTargetId == spec.id,
                        onAnswerChange = { onUpdateAnswer(spec.id, it) },
                        onDictateVoice = { onDictateVoice(spec.id) },
                        onSpeakText = onSpeakText,
                        onRequestAiCorrection = { onRequestAiCorrection(spec) }
                    )
                }
            }
        }
    }
}

/**
 * CAPÍTULO 9 (Páginas 20, 21 y 22): Práctica de Declamación (3 Poemas) y Anexo de 50 Trabalenguas
 */
@Composable
private fun Chapter9PoemsAndFiftyTongueTwisters(
    practicedTwisters: Set<Int>,
    activeTwisterListeningNumber: Int?,
    lastSpokenTwisterTranscript: Pair<Int, String>?,
    onToggleTwisterPracticed: (Int) -> Unit,
    onPracticeTwisterMic: (Int) -> Unit,
    onSpeakText: (String, Float) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPageFilter by remember { mutableStateOf(0) } // 0 = Todos (1-50), 20 = Pág. 20 (1-8), 21 = Pág. 21 (9-26), 22 = Pág. 22 (27-50)

    val filteredTwisters = remember(searchQuery, selectedPageFilter) {
        AisoClarityGuideRepository.fiftyTongueTwisters.filter { item ->
            val matchesPage = selectedPageFilter == 0 || item.pageNumber == selectedPageFilter
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.text.lowercase().contains(q) ||
                item.number.toString() == q
            matchesPage && matchesSearch
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // PÁGINA 20: Declamar un poema (Antes de la voz, La ventana, Volver)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Pág. 20",
                    kicker = "PRÁCTICA DE DECLAMACIÓN",
                    title = "Declamar un poema"
                )
                Text(
                    text = "Textos originales. Léelos en voz alta respetando sus imágenes y pausas; prueba una intención y repite variando el ritmo, sin forzar la voz.",
                    fontSize = 13.5.sp,
                    color = GuideBodyText,
                    lineHeight = 20.sp
                )

                AisoClarityGuideRepository.poems.forEach { poem ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GuideSoftBoxBg,
                        border = BorderStroke(1.dp, GuideSoftBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = poem.title,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = GuideNavyTitle
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onSpeakText("${poem.title}. ${poem.verses}", 0.85f) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Escuchar poema pausado",
                                            tint = GuideNavyTitle,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Pausado", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GuideNavyTitle)
                                    }
                                    OutlinedButton(
                                        onClick = { onSpeakText("${poem.title}. ${poem.verses}", 1.0f) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Fluido", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GuideTealSub)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = poem.verses,
                                fontSize = 14.sp,
                                color = GuideBodyText,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }
        }

        // PÁGINAS 20, 21 y 22: Anexo de Práctica — 50 Trabalenguas Oficiales
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = GuidePaperWhite),
            border = BorderStroke(1.dp, GuideSoftBorder)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PageHeaderLabel(
                    pageText = "Págs. 20–22",
                    kicker = "ANEXO DE PRÁCTICA",
                    title = "Trabalenguas (1 al 50)"
                )

                Text(
                    text = "Empieza despacio, conserva las terminaciones y acelera solo si el mensaje sigue claro. Practicados: ${practicedTwisters.size} / 50.",
                    fontSize = 13.sp,
                    color = GuideBodyText
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Buscar entre los 50 trabalenguas (número o palabra)") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Filtro por página original del PDF (Pág. 20, Pág. 21, Pág. 22)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val filters = listOf(
                        0 to "Todos (50)",
                        20 to "Pág. 20 (1–8)",
                        21 to "Pág. 21 (9–26)",
                        22 to "Pág. 22 (27–50)"
                    )
                    filters.forEach { (pageVal, label) ->
                        val isSelected = selectedPageFilter == pageVal
                        Surface(
                            onClick = { selectedPageFilter = pageVal },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) GuideNavyTitle else GuideSoftBoxBg,
                            border = BorderStroke(1.dp, if (isSelected) GuideNavyTitle else GuideSoftBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else GuideNavyTitle,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                filteredTwisters.forEach { item ->
                    val isDone = practicedTwisters.contains(item.number)
                    val isListeningThis = activeTwisterListeningNumber == item.number
                    val transcriptForThis = if (lastSpokenTwisterTranscript?.first == item.number) {
                        lastSpokenTwisterTranscript.second
                    } else null

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDone) Color(0xFFF0FDF4) else GuideSoftBoxBg,
                        border = BorderStroke(
                            1.dp,
                            if (isDone) Color(0xFF86EFAC) else GuideSoftBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.number}. ${item.title}:",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = GuideNavyTitle,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, GuideSoftBorder)
                                ) {
                                    Text(
                                        text = "Pág. ${item.pageNumber}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GuideTealSub,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.text,
                                fontSize = 13.5.sp,
                                color = GuideBodyText,
                                lineHeight = 20.sp
                            )

                            if (!transcriptForThis.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "🎙️ Tu lectura detectada: «$transcriptForThis»",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF065F46),
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onSpeakText("${item.title}. ${item.text}", 0.78f) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar lento",
                                        tint = GuideNavyTitle,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lento", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GuideNavyTitle)
                                }

                                OutlinedButton(
                                    onClick = { onSpeakText("${item.title}. ${item.text}", 1.0f) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("Normal", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GuideTealSub)
                                }

                                Button(
                                    onClick = { onPracticeTwisterMic(item.number) },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isListeningThis) Color(0xFFDC2626) else GuideNavyTitle
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isListeningThis) "Escuchando..." else "Practicar Voz",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(
                                    onClick = { onToggleTwisterPracticed(item.number) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = "Marcar practicado",
                                        tint = if (isDone) GuideEmerald else GuideMutedSlate
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
