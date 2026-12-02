package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch
import java.util.Locale

data class GameSentence(val id: Int, val words: List<GameWord>)
data class GameWord(val id: Int, val text: String, val isFiller: Boolean)

fun createSentence(id: Int, text: String, fillerWords: List<String>): GameSentence {
    val rawWords = text.split(" ").filter { it.isNotBlank() }
    val gameWords = rawWords.mapIndexed { index, word ->
        val cleanWord = word.lowercase().replace(Regex("[^a-zñáéíóú]"), "")
        val isFiller = fillerWords.contains(cleanWord)
        GameWord(index, word, isFiller)
    }
    return GameSentence(id, gameWords)
}

val fillerWordsList = listOf(
    "este", "eh", "bueno", "digamos", "tipo", "osea", "pues", "nada", "básicamente", "basicamente", "entonces", "mmm"
)

data class GameLevel(val levelNumber: Int, val title: String, val sentences: List<GameSentence>)

val level1Sentences = listOf(
    createSentence(1, "Bueno, yo creo que este, la oratoria persuasiva transforma vidas.", fillerWordsList),
    createSentence(2, "Básicamente el problema principal es que osea no planificamos el tiempo.", fillerWordsList),
    createSentence(3, "Hoy vamos a hablar de tipo la inteligencia emocional en el escenario.", fillerWordsList),
    createSentence(4, "Pues nada, digamos que esa es la conclusión más importante.", fillerWordsList),
    createSentence(5, "Eh, me parece que este proyecto tiene un gran potencial.", fillerWordsList)
)

val level2Sentences = listOf(
    createSentence(6, "Nuestra propuesta, digamos, ofrece este un retorno de inversión muy sólido eh.", fillerWordsList),
    createSentence(7, "Osea, básicamente tipo tenemos que escuchar primero al cliente pues.", fillerWordsList),
    createSentence(8, "Eh, bueno, comenzaremos analizando este los tres pilares del liderazgo.", fillerWordsList),
    createSentence(9, "Digamos que osea la claridad del mensaje es tipo fundamental básicamente.", fillerWordsList),
    createSentence(10, "Pues, este, la pausa consciente proyecta nada más seguridad eh.", fillerWordsList)
)

val level3Sentences = listOf(
    createSentence(11, "Bueno, osea, yo estaba tipo pensando que básicamente podemos eh liderar este cambio hoy.", fillerWordsList),
    createSentence(12, "Pues nada, digamos que este, cuando miras al público tipo generas eh confianza inmediata.", fillerWordsList),
    createSentence(13, "Básicamente osea el secreto es que bueno, nunca debes este leer tus diapositivas digamos.", fillerWordsList),
    createSentence(14, "Eh, pues nada, tipo yo afirmo que este una historia personal conecta osea profundamente.", fillerWordsList),
    createSentence(15, "Digamos que bueno, este, tipo básicamente todo gran discurso cierra con un llamado a la acción.", fillerWordsList)
)

val fillerGameLevels = listOf(
    GameLevel(1, "Nivel 1: Limpieza Básica", level1Sentences),
    GameLevel(2, "Nivel 2: Discurso Ejecutivo", level2Sentences),
    GameLevel(3, "Nivel 3: Maestría Editorial", level3Sentences)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FillerWordsGameScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) {}
        engine.language = Locale("es", "ES")
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    var currentLevelIndex by remember { mutableIntStateOf(0) }
    var currentSentenceIndex by remember { mutableIntStateOf(0) }
    var customAiSentence by remember { mutableStateOf<GameSentence?>(null) }
    var isGeneratingAiSentence by remember { mutableStateOf(false) }

    var lives by remember { mutableIntStateOf(3) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var eliminatedWords by remember { mutableStateOf(setOf<Int>()) }
    var errorWords by remember { mutableStateOf(setOf<Int>()) }
    var hintedWordId by remember { mutableStateOf<Int?>(null) }
    var gameState by remember { mutableStateOf("playing") }

    val currentLevel = fillerGameLevels.getOrNull(currentLevelIndex)
    val currentSentence = customAiSentence ?: currentLevel?.sentences?.getOrNull(currentSentenceIndex)

    val totalFillers = currentSentence?.words?.count { it.isFiller } ?: 0
    val eliminatedFillers = currentSentence?.words?.count { it.isFiller && eliminatedWords.contains(it.id) } ?: 0
    val isSentenceComplete = totalFillers > 0 && eliminatedFillers == totalFillers

    val cleanSentencePreview = remember(currentSentence, eliminatedWords) {
        currentSentence?.words
            ?.filterNot { eliminatedWords.contains(it.id) }
            ?.joinToString(" ") { it.text }
            ?.replace(Regex("\\s+([.,:;!?])"), "$1")
            ?.replace(Regex("^[,\\s]+"), "")
            ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            ?: ""
    }

    fun generateAiParagraphChallenge() {
        if (isGeneratingAiSentence) return
        isGeneratingAiSentence = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Escribe una sola oración de un discurso ejecutivo en español (entre 14 y 22 palabras) que incluya exactamente 3 o 4 muletillas de esta lista exacta separadas por espacios: bueno, este, eh, osea, digamos, tipo, pues, básicamente.
                    No uses comillas ni explicaciones, devuelve únicamente la oración.
                """.trimIndent()
                val text = model.generateContent(prompt).text?.trim().orEmpty()
                val parsed = createSentence(999, text, fillerWordsList)
                if (parsed.words.count { it.isFiller } >= 2) {
                    customAiSentence = parsed
                    eliminatedWords = emptySet()
                    errorWords = emptySet()
                    hintedWordId = null
                }
            } catch (_: Exception) {
                // fallback
            } finally {
                isGeneratingAiSentence = false
            }
        }
    }

    fun advanceToNextSentence() {
        hintedWordId = null
        if (customAiSentence != null) {
            customAiSentence = null
            eliminatedWords = emptySet()
            errorWords = emptySet()
            return
        }
        val level = currentLevel ?: return
        if (currentSentenceIndex < level.sentences.size - 1) {
            currentSentenceIndex++
            eliminatedWords = emptySet()
            errorWords = emptySet()
        } else if (currentLevelIndex < fillerGameLevels.size - 1) {
            currentLevelIndex++
            currentSentenceIndex = 0
            eliminatedWords = emptySet()
            errorWords = emptySet()
            if (lives < 3) lives++
        } else {
            gameState = "won"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Caza Muletillas",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            if (customAiSentence != null) "✨ Reto Editorial Generado con IA" else (currentLevel?.title ?: ""),
                            fontSize = 11.sp,
                            color = Color(0xFFBE185D)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás",
                            tint = Color(0xFF1E293B)
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { generateAiParagraphChallenge() },
                        enabled = !isGeneratingAiSentence
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Párrafo IA",
                            tint = Color(0xFF7C3AED),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isGeneratingAiSentence) "IA..." else "+ Párrafo IA",
                            color = Color(0xFF7C3AED),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(
                        onClick = {
                            val missingFiller = currentSentence?.words?.firstOrNull {
                                it.isFiller && !eliminatedWords.contains(it.id)
                            }
                            hintedWordId = missingFiller?.id
                        },
                        enabled = !isSentenceComplete
                    ) {
                        Icon(Icons.Default.Lightbulb, contentDescription = "Pista", tint = Color(0xFFD97706))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFFFF1F2)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFF1F2),
                            Color(0xFFFFE4E6),
                            Color(0xFFFFF7ED)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // HUD Superior Luminoso
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFFBCFE8)),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🏆 Puntos: $score", fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E293B))
                            if (streak > 1) {
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "🔥 Combo x$streak",
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFB45309),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        for (i in 1..3) {
                            Icon(
                                imageVector = if (i <= lives) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Vida",
                                tint = if (i <= lives) Color(0xFFE11D48) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(26.dp).padding(horizontal = 2.dp)
                            )
                        }
                    }
                }

                // Progreso de Oraciones y Muletillas Restantes
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (customAiSentence != null) "✨ Reto Especial IA" else "Oración ${currentSentenceIndex + 1} de ${currentLevel?.sentences?.size ?: 0}",
                            color = Color(0xFF475569),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = if (isSentenceComplete) Color(0xFFD1FAE5) else Color(0xFFFFE4E6),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isSentenceComplete) "¡Oración Limpia!" else "Muletillas: $eliminatedFillers / $totalFillers",
                                color = if (isSentenceComplete) Color(0xFF047857) else Color(0xFFBE123C),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Tarjeta Interactiva de Palabras tipo Editorial Blanca
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    border = BorderStroke(
                        2.dp,
                        if (isSentenceComplete) Color(0xFF10B981) else Color(0xFFF43F5E)
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "TOCA CADA MULETILLA PARA ELIMINARLA:",
                            color = Color(0xFFBE185D),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        if (currentSentence != null) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                currentSentence.words.forEach { word ->
                                    val isEliminated = eliminatedWords.contains(word.id)
                                    val isError = errorWords.contains(word.id)
                                    val isHinted = hintedWordId == word.id

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isEliminated -> Color(0xFFD1FAE5)
                                                    isError -> Color(0xFFFFE4E6)
                                                    isHinted -> Color(0xFFFEF3C7)
                                                    else -> Color(0xFFF8FAFC)
                                                }
                                            )
                                            .border(
                                                width = if (isHinted) 2.dp else 1.5.dp,
                                                color = when {
                                                    isEliminated -> Color(0xFF10B981)
                                                    isError -> Color(0xFFE11D48)
                                                    isHinted -> Color(0xFFF59E0B)
                                                    else -> Color(0xFFCBD5E1)
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(
                                                enabled = !isEliminated && !isError && !isSentenceComplete && gameState == "playing"
                                            ) {
                                                if (word.isFiller) {
                                                    eliminatedWords = eliminatedWords + word.id
                                                    hintedWordId = null
                                                    streak++
                                                    if (streak > bestStreak) bestStreak = streak
                                                    score += 15 + (streak * 4)
                                                } else {
                                                    errorWords = errorWords + word.id
                                                    streak = 0
                                                    lives--
                                                    if (lives <= 0) {
                                                        gameState = "lost"
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = word.text,
                                            fontSize = 18.sp,
                                            fontWeight = if (isEliminated) FontWeight.Medium else FontWeight.Bold,
                                            color = when {
                                                isEliminated -> Color(0xFF047857)
                                                isError -> Color(0xFFBE123C)
                                                else -> Color(0xFF1E293B)
                                            },
                                            textDecoration = if (isEliminated) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Vista Previa Editorial de la Oración Limpia
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                    border = BorderStroke(1.5.dp, Color(0xFF38BDF8))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✨ VERSIÓN LIMPIA Y EJECUTIVA:",
                                color = Color(0xFF0369A1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            IconButton(
                                onClick = {
                                    tts?.speak(cleanSentencePreview, TextToSpeech.QUEUE_FLUSH, null, "clean_preview")
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar versión limpia",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "«$cleanSentencePreview»",
                            color = Color(0xFF0F172A),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        )
                    }
                }

                if (isSentenceComplete) {
                    Button(
                        onClick = { advanceToNextSentence() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("¡Excelente! Siguiente Oración", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
                    }
                }
            }

            if (gameState == "won" || gameState == "lost") {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A).copy(alpha = 0.45f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(
                            2.dp,
                            if (gameState == "won") Color(0xFF10B981) else Color(0xFFE11D48)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(if (gameState == "won") "🏆" else "💡", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (gameState == "won") "¡Discurso 100% Limpio!" else "¡Sigue Practicando!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Puntuación Final: $score pts • Mejor Racha: 🔥 x$bestStreak",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFBE185D),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    currentLevelIndex = 0
                                    currentSentenceIndex = 0
                                    customAiSentence = null
                                    lives = 3
                                    score = 0
                                    streak = 0
                                    bestStreak = 0
                                    eliminatedWords = emptySet()
                                    errorWords = emptySet()
                                    gameState = "playing"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Jugar de Nuevo", fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
