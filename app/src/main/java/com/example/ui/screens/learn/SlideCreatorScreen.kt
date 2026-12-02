package com.example.ui.screens.learn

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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.SlideCreatorViewModel
import com.example.viewmodel.SlideDeck
import com.example.viewmodel.SlideItem
import com.example.viewmodel.SlideThemePalette
import java.util.Locale

private val SlideScreenBg = Color(0xFFF8FAFC)
private val SlideCardBg = Color(0xFFFFFFFF)
private val SlideCardBorder = Color(0xFFE2E8F0)
private val SlidePrimaryBlue = Color(0xFF2563EB)
private val SlidePrimaryDark = Color(0xFF0F172A)
private val SlideMutedSlate = Color(0xFF64748B)
private val SlideEmerald = Color(0xFF059669)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlideCreatorScreen(
    onBack: () -> Unit,
    viewModel: SlideCreatorViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        viewModel.initializeIfNeeded(context)
    }

    val currentDeck by viewModel.currentDeck.collectAsState()
    val savedDecks by viewModel.savedDecks.collectAsState()
    val selectedThemeId by viewModel.selectedThemeId.collectAsState()
    val selectedSlideCount by viewModel.selectedSlideCount.collectAsState()
    val currentSlideIndex by viewModel.currentSlideIndex.collectAsState()
    val slideBitmaps by viewModel.slideBitmaps.collectAsState()
    val generatingImageForSlides by viewModel.generatingImageForSlides.collectAsState()
    val isGeneratingDeck by viewModel.isGeneratingDeck.collectAsState()
    val isExportingPdf by viewModel.isExportingPdf.collectAsState()
    val includeSpeakerNotesInPdf by viewModel.includeSpeakerNotesInPdf.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var topicInput by remember { mutableStateOf("") }
    var audienceInput by remember { mutableStateOf("") }
    var presenterInput by remember { mutableStateOf("") }
    var showEditSlideDialog by remember { mutableStateOf(false) }

    // TextToSpeech para ensayar las Notas del Orador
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

    fun speakNotes(text: String) {
        val engine = tts ?: return
        if (!isTtsReady) return
        engine.stop()
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(0.98f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "slide_notes_tts")
    }

    // Selector de fotos de galería (Zero-permission Photo Picker) para la diapositiva actual
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val deck = currentDeck
        val activeSlide = deck?.slides?.getOrNull(currentSlideIndex)
        if (uri != null && activeSlide != null) {
            viewModel.setCustomSlideBitmap(context, activeSlide.slideNumber, uri)
        }
    }

    // Selector del sistema para guardar el PDF donde el usuario prefiera ("Guardar como...")
    val savePdfDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.writePdfToCustomUri(context, uri) { _, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        containerColor = SlideScreenBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Creador de Diapositivas IA",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = SlidePrimaryDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Presentaciones 16:9 con imágenes y descarga en PDF",
                            fontSize = 11.sp,
                            color = SlideMutedSlate,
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
                        modifier = Modifier.testTag("slide_creator_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = SlidePrimaryDark
                        )
                    }
                },
                actions = {
                    if (currentDeck != null) {
                        TextButton(
                            onClick = {
                                tts?.stop()
                                viewModel.startNewPresentationPrompt()
                            },
                            modifier = Modifier.testTag("new_presentation_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCircleOutline,
                                contentDescription = null,
                                tint = SlidePrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Nueva",
                                color = SlidePrimaryBlue,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SlideScreenBg)
                .padding(innerPadding)
        ) {
            HorizontalDivider(color = SlideCardBorder, thickness = 1.dp)

            // Banner de error
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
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
                            color = Color(0xFF991B1B),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearError() },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color(0xFF991B1B),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Banner de estado informativo
            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = SlidePrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusMessage.orEmpty(),
                            color = Color(0xFF1E3A8A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearStatus() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar estado",
                                tint = Color(0xFF1E3A8A),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            val activeDeck = currentDeck
            if (activeDeck == null) {
                SlideGeneratorFormContent(
                    topicInput = topicInput,
                    onTopicChange = { topicInput = it },
                    audienceInput = audienceInput,
                    onAudienceChange = { audienceInput = it },
                    presenterInput = presenterInput,
                    onPresenterChange = { presenterInput = it },
                    availableThemes = viewModel.availableThemes,
                    selectedThemeId = selectedThemeId,
                    onSelectTheme = { viewModel.selectTheme(it) },
                    slideCountOptions = viewModel.slideCountOptions,
                    selectedSlideCount = selectedSlideCount,
                    onSelectSlideCount = { viewModel.selectSlideCount(it) },
                    isGenerating = isGeneratingDeck,
                    savedDecks = savedDecks,
                    onSelectSavedDeck = { viewModel.selectSavedDeck(it) },
                    onDeleteSavedDeck = { viewModel.deleteSavedDeck(context, it) },
                    onGenerateClick = {
                        focusManager.clearFocus()
                        viewModel.generatePresentation(
                            context = context,
                            rawTopic = topicInput,
                            audienceAndGoal = audienceInput,
                            presenterName = presenterInput,
                            autoGenerateImages = true
                        )
                    }
                )
            } else {
                val activeSlide = activeDeck.slides.getOrNull(currentSlideIndex)
                    ?: activeDeck.slides.first()
                val activeTheme = viewModel.getThemeById(activeDeck.themeId)
                val currentCustomBitmap = slideBitmaps[viewModel.bitmapKey(activeDeck.id, activeSlide.slideNumber)]
                val isGeneratingThisImage = generatingImageForSlides.contains(activeSlide.slideNumber)

                SlideDeckWorkspaceContent(
                    deck = activeDeck,
                    activeSlide = activeSlide,
                    currentSlideIndex = currentSlideIndex,
                    activeTheme = activeTheme,
                    availableThemes = viewModel.availableThemes,
                    customBitmap = currentCustomBitmap,
                    slideBitmaps = slideBitmaps,
                    isGeneratingThisImage = isGeneratingThisImage,
                    generatingImageForSlides = generatingImageForSlides,
                    isExportingPdf = isExportingPdf,
                    includeSpeakerNotesInPdf = includeSpeakerNotesInPdf,
                    onToggleIncludeNotes = { viewModel.setIncludeSpeakerNotesInPdf(it) },
                    onSelectTheme = { viewModel.selectTheme(it) },
                    onSelectSlideIndex = { viewModel.selectSlideIndex(it) },
                    onGenerateAiImage = {
                        viewModel.generateAiImageForSlide(activeSlide.slideNumber)
                    },
                    onGenerateAllImages = {
                        viewModel.generateAllMissingSlideImages()
                    },
                    onPickGalleryImage = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onEditSlideClick = { showEditSlideDialog = true },
                    onSpeakSpeakerNotes = { speakNotes(activeSlide.speakerNotes) },
                    onDownloadPdfDirect = {
                        viewModel.downloadPdfToDeviceDownloads(context) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onSavePdfAs = {
                        val fileName = viewModel.buildCleanPdfFileName(activeDeck.title)
                        savePdfDocumentLauncher.launch(fileName)
                    },
                    renderSlidePreview = { slide, bmp ->
                        viewModel.renderSlideToBitmap(
                            deck = activeDeck,
                            slide = slide,
                            theme = activeTheme,
                            customBitmap = bmp
                        )
                    }
                )

                if (showEditSlideDialog) {
                    EditSlideDialog(
                        slide = activeSlide,
                        onDismiss = { showEditSlideDialog = false },
                        onSave = { title, subtitle, bullets, metric, notes, imgPrompt ->
                            viewModel.updateSlideContent(
                                context = context,
                                slideNumber = activeSlide.slideNumber,
                                newTitle = title,
                                newSubtitle = subtitle,
                                newBullets = bullets,
                                newKeyMetric = metric,
                                newSpeakerNotes = notes,
                                newImagePrompt = imgPrompt
                            )
                            showEditSlideDialog = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideGeneratorFormContent(
    topicInput: String,
    onTopicChange: (String) -> Unit,
    audienceInput: String,
    onAudienceChange: (String) -> Unit,
    presenterInput: String,
    onPresenterChange: (String) -> Unit,
    availableThemes: List<SlideThemePalette>,
    selectedThemeId: String,
    onSelectTheme: (String) -> Unit,
    slideCountOptions: List<Int>,
    selectedSlideCount: Int,
    onSelectSlideCount: (Int) -> Unit,
    isGenerating: Boolean,
    savedDecks: List<SlideDeck>,
    onSelectSavedDeck: (SlideDeck) -> Unit,
    onDeleteSavedDeck: (String) -> Unit,
    onGenerateClick: () -> Unit
) {
    val quickIdeas = listOf(
        "Estrategia de Inteligencia Artificial para Empresas en 2026",
        "Cómo Hablar en Público con Seguridad y Liderazgo",
        "Pitch de Inversión para una Startup Tecnológica",
        "Plan de Educación Financiera y Ahorro Inteligente"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SlideCardBg),
                border = BorderStroke(1.dp, SlideCardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFDBEAFE),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Slideshow,
                                    contentDescription = null,
                                    tint = SlidePrimaryBlue,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Diseña tu Presentación con AISO IA",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = SlidePrimaryDark
                            )
                            Text(
                                text = "Crea diapositivas profesionales 16:9 con ilustraciones visuales, guion de oratoria y exportación directa a PDF.",
                                fontSize = 12.sp,
                                color = SlideMutedSlate,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = onTopicChange,
                        label = { Text("1. Tema o título de tu presentación") },
                        placeholder = {
                            Text(
                                "Ej: Liderazgo transformacional en equipos ágiles /Energías renovables...",
                                fontSize = 12.sp
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        minLines = 2,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SlidePrimaryBlue,
                            unfocusedBorderColor = SlideCardBorder,
                            focusedTextColor = SlidePrimaryDark,
                            unfocusedTextColor = SlidePrimaryDark
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slide_topic_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Sugerencias rápidas
                    Text(
                        text = "Ideas rápidas:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlideMutedSlate
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickIdeas) { idea ->
                            Surface(
                                onClick = { onTopicChange(idea) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, SlideCardBorder)
                            ) {
                                Text(
                                    text = idea,
                                    fontSize = 11.sp,
                                    color = SlidePrimaryDark,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = audienceInput,
                            onValueChange = onAudienceChange,
                            label = { Text("2. Público / Objetivo") },
                            placeholder = { Text("Ej: Directivos, Clientes...", fontSize = 12.sp) },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SlidePrimaryBlue,
                                unfocusedBorderColor = SlideCardBorder,
                                focusedTextColor = SlidePrimaryDark,
                                unfocusedTextColor = SlidePrimaryDark
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = presenterInput,
                            onValueChange = onPresenterChange,
                            label = { Text("3. Tu nombre (Autor)") },
                            placeholder = { Text("Ej: Dra. Laura Gómez", fontSize = 12.sp) },
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SlidePrimaryBlue,
                                unfocusedBorderColor = SlideCardBorder,
                                focusedTextColor = SlidePrimaryDark,
                                unfocusedTextColor = SlidePrimaryDark
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Cantidad de diapositivas
                    Text(
                        text = "4. Número de diapositivas:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = SlidePrimaryDark
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        slideCountOptions.forEach { count ->
                            val isSelected = count == selectedSlideCount
                            Surface(
                                onClick = { onSelectSlideCount(count) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) SlidePrimaryBlue else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) SlidePrimaryBlue else SlideCardBorder
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$count Diapositivas",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) Color.White else SlidePrimaryDark
                                    )
                                    Text(
                                        text = when (count) {
                                            5 -> "Pitch Ejecutivo"
                                            7 -> "Estándar Pro"
                                            else -> "Conferencia Completa"
                                        },
                                        fontSize = 10.sp,
                                        color = if (isSelected) Color(0xFFDBEAFE) else SlideMutedSlate
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Selector de estilo visual
                    Text(
                        text = "5. Estilo y paleta visual:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = SlidePrimaryDark
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableThemes.chunked(2).forEach { rowThemes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowThemes.forEach { theme ->
                                    val isSelected = theme.id == selectedThemeId
                                    Surface(
                                        onClick = { onSelectTheme(theme.id) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(
                                            if (isSelected) 2.dp else 1.dp,
                                            if (isSelected) SlidePrimaryBlue else SlideCardBorder
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Muestra de color de la diapositiva
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(theme.bgStartColor)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(theme.primaryAccentColor))
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = theme.name,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = SlidePrimaryDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = theme.description,
                                                    fontSize = 10.sp,
                                                    color = SlideMutedSlate,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onGenerateClick,
                        enabled = topicInput.isNotBlank() && !isGenerating,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlidePrimaryBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("generate_slides_btn")
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Diseñando diapositivas con AISO IA...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Crear Presentación Profesional",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }

        if (savedDecks.isNotEmpty()) {
            item {
                Text(
                    text = "Tus Presentaciones Guardadas (${savedDecks.size})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = SlidePrimaryDark
                )
            }

            items(savedDecks, key = { it.id }) { deck ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SlideCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSavedDeck(deck) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEFF6FF),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = SlidePrimaryBlue
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deck.title,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = SlidePrimaryDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${deck.slides.size} diapositivas • ${deck.presenterName}",
                                fontSize = 12.sp,
                                color = SlideMutedSlate
                            )
                        }
                        IconButton(onClick = { onDeleteSavedDeck(deck.id) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar presentación",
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
private fun SlideDeckWorkspaceContent(
    deck: SlideDeck,
    activeSlide: SlideItem,
    currentSlideIndex: Int,
    activeTheme: SlideThemePalette,
    availableThemes: List<SlideThemePalette>,
    customBitmap: android.graphics.Bitmap?,
    slideBitmaps: Map<String, android.graphics.Bitmap>,
    isGeneratingThisImage: Boolean,
    generatingImageForSlides: Set<Int>,
    isExportingPdf: Boolean,
    includeSpeakerNotesInPdf: Boolean,
    onToggleIncludeNotes: (Boolean) -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectSlideIndex: (Int) -> Unit,
    onGenerateAiImage: () -> Unit,
    onGenerateAllImages: () -> Unit,
    onPickGalleryImage: () -> Unit,
    onEditSlideClick: () -> Unit,
    onSpeakSpeakerNotes: () -> Unit,
    onDownloadPdfDirect: () -> Unit,
    onSavePdfAs: () -> Unit,
    renderSlidePreview: (SlideItem, android.graphics.Bitmap?) -> android.graphics.Bitmap
) {
    // Renderizamos la vista previa 16:9 en alta nitidez cada vez que cambie la diapositiva, el tema o la imagen
    val previewBitmap = remember(activeSlide, activeTheme.id, customBitmap, deck.title) {
        renderSlidePreview(activeSlide, customBitmap)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Barra de Descarga en PDF (Acción principal solicitada por el usuario)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, SlidePrimaryBlue),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deck.title,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                color = SlidePrimaryDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${deck.slides.size} diapositivas 16:9 listas para exportar en PDF",
                                fontSize = 12.sp,
                                color = SlideMutedSlate
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDownloadPdfDirect,
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlidePrimaryBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("download_pdf_btn")
                        ) {
                            if (isExportingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Exportando...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Descargar PDF", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        OutlinedButton(
                            onClick = onSavePdfAs,
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SlidePrimaryBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_pdf_as_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = SlidePrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Guardar en...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlidePrimaryBlue
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = includeSpeakerNotesInPdf,
                            onCheckedChange = onToggleIncludeNotes,
                            colors = CheckboxDefaults.colors(checkedColor = SlidePrimaryBlue)
                        )
                        Text(
                            text = "Incluir hoja final con el Guion y Notas del Orador en el PDF",
                            fontSize = 12.sp,
                            color = SlidePrimaryDark
                        )
                    }
                }
            }
        }

        // 2. Vista Previa Interactiva 16:9 de la Diapositiva Actual (Idéntica al PDF)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SlideCardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFEFF6FF)
                        ) {
                            Text(
                                text = "VISTA PREVIA 16:9 • DIAPOSITIVA ${activeSlide.slideNumber} DE ${deck.slides.size}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = SlidePrimaryBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (currentSlideIndex > 0) onSelectSlideIndex(currentSlideIndex - 1)
                                },
                                enabled = currentSlideIndex > 0,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Anterior",
                                    tint = if (currentSlideIndex > 0) SlidePrimaryDark else Color(0xFFCBD5E1)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (currentSlideIndex < deck.slides.lastIndex) {
                                        onSelectSlideIndex(currentSlideIndex + 1)
                                    }
                                },
                                enabled = currentSlideIndex < deck.slides.lastIndex,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Siguiente",
                                    tint = if (currentSlideIndex < deck.slides.lastIndex) SlidePrimaryDark else Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Lienzo 16:9 exacto
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Vista previa de diapositiva ${activeSlide.slideNumber}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isGeneratingThisImage) {
                            Surface(
                                color = Color(0xCC0F172A),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Generando ilustración IA para esta diapositiva...",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Controles de Imagen IA, Galería y Edición de la Diapositiva
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onGenerateAiImage,
                            enabled = !isGeneratingThisImage,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlideEmerald,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("generate_slide_ai_image_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customBitmap != null) "Regenerar Imagen IA" else "Generar Imagen IA",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onPickGalleryImage,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = SlidePrimaryDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Subir Foto",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlidePrimaryDark,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onEditSlideClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.8f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = SlidePrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Editar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlidePrimaryBlue,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Botón para ilustrar todas las diapositivas con IA y selector rápido de paleta
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onGenerateAllImages,
                            enabled = generatingImageForSlides.isEmpty()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Collections,
                                contentDescription = null,
                                tint = SlidePrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Generar imágenes IA en todas las diapositivas",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlidePrimaryBlue
                            )
                        }
                    }
                }
            }
        }

        // 3. Carrusel de Miniaturas de Diapositivas
        item {
            Column {
                Text(
                    text = "Diapositivas de la Presentación (${deck.slides.size}):",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = SlidePrimaryDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(deck.slides) { index, slide ->
                        val isSelected = index == currentSlideIndex
                        val hasCustomImage = slideBitmaps.containsKey("${deck.id}_${slide.slideNumber}")
                        Surface(
                            onClick = { onSelectSlideIndex(index) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) Color(0xFFEFF6FF) else Color.White,
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) SlidePrimaryBlue else SlideCardBorder
                            ),
                            modifier = Modifier.width(165.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) SlidePrimaryBlue else Color(0xFFF1F5F9)
                                    ) {
                                        Text(
                                            text = "#${slide.slideNumber}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) Color.White else SlidePrimaryDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (hasCustomImage) {
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = "Con imagen IA",
                                            tint = SlideEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = slide.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = SlidePrimaryDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Cambio rápido de Tema Visual en vivo
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SlideCardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Cambiar Estilo Visual de las Diapositivas:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = SlidePrimaryDark
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableThemes) { theme ->
                            val isSelected = theme.id == activeTheme.id
                            Surface(
                                onClick = { onSelectTheme(theme.id) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    if (isSelected) 1.5.dp else 1.dp,
                                    if (isSelected) SlidePrimaryBlue else SlideCardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(theme.primaryAccentColor))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = theme.name,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = SlidePrimaryDark
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Guion y Notas del Orador AISO IA para la Diapositiva Actual
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SlideCardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = SlidePrimaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Notas del Orador AISO • Diapositiva #${activeSlide.slideNumber}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = SlidePrimaryDark
                            )
                        }
                        IconButton(
                            onClick = onSpeakSpeakerNotes,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Escuchar notas del orador",
                                tint = SlidePrimaryBlue
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeSlide.speakerNotes,
                        fontSize = 13.sp,
                        color = Color(0xFF334155),
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EditSlideDialog(
    slide: SlideItem,
    onDismiss: () -> Unit,
    onSave: (
        newTitle: String,
        newSubtitle: String,
        newBullets: List<String>,
        newKeyMetric: String,
        newSpeakerNotes: String,
        newImagePrompt: String
    ) -> Unit
) {
    var title by remember(slide) { mutableStateOf(slide.title) }
    var subtitle by remember(slide) { mutableStateOf(slide.subtitle) }
    var bulletsText by remember(slide) { mutableStateOf(slide.bulletPoints.joinToString("\n")) }
    var keyMetric by remember(slide) { mutableStateOf(slide.keyMetricOrQuote) }
    var speakerNotes by remember(slide) { mutableStateOf(slide.speakerNotes) }
    var imagePrompt by remember(slide) { mutableStateOf(slide.imagePrompt) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Editar Diapositiva #${slide.slideNumber}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = SlidePrimaryDark
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Subtítulo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bulletsText,
                    onValueChange = { bulletsText = it },
                    label = { Text("Puntos clave (uno por línea)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keyMetric,
                    onValueChange = { keyMetric = it },
                    label = { Text("Dato clave o frase destacada") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imagePrompt,
                    onValueChange = { imagePrompt = it },
                    label = { Text("Descripción para generar la imagen IA") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = speakerNotes,
                    onValueChange = { speakerNotes = it },
                    label = { Text("Notas del Orador") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        subtitle,
                        bulletsText.lines(),
                        keyMetric,
                        speakerNotes,
                        imagePrompt
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SlidePrimaryBlue)
            ) {
                Text("Guardar Cambios", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = SlideMutedSlate)
            }
        }
    )
}
