package com.example.ui.screens

import android.speech.tts.TextToSpeech
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.rememberInAppSpeechController
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class Bubble(
    val id: Int,
    var x: Float,
    var y: Float,
    val radius: Float,
    val text: String,
    val speed: Float,
    val color: Color,
    val isPowerWord: Boolean = false
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color
)

private val voiceChallengeTopics = listOf(
    "Explica en 45 segundos por qué saber hablar en público transforma tu carrera profesional.",
    "Defiende una idea para mejorar la educación en tu ciudad sin usar ninguna muletilla.",
    "Cuenta una lección importante que hayas aprendido superando un obstáculo difícil.",
    "Presenta tu proyecto o profesión como si estuvieras frente a un inversionista clave.",
    "Habla sobre el impacto de la disciplina diaria frente a la motivación pasajera."
)

private val detectedFillersSet = setOf(
    "eh", "este", "bueno", "osea", "pues", "digamos", "básicamente", "basicamente", "tipo", "nada", "entonces", "mmm"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EsquivaMuletillasGameScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Arcade Pop, 1 = Reto de Voz en Vivo

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Esquiva Muletillas",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            if (selectedMode == 0) "Modo Arcade • Estalla Muletillas y Suma Combos" else "Modo Voz en Vivo • Retos con IA",
                            fontSize = 11.sp,
                            color = Color(0xFF0369A1)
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFF0F9FF)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF0F9FF),
                            Color(0xFFE0F2FE),
                            Color(0xFFECFDF5)
                        )
                    )
                )
        ) {
            // Selector de Modo Claro
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Color(0xFFE11D48),
                        activeContentColor = Color.White,
                        inactiveContainerColor = Color.White,
                        inactiveContentColor = Color(0xFF334155)
                    )
                ) {
                    Text("🎯 Arcade Pop", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                SegmentedButton(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Color(0xFF059669),
                        activeContentColor = Color.White,
                        inactiveContainerColor = Color.White,
                        inactiveContentColor = Color(0xFF334155)
                    )
                ) {
                    Text("🎙️ Reto de Voz IA", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (selectedMode == 0) {
                ArcadeBubblePopMode(modifier = Modifier.weight(1f))
            } else {
                LiveVoiceNoFillersMode(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ArcadeBubblePopMode(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val ttsInstance = TextToSpeech(context) {}
        ttsInstance.language = Locale("es", "ES")
        tts = ttsInstance
        onDispose {
            ttsInstance.stop()
            ttsInstance.shutdown()
        }
    }

    val textMeasurer = rememberTextMeasurer()
    var score by remember { mutableIntStateOf(0) }
    var bestCombo by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(5) }
    var level by remember { mutableIntStateOf(1) }
    var combo by remember { mutableIntStateOf(0) }
    var slowMotionTicks by remember { mutableIntStateOf(0) }
    var isGameOver by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isGeneratingAiWave by remember { mutableStateOf(false) }
    var activeThemeBadge by remember { mutableStateOf("Oratoria General") }
    var statusBanner by remember {
        mutableStateOf("🔴 Estalla las muletillas rojas • 🟢 Deja pasar las técnicas verdes")
    }

    val bubbles = remember { mutableStateListOf<Bubble>() }
    val particles = remember { mutableStateListOf<Particle>() }

    val fillerWords = remember {
        mutableStateListOf("Eh...", "Este...", "Bueno...", "O sea", "Digamos", "Básicamente", "Tipo...", "Pues...")
    }
    val powerWords = remember {
        mutableStateListOf("✨ Pausa 2s", "✨ Mirada", "✨ Voz Firme", "✨ Historia", "✨ Tricolon")
    }
    val fillerColors = listOf(Color(0xFFE11D48), Color(0xFFDC2626), Color(0xFFDB2777), Color(0xFFEA580C))

    var bubbleIdCounter by remember { mutableIntStateOf(0) }
    var screenWidth by remember { mutableFloatStateOf(0f) }
    var screenHeight by remember { mutableFloatStateOf(0f) }

    fun generateAiArcadeWave() {
        if (isGeneratingAiWave) return
        isGeneratingAiWave = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val themes = listOf("Ventas Ejecutivas", "Debate Político", "Defensa de Tesis", "Conferencia TED", "Liderazgo de Equipos")
                val chosenTheme = themes.random()
                val prompt = """
                    Genera 5 muletillas típicas o vicios verbales cortos (máximo 2 palabras cada uno) y 4 conectores o técnicas de poder cortos (máximo 2 palabras cada uno) para una presentación de "$chosenTheme".
                    Responde en dos líneas exactas separadas por salto de línea:
                    MULETILLAS: palabra1, palabra2, palabra3, palabra4, palabra5
                    PODER: tecnica1, tecnica2, tecnica3, tecnica4
                """.trimIndent()
                val response = model.generateContent(prompt).text.orEmpty()
                val mLine = response.lines().firstOrNull { it.startsWith("MULETILLAS:", ignoreCase = true) }
                val pLine = response.lines().firstOrNull { it.startsWith("PODER:", ignoreCase = true) }
                val newFillers = mLine?.substringAfter(":")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                val newPowers = pLine?.substringAfter(":")?.split(",")?.map { "✨ ${it.trim()}" }?.filter { it.length > 3 }.orEmpty()
                if (newFillers.size >= 3 && newPowers.size >= 2) {
                    fillerWords.clear()
                    fillerWords.addAll(newFillers)
                    powerWords.clear()
                    powerWords.addAll(newPowers)
                    activeThemeBadge = "Oleada IA: $chosenTheme"
                    statusBanner = "✨ ¡Oleada IA activada ($chosenTheme)! Nuevas muletillas y técnicas en juego."
                }
            } catch (_: Exception) {
                statusBanner = "⚡ Oleada Especial AISO cargada."
            } finally {
                isGeneratingAiWave = false
            }
        }
    }

    LaunchedEffect(isPlaying, isGameOver) {
        if (isPlaying && !isGameOver) {
            var lastSpawnTime = System.currentTimeMillis()
            var spawnInterval = 1600L

            while (isActive) {
                val currentTime = System.currentTimeMillis()
                if (slowMotionTicks > 0) slowMotionTicks--

                if (currentTime - lastSpawnTime > spawnInterval && screenWidth > 0) {
                    val isPower = Random.nextFloat() < 0.24f
                    val radius = Random.nextFloat() * 20f + 82f
                    val x = Random.nextFloat() * (screenWidth - radius * 2).coerceAtLeast(10f) + radius
                    val baseSpeed = Random.nextFloat() * 2.4f + 3.4f + (level * 0.6f)
                    bubbles.add(
                        Bubble(
                            id = bubbleIdCounter++,
                            x = x,
                            y = -radius,
                            radius = radius,
                            text = if (isPower) powerWords.random() else fillerWords.random(),
                            speed = baseSpeed,
                            color = if (isPower) Color(0xFF059669) else fillerColors.random(),
                            isPowerWord = isPower
                        )
                    )
                    lastSpawnTime = currentTime
                    spawnInterval = (1600L - (level * 115L)).coerceAtLeast(560L)
                }

                val speedFactor = if (slowMotionTicks > 0) 0.45f else 1f
                val bubblesToRemove = mutableListOf<Bubble>()
                for (bubble in bubbles) {
                    bubble.y += bubble.speed * speedFactor
                    if (bubble.y - bubble.radius > screenHeight - 155f) {
                        bubblesToRemove.add(bubble)
                        if (bubble.isPowerWord) {
                            combo++
                            if (combo > bestCombo) bestCombo = combo
                            val bonus = 25 + (combo * 3)
                            score += bonus
                            if (lives < 5) lives++
                            statusBanner = "🌟 ¡Absorbiste ${bubble.text}! (+$bonus pts • Racha x$combo)"
                        } else {
                            tts?.speak(bubble.text, TextToSpeech.QUEUE_FLUSH, null, null)
                            lives -= 1
                            combo = 0
                            statusBanner = "⚠️ Se escapó la muletilla «${bubble.text}» (-1 Vida)"
                            if (lives <= 0) {
                                isGameOver = true
                            }
                        }
                    }
                }
                bubbles.removeAll(bubblesToRemove)

                val particlesToRemove = mutableListOf<Particle>()
                for (particle in particles) {
                    particle.x += particle.vx
                    particle.y += particle.vy
                    particle.vy += 0.25f
                    particle.life -= 0.04f
                    if (particle.life <= 0) particlesToRemove.add(particle)
                }
                particles.removeAll(particlesToRemove)

                delay(16)
            }
        }
    }

    fun popBubble(bubble: Bubble) {
        view.playSoundEffect(SoundEffectConstants.CLICK)
        bubbles.remove(bubble)

        if (bubble.isPowerWord) {
            combo = 0
            score = (score - 10).coerceAtLeast(0)
            statusBanner = "❗ No estalles las técnicas verdes (${bubble.text}) — déjalas llegar al orador."
        } else {
            combo++
            if (combo > bestCombo) bestCombo = combo
            val mult = (1 + combo / 3).coerceAtMost(5)
            val pts = 10 * mult
            score += pts
            level = (score / 120) + 1
            statusBanner = "💥 ¡Muletilla eliminada! +$pts pts" + if (mult > 1) " (🔥 Combo x$mult)" else ""
        }

        for (i in 0..18) {
            val angle = Random.nextFloat() * 2 * Math.PI.toFloat()
            val speed = Random.nextFloat() * 14f + 4f
            particles.add(
                Particle(
                    x = bubble.x,
                    y = bubble.y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    life = 1f,
                    color = bubble.color
                )
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!isPlaying && !isGameOver) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFE4E6),
                    border = BorderStroke(2.dp, Color(0xFFE11D48)),
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("🎯", fontSize = 42.sp)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "¡Estalla las Muletillas!",
                    color = Color(0xFF1E293B),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFBAE6FD)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "🔴 Toca las Muletillas Rojas («Eh...», «Este...», «O sea») antes de que lleguen al micrófono para encadenar Combos x2, x3 y x5.",
                            color = Color(0xFFBE123C),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            "🟢 Deja pasar las Técnicas Verdes («✨ Pausa 2s», «✨ Mirada») para que el orador las absorba y sume puntos + vida.",
                            color = Color(0xFF047857),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            "✨ Usa el botón «+ Oleada IA» para generar muletillas y conectores de distintos escenarios profesionales.",
                            color = Color(0xFF0369A1),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { generateAiArcadeWave() },
                    enabled = !isGeneratingAiWave,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0284C7)
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (isGeneratingAiWave) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generando oleada con IA...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("+ Generar Oleada Temática con IA ($activeThemeBadge)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        isPlaying = true
                        isGameOver = false
                        lives = 5
                        score = 0
                        level = 1
                        combo = 0
                        bestCombo = 0
                        bubbles.clear()
                        particles.clear()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("¡Comenzar Partida!", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        screenWidth = it.width.toFloat()
                        screenHeight = it.height.toFloat()
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val clickedBubbles = bubbles.filter { bubble ->
                                val dx = offset.x - bubble.x
                                val dy = offset.y - bubble.y
                                val distance = sqrt(dx * dx + dy * dy)
                                distance <= bubble.radius + 65f
                            }
                            clickedBubbles.lastOrNull()?.let { popBubble(it) }
                        }
                    }
            ) {
                for (particle in particles) {
                    drawCircle(
                        color = particle.color.copy(alpha = particle.life),
                        radius = 11f * particle.life,
                        center = Offset(particle.x, particle.y)
                    )
                }
                for (bubble in bubbles) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(bubble.color.copy(alpha = 0.78f), bubble.color),
                            center = Offset(bubble.x - bubble.radius * 0.25f, bubble.y - bubble.radius * 0.25f),
                            radius = bubble.radius
                        ),
                        radius = bubble.radius,
                        center = Offset(bubble.x, bubble.y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.38f),
                        radius = bubble.radius * 0.22f,
                        center = Offset(bubble.x - bubble.radius * 0.35f, bubble.y - bubble.radius * 0.35f)
                    )
                    val textLayoutResult = textMeasurer.measure(
                        text = bubble.text,
                        style = TextStyle(
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    drawText(
                        textLayoutResult = textLayoutResult,
                        topLeft = Offset(
                            bubble.x - textLayoutResult.size.width / 2f,
                            bubble.y - textLayoutResult.size.height / 2f
                        )
                    )
                }
            }

            // HUD Superior Luminoso
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFBAE6FD)),
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Nv. $level", color = Color(0xFFD97706), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            Text("$score pts", color = Color(0xFF1E293B), fontWeight = FontWeight.Black, fontSize = 16.sp)
                            if (combo > 1) {
                                Surface(
                                    color = Color(0xFFFFE4E6),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "🔥 Racha x$combo",
                                        color = Color(0xFFE11D48),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { slowMotionTicks = 180 },
                            enabled = slowMotionTicks == 0 && score >= 30,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(if (slowMotionTicks > 0) "⏳ Pausa Activa" else "⏸️ Pausa 2s", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFECDD3))
                        ) {
                            Text(
                                text = "❤️".repeat(lives.coerceAtLeast(0)),
                                fontSize = 15.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = statusBanner,
                            color = Color(0xFF1E293B),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    SmallFloatingActionButton(
                        onClick = { generateAiArcadeWave() },
                        containerColor = Color(0xFF7C3AED),
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Oleada IA", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Zona Inferior del Orador Luminosa
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xFFBAE6FD).copy(alpha = 0.65f))
                        )
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎤", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Orador en Escena • $activeThemeBadge",
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (isGameOver) {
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
                        border = BorderStroke(2.dp, Color(0xFFE11D48)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Text("🏆", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "¡Partida Finalizada!",
                                color = Color(0xFF1E293B),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Puntuación Final: $score pts",
                                color = Color(0xFFE11D48),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "Mejor Racha de Combo: 🔥 x$bestCombo",
                                color = Color(0xFFD97706),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    isGameOver = false
                                    lives = 5
                                    score = 0
                                    level = 1
                                    combo = 0
                                    bestCombo = 0
                                    bubbles.clear()
                                    particles.clear()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Volver a Jugar", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceNoFillersMode(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var currentTopic by remember { mutableStateOf(voiceChallengeTopics.random()) }
    var isGeneratingTopic by remember { mutableStateOf(false) }
    var timeLeft by remember { mutableIntStateOf(45) }
    var liveTranscript by remember { mutableStateOf("") }
    var hasFinishedRound by remember { mutableStateOf(false) }

    val speechController = rememberInAppSpeechController(
        language = "es-ES",
        continuous = true,
        onTranscriptChanged = { text ->
            liveTranscript = text
        }
    )

    val words = remember(liveTranscript) {
        liveTranscript.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    }
    val detectedFillers = remember(words) {
        words.filter { raw ->
            val clean = raw.lowercase().replace(Regex("[^a-zñáéíóú]"), "")
            detectedFillersSet.contains(clean)
        }
    }
    val cleanWordCount = (words.size - detectedFillers.size).coerceAtLeast(0)
    val fluencyPercent = if (words.isEmpty()) 100 else ((cleanWordCount.toFloat() / words.size.toFloat()) * 100).toInt().coerceIn(0, 100)

    LaunchedEffect(speechController.isListening, timeLeft) {
        if (speechController.isListening && timeLeft > 0) {
            delay(1000)
            timeLeft--
            if (timeLeft == 0) {
                speechController.stopAndFinish()
                hasFinishedRound = true
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tarjeta del Reto de Improvisación sin Muletillas
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.5.dp, Color(0xFF10B981)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFFD1FAE5),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "RETO DE FLUIDEZ 45s",
                            color = Color(0xFF047857),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                if (!isGeneratingTopic) {
                                    isGeneratingTopic = true
                                    speechController.cancel()
                                    scope.launch {
                                        try {
                                            val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                                                .generativeModel("gemini-3.8-flash")
                                            val resp = model.generateContent(
                                                "Genera un único reto de improvisación de oratoria de 1 oración (máximo 22 palabras) para hablar durante 45 segundos sin muletillas. Sin comillas."
                                            ).text?.trim().orEmpty()
                                            if (resp.isNotBlank()) {
                                                currentTopic = resp
                                                liveTranscript = ""
                                                timeLeft = 45
                                                hasFinishedRound = false
                                            }
                                        } catch (_: Exception) {
                                            currentTopic = voiceChallengeTopics.random()
                                        } finally {
                                            isGeneratingTopic = false
                                        }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isGeneratingTopic) "IA..." else "+ Reto IA", color = Color(0xFF7C3AED), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        TextButton(
                            onClick = {
                                speechController.cancel()
                                var next = voiceChallengeTopics.random()
                                while (next == currentTopic && voiceChallengeTopics.size > 1) {
                                    next = voiceChallengeTopics.random()
                                }
                                currentTopic = next
                                liveTranscript = ""
                                timeLeft = 45
                                hasFinishedRound = false
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Otro", color = Color(0xFF0284C7), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = currentTopic,
                    color = Color(0xFF1E293B),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 23.sp
                )
            }
        }

        // Indicadores en Vivo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatBadgeCard(
                label = "Tiempo",
                value = "${timeLeft}s",
                color = if (timeLeft <= 10) Color(0xFFDC2626) else Color(0xFF0284C7),
                modifier = Modifier.weight(1f)
            )
            StatBadgeCard(
                label = "Palabras",
                value = "${words.size}",
                color = Color(0xFF059669),
                modifier = Modifier.weight(1f)
            )
            StatBadgeCard(
                label = "Muletillas",
                value = "${detectedFillers.size}",
                color = if (detectedFillers.isEmpty()) Color(0xFF16A34A) else Color(0xFFE11D48),
                modifier = Modifier.weight(1f)
            )
            StatBadgeCard(
                label = "Fluidez",
                value = "$fluencyPercent%",
                color = Color(0xFFD97706),
                modifier = Modifier.weight(1f)
            )
        }

        // Transcripción en Vivo con Muletillas Resaltadas
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(
                1.5.dp,
                if (speechController.isListening) Color(0xFF10B981) else Color(0xFFBAE6FD)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 150.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (speechController.isListening) {
                        "🎙️ Escuchando en vivo (las muletillas se marcan en rojo):"
                    } else {
                        "Transcripción de tu intervención:"
                    },
                    color = if (speechController.isListening) Color(0xFF059669) else Color(0xFF64748B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (words.isEmpty()) {
                    Text(
                        text = "Presiona el botón del micrófono y habla con pausas conscientes en lugar de decir «eh», «este», «bueno» u «o sea».",
                        color = Color(0xFF64748B),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                } else {
                    val annotated = buildAnnotatedString {
                        words.forEachIndexed { idx, w ->
                            val clean = w.lowercase().replace(Regex("[^a-zñáéíóú]"), "")
                            val isFiller = detectedFillersSet.contains(clean)
                            if (isFiller) {
                                withStyle(
                                    SpanStyle(
                                        color = Color(0xFFBE123C),
                                        fontWeight = FontWeight.ExtraBold,
                                        background = Color(0xFFFFE4E6)
                                    )
                                ) {
                                    append(" [$w] ")
                                }
                            } else {
                                withStyle(SpanStyle(color = Color(0xFF1E293B))) {
                                    append(w)
                                    if (idx < words.size - 1) append(" ")
                                }
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        fontSize = 16.sp,
                        lineHeight = 24.sp
                    )
                }
            }
        }

        // Botón de Micrófono
        Button(
            onClick = {
                if (speechController.isListening) {
                    speechController.stopAndFinish()
                    hasFinishedRound = true
                } else {
                    if (timeLeft == 0) timeLeft = 45
                    hasFinishedRound = false
                    liveTranscript = ""
                    speechController.start()
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (speechController.isListening) Color(0xFFDC2626) else Color(0xFF059669)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Icon(
                imageVector = if (speechController.isListening) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = null,
                tint = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (speechController.isListening) "Detener y Ver Diagnóstico" else "Iniciar Reto con Micrófono",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }

        if (hasFinishedRound && words.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "📊 Diagnóstico AISO de Fluidez: $fluencyPercent%",
                        color = Color(0xFFB45309),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (detectedFillers.isEmpty()) {
                            "¡Impecable! Hablaste con ${words.size} palabras y 0 muletillas. Dominas el arte de la pausa consciente."
                        } else {
                            "Pronunciaste ${words.size} palabras y detectamos ${detectedFillers.size} muletilla(s): ${detectedFillers.distinct().joinToString(", ")}. Recuerda la regla del libro: cuando tu mente busque la siguiente idea, cierra los labios 2 segundos y respira."
                        },
                        color = Color(0xFF334155),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadgeCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 18.sp)
            Text(label, color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}
