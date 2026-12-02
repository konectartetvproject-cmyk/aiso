package com.example.ui.screens

import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val charadesCategories = mapOf(
    "Emociones Escénicas" to listOf(
        "Autoridad Serena", "Entusiasmo Contagioso", "Asombro Genuino", "Empatía Profunda",
        "Indignación Justa", "Urgencia Ejecutiva", "Curiosidad Intrigante", "Gratitud Sincera",
        "Determinación Inquebrantable", "Confianza Absoluta", "Suspenso Dramático", "Inspiración"
    ),
    "Arquetipos del Libro" to listOf(
        "Ernesto el Erudito", "Susana la Sniper", "Nicanor el Negativo", "El Orador que Lee Todo",
        "El Orador con Pánico Escénico", "El Líder Carismático", "El Público Aburrido",
        "El Moderador Imparcial", "El Vendedor Persuasivo", "El Mentor Sabio"
    ),
    "Retos en Escena" to listOf(
        "Se apaga el micrófono en pleno clímax", "Olvidas la siguiente diapositiva",
        "Alguien interrumpe desde la primera fila", "Recibes una ovación de pie",
        "Explicas un gráfico complejo sin hablar", "Pides silencio solo con la mirada",
        "Conectas con las tres zonas del auditorio", "Cierras una venta millonaria"
    )
)

private val charadesConstraints = listOf(
    "Exprésalo usando únicamente gestos de manos y postura abierta",
    "Exprésalo solo con el rostro y la mirada (manos quietas)",
    "Exprésalo en cámara lenta como en cine mudo",
    "Exprésalo desplazándote por los 3 sectores del escenario",
    "Exprésalo con la máxima energía corporal posible (sin emitir sonido)",
    "Exprésalo pasando de la duda total a la seguridad absoluta en 5 segundos"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharadesGameScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var gameState by remember { mutableStateOf("start") }
    var selectedCategory by remember { mutableStateOf("Emociones Escénicas") }
    var roundDuration by remember { mutableIntStateOf(60) }
    var timeLeft by remember { mutableIntStateOf(60) }
    var isPaused by remember { mutableStateOf(false) }

    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var bestStreak by remember { mutableIntStateOf(0) }
    var currentWord by remember { mutableStateOf("") }
    var currentConstraint by remember { mutableStateOf("") }
    var isGeneratingAiCard by remember { mutableStateOf(false) }

    val guessedWords = remember { mutableStateListOf<String>() }
    val skippedWords = remember { mutableStateListOf<String>() }

    fun pickNextCard() {
        val list = charadesCategories[selectedCategory] ?: charadesCategories.values.first()
        var next = list.random()
        if (list.size > 1) {
            while (next == currentWord) {
                next = list.random()
            }
        }
        currentWord = next
        currentConstraint = charadesConstraints.random()
    }

    fun generateAiCharadeCard() {
        if (isGeneratingAiCard) return
        isGeneratingAiCard = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Genera una tarjeta para el juego "Charadas de Oratoria y Lenguaje Corporal" en la categoría "$selectedCategory".
                    Línea 1: ACTUACION: <situación, emoción o personaje escénico en máximo 6 palabras>
                    Línea 2: CONSIGNA: <instrucción física no verbal en máximo 12 palabras>
                """.trimIndent()
                val resp = model.generateContent(prompt).text.orEmpty()
                val act = resp.lines().firstOrNull { it.startsWith("ACTUACION:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val con = resp.lines().firstOrNull { it.startsWith("CONSIGNA:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                if (act.isNotBlank()) {
                    currentWord = "✨ $act"
                    currentConstraint = con.ifBlank { charadesConstraints.random() }
                }
            } catch (_: Exception) {
                pickNextCard()
            } finally {
                isGeneratingAiCard = false
            }
        }
    }

    LaunchedEffect(gameState, timeLeft, isPaused) {
        if (gameState == "playing" && !isPaused && timeLeft > 0) {
            delay(1000)
            timeLeft--
            if (timeLeft == 0) {
                gameState = "finished"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Charadas de Oratoria",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Expresión Corporal Luminosa • Rachas y Tarjetas IA",
                            fontSize = 11.sp,
                            color = Color(0xFFB45309)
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
                    if (gameState == "playing") {
                        TextButton(
                            onClick = { generateAiCharadeCard() },
                            enabled = !isGeneratingAiCard
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (isGeneratingAiCard) "IA..." else "+ Tarjeta IA",
                                color = Color(0xFF7C3AED),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { isPaused = !isPaused }) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isPaused) "Reanudar" else "Pausar",
                                tint = Color(0xFF1E293B)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFFFFBEB)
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
                            Color(0xFFFFFBEB),
                            Color(0xFFFEF3C7),
                            Color(0xFFFFEDD5)
                        )
                    )
                )
        ) {
            when (gameState) {
                "start" -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                            modifier = Modifier.size(88.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🎭", fontSize = 44.sp)
                            }
                        }

                        Text(
                            text = "Laboratorio de Lenguaje No Verbal",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E293B),
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "El 55% del impacto escénico proviene de tu lenguaje corporal. Actúa cada emoción, arquetipo o situación sin pronunciar ni una sola palabra.",
                            color = Color(0xFF475569),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        // Selector de Categoría Luminoso
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "1. ELIGE LA CATEGORÍA:",
                                    color = Color(0xFFB45309),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                charadesCategories.keys.forEach { category ->
                                    val isSelected = selectedCategory == category
                                    Surface(
                                        onClick = { selectedCategory = category },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) Color(0xFFD97706) else Color(0xFFFFFBEB),
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isSelected) Color(0xFFB45309) else Color(0xFFFDE68A)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = category,
                                            color = if (isSelected) Color.White else Color(0xFF1E293B),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Selector de Tiempo Luminoso
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(45, 60, 90).forEach { seconds ->
                                val isSel = roundDuration == seconds
                                OutlinedButton(
                                    onClick = { roundDuration = seconds },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSel) Color(0xFFD97706) else Color.White,
                                        contentColor = if (isSel) Color.White else Color(0xFF475569)
                                    ),
                                    border = BorderStroke(1.5.dp, if (isSel) Color(0xFFD97706) else Color(0xFFFCD34D)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${seconds}s", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = {
                                score = 0
                                streak = 0
                                bestStreak = 0
                                timeLeft = roundDuration
                                isPaused = false
                                guessedWords.clear()
                                skippedWords.clear()
                                pickNextCard()
                                gameState = "playing"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Text(
                                "¡Subir al Escenario!",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }

                "playing" -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🏆 Puntos: $score",
                                        color = Color(0xFF047857),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                    if (streak > 1) {
                                        Text(
                                            text = "🔥 x$streak",
                                            color = Color(0xFFD97706),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = if (timeLeft <= 10) Color(0xFFFFE4E6) else Color.White,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.5.dp, if (timeLeft <= 10) Color(0xFFE11D48) else Color(0xFF0284C7)),
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isPaused) "PAUSA" else "${timeLeft}s",
                                        color = if (timeLeft <= 10) Color(0xFFBE123C) else Color(0xFF1E293B),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        }

                        // Tarjeta Principal de Actuación Luminosa de Alto Contraste
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 20.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                            border = BorderStroke(2.5.dp, Color(0xFFF59E0B))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                ) {
                                    Text(
                                        text = selectedCategory.uppercase(),
                                        color = Color(0xFFB45309),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = currentWord,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF1E293B),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 36.sp
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Surface(
                                    color = Color(0xFFF0F9FF),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFF38BDF8))
                                ) {
                                    Text(
                                        text = "🎯 Consigna: $currentConstraint",
                                        color = Color(0xFF0369A1),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        // Botones de Pasar / Correcto
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Button(
                                onClick = {
                                    view.playSoundEffect(SoundEffectConstants.CLICK)
                                    streak = 0
                                    skippedWords.add(currentWord)
                                    pickNextCard()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pasar", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }

                            Button(
                                onClick = {
                                    view.playSoundEffect(SoundEffectConstants.CLICK)
                                    streak++
                                    if (streak > bestStreak) bestStreak = streak
                                    score += 1 + (streak / 3)
                                    guessedWords.add(currentWord)
                                    pickNextCard()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("¡Logrado!", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }

                "finished" -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp)
                    ) {
                        Text("🎭", fontSize = 52.sp)
                        Text(
                            text = "¡Ronda Completada!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            text = "$score pts • Mejor Racha: 🔥 x$bestStreak",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFD97706),
                            textAlign = TextAlign.Center
                        )

                        if (guessedWords.isNotEmpty() || skippedWords.isNotEmpty()) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (guessedWords.isNotEmpty()) {
                                        Text(
                                            "✅ Logradas (${guessedWords.size}): ${guessedWords.joinToString(", ")}",
                                            color = Color(0xFF047857),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    if (skippedWords.isNotEmpty()) {
                                        Text(
                                            "⏭️ Pasadas (${skippedWords.size}): ${skippedWords.joinToString(", ")}",
                                            color = Color(0xFFBE123C),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { gameState = "start" },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Nueva Ronda", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
