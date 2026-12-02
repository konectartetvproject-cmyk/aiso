package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.HistoricalSpeech
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralWarning
import com.example.ui.theme.MidnightIndigo
import com.example.viewmodel.HistoricalSpeechViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoricalSpeechListScreen(
    speeches: List<HistoricalSpeech>,
    onBack: () -> Unit,
    onSpeechClick: (String) -> Unit,
    viewModel: HistoricalSpeechViewModel = viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val vmSpeeches by viewModel.speeches.collectAsState()
    val isGeneratingAi by viewModel.isGeneratingAi.collectAsState()
    val activeSpeeches = if (vmSpeeches.isNotEmpty()) vmSpeeches else speeches

    var isCatalogMode by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showAiGeneratorSheet by remember { mutableStateOf(false) }
    var aiPromptInput by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todas") }
    var selectedAuthor by remember { mutableStateOf("Todos") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                engine?.setSpeechRate(0.92f)
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakSpeech(speech: HistoricalSpeech, slowMode: Boolean = false) {
        val engine = tts ?: return
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(if (slowMode) 0.78f else 0.96f)
        isSpeaking = true
        val fullNarration = "${speech.title}. Por ${speech.author}. ${speech.excerpt}. Dirección escénica: ${speech.stageDirection}"
        engine.speak(fullNarration, TextToSpeech.QUEUE_FLUSH, null, "hs_${speech.id}")
    }

    fun stopSpeaking() {
        tts?.stop()
        isSpeaking = false
    }

    val categories = remember(activeSpeeches) {
        listOf("Todas", "Favoritos ❤️") + activeSpeeches.map { it.category }.distinct()
    }

    val availableAuthors = remember(activeSpeeches, selectedCategory) {
        val base = when (selectedCategory) {
            "Todas" -> activeSpeeches
            "Favoritos ❤️" -> activeSpeeches.filter { it.isFavorite }
            else -> activeSpeeches.filter { it.category == selectedCategory }
        }
        listOf("Todos") + base.map { it.author }.distinct()
    }

    val filteredSpeeches = remember(activeSpeeches, selectedCategory, selectedAuthor, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activeSpeeches.filter { item ->
            val matchesCat = when (selectedCategory) {
                "Todas" -> true
                "Favoritos ❤️" -> item.isFavorite
                else -> item.category == selectedCategory
            }
            val matchesAuth = selectedAuthor == "Todos" || item.author == selectedAuthor
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.author.lowercase().contains(q) ||
                item.excerpt.lowercase().contains(q) ||
                item.context.lowercase().contains(q) ||
                item.rhetoricalTechnique.lowercase().contains(q)
            matchesCat && matchesAuth && matchesQuery
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredSpeeches.size })

    LaunchedEffect(selectedCategory, selectedAuthor, searchQuery) {
        if (filteredSpeeches.isNotEmpty()) {
            pagerState.scrollToPage(0)
        }
    }

    val density = LocalDensity.current
    var headerHeightDp by remember { mutableStateOf(215.dp) }
    val topContentPadding = headerHeightDp + 12.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B101E))
    ) {
        if (filteredSpeeches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.HistoryEdu,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedCategory == "Favoritos ❤️") {
                            "Aún no has guardado discursos históricos en Favoritos ❤️.\nToca el corazón en cualquier discurso para guardarlo aquí."
                        } else {
                            "No se encontraron discursos históricos con esos filtros."
                        },
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            selectedCategory = "Todas"
                            selectedAuthor = "Todos"
                            searchQuery = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = MidnightIndigo),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ver todos los discursos", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isCatalogMode) {
            HistoricalSpeechesCatalogView(
                speeches = filteredSpeeches,
                topPadding = topContentPadding,
                onSelectStory = { index ->
                    isCatalogMode = false
                    coroutineScope.launch { pagerState.scrollToPage(index) }
                },
                onPracticeSpeech = { id ->
                    stopSpeaking()
                    onSpeechClick(id)
                },
                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                onSpeak = { speech -> speakSpeech(speech, slowMode = false) }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val speech = filteredSpeeches[page]
                HistoricalSpeechStoryPage(
                    speech = speech,
                    topPadding = topContentPadding,
                    onToggleFavorite = { viewModel.toggleFavorite(speech.id) },
                    onSpeakNormal = { speakSpeech(speech, slowMode = false) },
                    onSpeakSlow = { speakSpeech(speech, slowMode = true) },
                    onStopSpeak = { stopSpeaking() },
                    onPracticeClick = {
                        stopSpeaking()
                        onSpeechClick(speech.id)
                    }
                )
            }
        }

        // Overlay Superior estilo Historias de Inspiración
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { size ->
                    val measured = with(density) { size.height.toDp() }
                    if (measured > 80.dp) {
                        headerHeightDp = measured
                    }
                }
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.88f),
                            Color.Black.copy(alpha = 0.62f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(top = 4.dp, bottom = 14.dp)
        ) {
            // Barras superiores segmentadas tipo Instagram Story
            val count = filteredSpeeches.size
            val currentPage = pagerState.currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
            if (count > 0 && !isCatalogMode) {
                val totalBars = count.coerceAtMost(16)
                val currentBarIndex = (currentPage * totalBars) / count.coerceAtLeast(1)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(totalBars) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (idx <= currentBarIndex) AmberGold
                                    else Color.White.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
            }

            // Fila principal: Volver + Título / Botón IA + Buscar + Toggle Biblioteca/Historia + Contador
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            stopSpeaking()
                            onBack()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("historical_speeches_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HistoryEdu,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Discursos Históricos",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Botón para generar un discurso histórico con IA
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AmberGold,
                        modifier = Modifier
                            .clickable { showAiGeneratorSheet = !showAiGeneratorSheet }
                            .testTag("historical_speech_ai_toggle_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MidnightIndigo,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "+ IA",
                                color = MidnightIndigo,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (showSearchBar || searchQuery.isNotEmpty()) AmberGold else Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Buscar discurso",
                            tint = if (showSearchBar || searchQuery.isNotEmpty()) MidnightIndigo else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { isCatalogMode = !isCatalogMode },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isCatalogMode) AmberGold else Color.Black.copy(alpha = 0.55f))
                            .testTag("historical_speech_catalog_toggle")
                    ) {
                        Icon(
                            imageVector = if (isCatalogMode) Icons.Default.ViewCarousel else Icons.Default.ViewList,
                            contentDescription = if (isCatalogMode) "Modo Historias" else "Modo Biblioteca",
                            tint = if (isCatalogMode) MidnightIndigo else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isCatalogMode) "$count" else "${if (count == 0) 0 else currentPage + 1}/$count",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Panel desplegable para generar nuevo discurso con IA Gemini 3.8 Flash
            AnimatedVisibility(visible = showAiGeneratorSheet) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF151C2C).copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "✨ Reconstruir o Crear Discurso Histórico con IA",
                            color = AmberGold,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = aiPromptInput,
                                onValueChange = { aiPromptInput = it },
                                placeholder = {
                                    Text(
                                        "Ej. Marco Aurelio, Gandhi, Liderazgo en crisis...",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.55f)
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = AmberGold,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (aiPromptInput.isNotBlank()) {
                                        val query = aiPromptInput
                                        aiPromptInput = ""
                                        viewModel.generateHistoricalSpeechWithAi(query) {
                                            selectedCategory = "Todas"
                                            selectedAuthor = "Todos"
                                            showAiGeneratorSheet = false
                                            coroutineScope.launch { pagerState.scrollToPage(0) }
                                        }
                                    }
                                },
                                enabled = !isGeneratingAi && aiPromptInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold,
                                    contentColor = MidnightIndigo
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isGeneratingAi) {
                                    CircularProgressIndicator(
                                        color = MidnightIndigo,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Crear", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Buscador desplegable
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Buscar por orador, época, técnica retórica o frase...",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = AmberGold)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = Color.White)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Black.copy(alpha = 0.7f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.55f),
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            // Carrusel de Categorías
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categories) { category ->
                    val isSelected = selectedCategory == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) Color.White else Color.Black.copy(alpha = 0.6f))
                            .border(
                                width = if (isSelected) 0.dp else 1.dp,
                                color = Color.White.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable {
                                selectedCategory = category
                                selectedAuthor = "Todos"
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = category,
                            color = if (isSelected) Color.Black else Color.White,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Segundo carrusel de Oradores Históricos
            if (availableAuthors.size > 2) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableAuthors) { author ->
                        val isAuthorSelected = selectedAuthor == author
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isAuthorSelected) AmberGold.copy(alpha = 0.92f)
                                    else Color.White.copy(alpha = 0.14f)
                                )
                                .clickable { selectedAuthor = author }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (author == "Todos") "🎙️ Todos los oradores" else author,
                                color = if (isAuthorSelected) MidnightIndigo else Color.White.copy(alpha = 0.92f),
                                fontWeight = if (isAuthorSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoricalSpeechStoryPage(
    speech: HistoricalSpeech,
    topPadding: Dp,
    onToggleFavorite: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onStopSpeak: () -> Unit,
    onPracticeClick: () -> Unit
) {
    val context = LocalContext.current

    val palettes = listOf(
        listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF172554)),
        listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF111827)),
        listOf(Color(0xFF271505), Color(0xFF78350F), Color(0xFF1C1917)),
        listOf(Color(0xFF042F2E), Color(0xFF115E59), Color(0xFF0F172A)),
        listOf(Color(0xFF3B0764), Color(0xFF581C87), Color(0xFF0F172A)),
        listOf(Color(0xFF450A0A), Color(0xFF7F1D1D), Color(0xFF111827))
    )
    val palette = palettes[Math.abs(speech.id.hashCode()) % palettes.size]
    val random = remember(speech.id) { Random(Math.abs(speech.id.hashCode().toLong())) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(palette))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 1..3) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = i * 240f,
                    center = Offset(w * 0.5f, h * 0.48f),
                    style = Stroke(width = 3f)
                )
            }
            for (i in 0..14) {
                val r = random.nextFloat() * 8f + 3f
                val a = random.nextFloat() * 0.22f + 0.05f
                drawCircle(
                    color = AmberGold.copy(alpha = a),
                    radius = r,
                    center = Offset(random.nextFloat() * w, random.nextFloat() * h)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPadding)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Tarjeta central estilo Historia de Inspiración
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black.copy(alpha = 0.50f))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(AmberGold.copy(alpha = 0.65f), Color.White.copy(alpha = 0.12f))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Badges de categoría y técnica retórica
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AmberGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = speech.category.uppercase(),
                            color = AmberGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = speech.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "— ${speech.author}",
                    color = AmberGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = speech.context,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                Spacer(modifier = Modifier.height(16.dp))

                // Fragmento del discurso con tipografía serif elegante
                Text(
                    text = "«${speech.excerpt}»",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Serif,
                    lineHeight = 26.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Cápsula de Técnica Retórica y Dirección Escénica
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "TÉCNICA: ${speech.rhetoricalTechnique}",
                                color = AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "🎭 Dirección escénica: ${speech.stageDirection}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Barra inferior de acciones interactivas
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryCircleActionButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Voz IA",
                        onClick = onSpeakNormal
                    )
                    StoryCircleActionButton(
                        icon = Icons.Default.Speed,
                        label = "Pausado",
                        onClick = onSpeakSlow
                    )
                    StoryCircleActionButton(
                        icon = if (speech.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        label = "Favorito",
                        tint = if (speech.isFavorite) CoralWarning else Color.White,
                        onClick = onToggleFavorite
                    )
                    StoryCircleActionButton(
                        icon = Icons.Default.ContentCopy,
                        label = "Copiar",
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText(
                                "Discurso Histórico",
                                "«${speech.excerpt}»\n— ${speech.author} (${speech.title})"
                            )
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Discurso copiado al portapapeles", Toast.LENGTH_SHORT).show()
                        }
                    )
                    StoryCircleActionButton(
                        icon = Icons.Default.Share,
                        label = "Compartir",
                        onClick = {
                            val shareText = "🎙️ ${speech.title} — ${speech.author}\n\n«${speech.excerpt}»\n\n🎭 Dirección escénica AISO IA: ${speech.stageDirection}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Compartir discurso histórico"))
                        }
                    )
                }

                Button(
                    onClick = onPracticeClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = MidnightIndigo
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("practice_historical_speech_btn_${speech.id}")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Declamar en Cabina Escénica con IA",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoricalSpeechesCatalogView(
    speeches: List<HistoricalSpeech>,
    topPadding: Dp,
    onSelectStory: (Int) -> Unit,
    onPracticeSpeech: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSpeak: (HistoricalSpeech) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0F172A))
                )
            ),
        contentPadding = PaddingValues(top = topPadding + 6.dp, bottom = 40.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = AmberGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.HistoryEdu, contentDescription = null, tint = AmberGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Biblioteca de Discursos Históricos (${speeches.size})",
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Toca cualquier tarjeta para verla en modo Historia o practica tu declamación.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(speeches, key = { _, s -> s.id }) { index, speech ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectStory(index) },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = AmberGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = speech.category,
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row {
                            IconButton(
                                onClick = { onSpeak(speech) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(speech.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (speech.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (speech.isFavorite) CoralWarning else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = speech.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = speech.author,
                        color = AmberGold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "«${speech.excerpt}»",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Serif,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🎭 ${speech.rhetoricalTechnique}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onPracticeSpeech(speech.id) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AmberGold,
                                contentColor = MidnightIndigo
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Declamar", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StoryCircleActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
