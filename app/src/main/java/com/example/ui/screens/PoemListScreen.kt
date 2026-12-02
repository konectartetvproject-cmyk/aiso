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
import com.example.model.Poem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralWarning
import com.example.ui.theme.MidnightIndigo
import com.example.viewmodel.PoemViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoemListScreen(
    poems: List<Poem>,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    viewModel: PoemViewModel = viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val vmPoems by viewModel.poems.collectAsState()
    val isGeneratingAi by viewModel.isGeneratingAi.collectAsState()
    val activePoems = if (vmPoems.isNotEmpty()) vmPoems else poems

    var isCatalogMode by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showAiGeneratorSheet by remember { mutableStateOf(false) }
    var aiPromptInput by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todas") }
    var selectedAuthor by remember { mutableStateOf("Todos") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                engine?.setSpeechRate(0.88f)
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakPoem(poem: Poem, slowMode: Boolean = false) {
        val engine = tts ?: return
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(if (slowMode) 0.76f else 0.90f)
        val fullNarration = "${poem.title}. De ${poem.author}. ${poem.content}. Guía de cadencia: ${poem.vocalCadenceGuide}"
        engine.speak(fullNarration, TextToSpeech.QUEUE_FLUSH, null, "poem_${poem.id}")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    val categories = remember(activePoems) {
        listOf("Todas", "Favoritos ❤️") + activePoems.map { it.category }.distinct()
    }

    val availableAuthors = remember(activePoems, selectedCategory) {
        val base = when (selectedCategory) {
            "Todas" -> activePoems
            "Favoritos ❤️" -> activePoems.filter { it.isFavorite }
            else -> activePoems.filter { it.category == selectedCategory }
        }
        listOf("Todos") + base.map { it.author }.distinct()
    }

    val filteredPoems = remember(activePoems, selectedCategory, selectedAuthor, searchQuery) {
        val q = searchQuery.trim().lowercase()
        activePoems.filter { item ->
            val matchesCat = when (selectedCategory) {
                "Todas" -> true
                "Favoritos ❤️" -> item.isFavorite
                else -> item.category == selectedCategory
            }
            val matchesAuth = selectedAuthor == "Todos" || item.author == selectedAuthor
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.author.lowercase().contains(q) ||
                item.content.lowercase().contains(q) ||
                item.emotionTone.lowercase().contains(q) ||
                item.vocalCadenceGuide.lowercase().contains(q)
            matchesCat && matchesAuth && matchesQuery
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredPoems.size })

    LaunchedEffect(selectedCategory, selectedAuthor, searchQuery) {
        if (filteredPoems.isNotEmpty()) {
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
        if (filteredPoems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedCategory == "Favoritos ❤️") {
                            "Aún no has guardado poemas en Favoritos ❤️.\nToca el corazón en cualquier poema para guardarlo aquí."
                        } else {
                            "No se encontraron poemas con esos filtros."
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
                        Text("Ver todos los poemas", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isCatalogMode) {
            PoemsCatalogView(
                poems = filteredPoems,
                topPadding = topContentPadding,
                onSelectStory = { index ->
                    isCatalogMode = false
                    coroutineScope.launch { pagerState.scrollToPage(index) }
                },
                onPracticePoem = { id ->
                    stopSpeaking()
                    onPoemClick(id)
                },
                onToggleFavorite = { id -> viewModel.toggleFavorite(id) },
                onSpeak = { poem -> speakPoem(poem, slowMode = false) }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val poem = filteredPoems[page]
                PoemStoryPage(
                    poem = poem,
                    topPadding = topContentPadding,
                    onToggleFavorite = { viewModel.toggleFavorite(poem.id) },
                    onSpeakNormal = { speakPoem(poem, slowMode = false) },
                    onSpeakSlow = { speakPoem(poem, slowMode = true) },
                    onPracticeClick = {
                        stopSpeaking()
                        onPoemClick(poem.id)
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
            val count = filteredPoems.size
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
                            .testTag("poems_back_btn")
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
                                imageVector = Icons.Default.LibraryBooks,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Poemas & Declamación",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AmberGold,
                        modifier = Modifier
                            .clickable { showAiGeneratorSheet = !showAiGeneratorSheet }
                            .testTag("poems_ai_toggle_btn")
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
                            contentDescription = "Buscar poema",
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
                            .testTag("poems_catalog_toggle")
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

            // Generador de Poemas con IA Gemini 3.8 Flash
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
                            text = "✨ Crear Poema para Declamación con IA",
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
                                        "Ej. Resiliencia, Rubén Darío, El poder de la voz...",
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
                                        viewModel.generatePoemWithAi(query) {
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
                            "Buscar por poeta, verso, emoción o título...",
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

            // Carrusel de Categorías Poéticas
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

            // Carrusel de Poetas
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
                                text = if (author == "Todos") "✒️ Todos los poetas" else author,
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
private fun PoemStoryPage(
    poem: Poem,
    topPadding: Dp,
    onToggleFavorite: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onPracticeClick: () -> Unit
) {
    val context = LocalContext.current

    val palettes = listOf(
        listOf(Color(0xFF1E1B4B), Color(0xFF4338CA), Color(0xFF0F172A)),
        listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFF111827)),
        listOf(Color(0xFF4A0E4E), Color(0xFF811331), Color(0xFF1A1025)),
        listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)),
        listOf(Color(0xFF23074D), Color(0xFF753A88), Color(0xFF0F172A)),
        listOf(Color(0xFF134E4A), Color(0xFF0F766E), Color(0xFF0B101E))
    )
    val palette = palettes[Math.abs(poem.id.hashCode()) % palettes.size]
    val random = remember(poem.id) { Random(Math.abs(poem.id.hashCode().toLong())) }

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
                    radius = i * 230f,
                    center = Offset(w * 0.5f, h * 0.46f),
                    style = Stroke(width = 2.5f)
                )
            }
            for (i in 0..16) {
                val r = random.nextFloat() * 8f + 3f
                val a = random.nextFloat() * 0.24f + 0.05f
                drawCircle(
                    color = Color.White.copy(alpha = a),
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
                            text = poem.category.uppercase(),
                            color = AmberGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = poem.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "— ${poem.author}",
                    color = AmberGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = poem.content,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Serif,
                    lineHeight = 27.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Guía de Cadencia y Matiz Emocional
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
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "MATIZ: ${poem.emotionTone.uppercase()}",
                                color = AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "🎶 Cadencia vocal: ${poem.vocalCadenceGuide}",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                        icon = if (poem.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        label = "Favorito",
                        tint = if (poem.isFavorite) CoralWarning else Color.White,
                        onClick = onToggleFavorite
                    )
                    StoryCircleActionButton(
                        icon = Icons.Default.ContentCopy,
                        label = "Copiar",
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText(
                                "Poema",
                                "${poem.title}\n${poem.content}\n— ${poem.author}"
                            )
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Poema copiado al portapapeles", Toast.LENGTH_SHORT).show()
                        }
                    )
                    StoryCircleActionButton(
                        icon = Icons.Default.Share,
                        label = "Compartir",
                        onClick = {
                            val shareText = "✒️ ${poem.title} — ${poem.author}\n\n${poem.content}\n\n🎶 Guía de Declamación AISO IA: ${poem.vocalCadenceGuide}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Compartir poema"))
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
                        .testTag("practice_poem_btn_${poem.id}")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Practicar Declamación con Micrófono e IA",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PoemsCatalogView(
    poems: List<Poem>,
    topPadding: Dp,
    onSelectStory: (Int) -> Unit,
    onPracticePoem: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSpeak: (Poem) -> Unit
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
                    Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = AmberGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Antología de Declamación (${poems.size})",
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Toca cualquier poema para abrirlo en modo Historia o practica tu modulación vocal.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(poems, key = { _, p -> p.id }) { index, poem ->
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
                                text = poem.category,
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row {
                            IconButton(
                                onClick = { onSpeak(poem) },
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
                                onClick = { onToggleFavorite(poem.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (poem.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (poem.isFavorite) CoralWarning else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = poem.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = poem.author,
                        color = AmberGold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = poem.content,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Serif,
                        maxLines = 4,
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
                            text = "🎶 ${poem.emotionTone}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onPracticePoem(poem.id) },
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
