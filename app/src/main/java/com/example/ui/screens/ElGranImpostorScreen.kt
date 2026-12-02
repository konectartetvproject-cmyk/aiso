package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class GamePhase {
    SETUP, PASS_PHONE, REVEAL_ROLE, SPEAKING, VOTING, REVEAL_IMPOSTOR
}

val seriousTopics = listOf(
    "La importancia de la inteligencia artificial en el trabajo",
    "El impacto del liderazgo empático en las empresas",
    "El futuro de la exploración espacial humana",
    "El valor de la educación financiera desde jóvenes",
    "Cómo superar el miedo al cambio profesional",
    "El impacto de la lectura diaria en el cerebro",
    "La ética en la tecnología moderna"
)

val impostorTopics = listOf(
    "Preparar arepas sin que se quemen",
    "Bañar a un gato que odia el agua",
    "Comer sopa caliente con tenedor",
    "Dormir una siesta a escondidas en la oficina",
    "Bailar reguetón frente al espejo",
    "Atrapar un mosquito a las 3 de la mañana",
    "Sobrevivir a una fila eterna en el banco"
)

private val rhetoricalChallenges = listOf(
    "Debes empezar tu intervención con una Pregunta Retórica.",
    "Debes incluir una Metáfora en tu argumento.",
    "Debes hacer una Pausa Dramática de 2 segundos a mitad de tu discurso.",
    "Debes cerrar tu intervención con un Llamado a la Acción.",
    "Debes usar una estructura de 3 puntos (Tricolon)."
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElGranImpostorScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(GamePhase.SETUP) }
    var numPlayers by remember { mutableIntStateOf(4) }
    var speechDuration by remember { mutableIntStateOf(45) }

    var seriousTopic by remember { mutableStateOf("") }
    var impostorTopic by remember { mutableStateOf("") }
    var roundConstraint by remember { mutableStateOf("") }
    var impostorIndex by remember { mutableIntStateOf(0) }
    var isGeneratingAiTopics by remember { mutableStateOf(false) }
    var customAiPackReady by remember { mutableStateOf(false) }

    var currentPlayerIndex by remember { mutableIntStateOf(0) }
    var votedPlayerIndex by remember { mutableStateOf<Int?>(null) }
    var groupStreak by remember { mutableIntStateOf(0) }

    var timeLeft by remember { mutableIntStateOf(45) }
    var isTimerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isTimerRunning, timeLeft) {
        if (isTimerRunning && timeLeft > 0) {
            delay(1000)
            timeLeft--
        } else if (timeLeft == 0) {
            isTimerRunning = false
        }
    }

    fun generateAiImpostorTopics() {
        if (isGeneratingAiTopics) return
        isGeneratingAiTopics = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val prompt = """
                    Genera para el juego de oratoria "El Gran Impostor":
                    1. Un tema serio y profesional de conferencia.
                    2. Un tema cotidiano absurdo y cómico que pueda defenderse con metáforas parecidas al tema serio.
                    3. Un reto retórico breve (ej. usar una anáfora, pregunta retórica o pausa dramática).
                    Formato exacto en 3 líneas:
                    SERIO: <tema serio>
                    IMPOSTOR: <tema cómico>
                    RETO: <regla retórica>
                """.trimIndent()
                val resp = model.generateContent(prompt).text.orEmpty()
                val s = resp.lines().firstOrNull { it.startsWith("SERIO:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val i = resp.lines().firstOrNull { it.startsWith("IMPOSTOR:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                val r = resp.lines().firstOrNull { it.startsWith("RETO:", ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
                if (s.isNotBlank() && i.isNotBlank()) {
                    seriousTopic = s
                    impostorTopic = i
                    roundConstraint = r.ifBlank { rhetoricalChallenges.random() }
                    customAiPackReady = true
                }
            } catch (_: Exception) {
                seriousTopic = seriousTopics.random()
                impostorTopic = impostorTopics.random()
                roundConstraint = rhetoricalChallenges.random()
            } finally {
                isGeneratingAiTopics = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "El Gran Impostor Retórico",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Subtexto, Metáforas y Persuasión en Grupo",
                            fontSize = 11.sp,
                            color = Color(0xFF0891B2)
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
                    if (groupStreak > 0) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Text(
                                "🔥 Racha x$groupStreak",
                                color = Color(0xFFB45309),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFECFEFF)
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
                            Color(0xFFECFEFF),
                            Color(0xFFCFFAFE),
                            Color(0xFFF0FDFA)
                        )
                    )
                )
        ) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                },
                label = "game_phase"
            ) { currentPhase ->
                when (currentPhase) {
                    GamePhase.SETUP -> SetupPhase(
                        numPlayers = numPlayers,
                        onNumPlayersChange = { numPlayers = it },
                        speechDuration = speechDuration,
                        onDurationChange = { speechDuration = it },
                        isGeneratingAiTopics = isGeneratingAiTopics,
                        customAiPackReady = customAiPackReady,
                        onGenerateAiPack = { generateAiImpostorTopics() },
                        onStart = {
                            if (!customAiPackReady || seriousTopic.isBlank()) {
                                seriousTopic = seriousTopics.random()
                                impostorTopic = impostorTopics.random()
                                roundConstraint = rhetoricalChallenges.random()
                            }
                            customAiPackReady = false
                            impostorIndex = Random.nextInt(numPlayers)
                            currentPlayerIndex = 0
                            votedPlayerIndex = null
                            timeLeft = speechDuration
                            phase = GamePhase.PASS_PHONE
                        }
                    )
                    GamePhase.PASS_PHONE -> PassPhonePhase(
                        playerNumber = currentPlayerIndex + 1,
                        onReveal = { phase = GamePhase.REVEAL_ROLE }
                    )
                    GamePhase.REVEAL_ROLE -> RevealRolePhase(
                        playerNumber = currentPlayerIndex + 1,
                        isImpostor = currentPlayerIndex == impostorIndex,
                        topic = if (currentPlayerIndex == impostorIndex) impostorTopic else seriousTopic,
                        constraint = roundConstraint,
                        onNext = {
                            if (currentPlayerIndex < numPlayers - 1) {
                                currentPlayerIndex++
                                phase = GamePhase.PASS_PHONE
                            } else {
                                currentPlayerIndex = 0
                                timeLeft = speechDuration
                                isTimerRunning = false
                                phase = GamePhase.SPEAKING
                            }
                        }
                    )
                    GamePhase.SPEAKING -> SpeakingPhase(
                        playerNumber = currentPlayerIndex + 1,
                        totalPlayers = numPlayers,
                        constraint = roundConstraint,
                        timeLeft = timeLeft,
                        isTimerRunning = isTimerRunning,
                        onToggleTimer = { isTimerRunning = !isTimerRunning },
                        onNextPlayer = {
                            if (currentPlayerIndex < numPlayers - 1) {
                                currentPlayerIndex++
                                timeLeft = speechDuration
                                isTimerRunning = false
                            } else {
                                isTimerRunning = false
                                phase = GamePhase.VOTING
                            }
                        }
                    )
                    GamePhase.VOTING -> VotingPhase(
                        numPlayers = numPlayers,
                        votedPlayerIndex = votedPlayerIndex,
                        onSelectSuspect = { votedPlayerIndex = it },
                        onReveal = {
                            if (votedPlayerIndex == impostorIndex) {
                                groupStreak++
                            } else {
                                groupStreak = 0
                            }
                            phase = GamePhase.REVEAL_IMPOSTOR
                        }
                    )
                    GamePhase.REVEAL_IMPOSTOR -> RevealImpostorPhase(
                        impostorNumber = impostorIndex + 1,
                        votedNumber = votedPlayerIndex?.plus(1),
                        seriousTopic = seriousTopic,
                        impostorTopic = impostorTopic,
                        onRestart = { phase = GamePhase.SETUP }
                    )
                }
            }
        }
    }
}

@Composable
fun SetupPhase(
    numPlayers: Int,
    onNumPlayersChange: (Int) -> Unit,
    speechDuration: Int,
    onDurationChange: (Int) -> Unit,
    isGeneratingAiTopics: Boolean,
    customAiPackReady: Boolean,
    onGenerateAiPack: () -> Unit,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(2.dp, Color(0xFF0891B2)),
            modifier = Modifier.size(88.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = Color(0xFF0891B2),
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Text(
            text = "El Gran Impostor",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF1E293B),
            textAlign = TextAlign.Center
        )

        Text(
            text = "Todos los oradores reciben un tema serio excepto el Impostor, que recibe un tema absurdo. Cada jugador debe defender su tema usando metáforas sin ser descubierto.",
            fontSize = 14.sp,
            color = Color(0xFF475569),
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.5.dp, Color(0xFF67E8F9)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "NÚMERO DE ORADORES",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0891B2)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (numPlayers > 3) onNumPlayersChange(numPlayers - 1) },
                        modifier = Modifier.background(Color(0xFFECFEFF), CircleShape)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Menos", tint = Color(0xFF0E7490))
                    }
                    Text(
                        text = "$numPlayers",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1E293B),
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                    IconButton(
                        onClick = { if (numPlayers < 10) onNumPlayersChange(numPlayers + 1) },
                        modifier = Modifier.background(Color(0xFFECFEFF), CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Más", tint = Color(0xFF0E7490))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "TIEMPO POR INTERVENCIÓN",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0891B2)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 45, 60).forEach { sec ->
                        val isSel = speechDuration == sec
                        OutlinedButton(
                            onClick = { onDurationChange(sec) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSel) Color(0xFF0891B2) else Color.White,
                                contentColor = if (isSel) Color.White else Color(0xFF475569)
                            ),
                            border = BorderStroke(1.5.dp, if (isSel) Color(0xFF0891B2) else Color(0xFFCBD5E1)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${sec}s", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onGenerateAiPack,
            enabled = !isGeneratingAiTopics,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, Color(0xFF7C3AED)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF7C3AED)
            ),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (isGeneratingAiTopics) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generando temas secretos con IA...", fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (customAiPackReady) "✨ ¡Tema Secreto IA Listo! (Generar otro)" else "+ Generar Tema Secreto y Pista con IA",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Button(
            onClick = onStart,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0891B2)),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Repartir Roles Secretos", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}

@Composable
fun PassPhonePhase(playerNumber: Int, onReveal: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(2.dp, Color(0xFF0891B2)),
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = Color(0xFF0891B2),
                    modifier = Modifier.size(48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Entrega el teléfono en privado al",
            fontSize = 18.sp,
            color = Color(0xFF475569)
        )
        Text(
            text = "Orador $playerNumber",
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF1E293B)
        )
        Spacer(modifier = Modifier.height(48.dp))
        Button(
            onClick = onReveal,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Soy el Orador $playerNumber • Ver mi Tema", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}

@Composable
fun RevealRolePhase(
    playerNumber: Int,
    isImpostor: Boolean,
    topic: String,
    constraint: String,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = if (isImpostor) Color(0xFFE11D48) else Color(0xFF0284C7),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (isImpostor) "🕵️ ROL SECRETO: IMPOSTOR RETÓRICO" else "🎙️ ROL: ORADOR OFICIAL",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(2.5.dp, if (isImpostor) Color(0xFFE11D48) else Color(0xFF0284C7)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "TU TEMA ASIGNADO ES:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF64748B)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "«$topic»",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                ) {
                    Text(
                        text = "🎯 Regla de la Ronda: $constraint",
                        color = Color(0xFFB45309),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
        Button(
            onClick = onNext,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0891B2)),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Ocultar mi Rol y Continuar", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}

@Composable
fun SpeakingPhase(
    playerNumber: Int,
    totalPlayers: Int,
    constraint: String,
    timeLeft: Int,
    isTimerRunning: Boolean,
    onToggleTimer: () -> Unit,
    onNextPlayer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "TURNO EN EL ESCENARIO ($playerNumber DE $totalPlayers)",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0891B2)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Orador $playerNumber",
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF1E293B)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                shadowElevation = 2.dp
            ) {
                Text(
                    text = "🎯 Recuerda: $constraint",
                    color = Color(0xFFB45309),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Surface(
            modifier = Modifier
                .size(196.dp)
                .clickable { onToggleTimer() },
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(
                4.dp,
                if (timeLeft <= 10) Color(0xFFE11D48) else Color(0xFF0891B2)
            ),
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${timeLeft}s",
                        fontSize = 60.sp,
                        fontWeight = FontWeight.Black,
                        color = if (timeLeft <= 10) Color(0xFFE11D48) else Color(0xFF1E293B)
                    )
                    Text(
                        text = if (isTimerRunning) "Toca para pausar" else "Toca para iniciar",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onToggleTimer,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, Color(0xFF0891B2)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0891B2)
                )
            ) {
                Text(if (isTimerRunning) "Pausar" else "Iniciar Reloj", fontWeight = FontWeight.ExtraBold)
            }

            Button(
                onClick = onNextPlayer,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    if (playerNumber < totalPlayers) "Siguiente Orador" else "Ir a Votación",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun VotingPhase(
    numPlayers: Int,
    votedPlayerIndex: Int?,
    onSelectSuspect: (Int) -> Unit,
    onReveal: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = Icons.Default.HowToVote,
            contentDescription = null,
            tint = Color(0xFFD97706),
            modifier = Modifier.size(64.dp)
        )
        Text(
            text = "¡Deliberación del Jurado!",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF1E293B),
            textAlign = TextAlign.Center
        )
        Text(
            text = "Selecciona al orador que el grupo considera que estaba defendiendo el tema absurdo:",
            fontSize = 14.sp,
            color = Color(0xFF475569),
            textAlign = TextAlign.Center
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (idx in 0 until numPlayers) {
                val isSelected = votedPlayerIndex == idx
                Surface(
                    onClick = { onSelectSuspect(idx) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) Color(0xFFFFE4E6) else Color.White,
                    border = BorderStroke(
                        1.5.dp,
                        if (isSelected) Color(0xFFE11D48) else Color(0xFFCBD5E1)
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Orador ${idx + 1}",
                            color = Color(0xFF1E293B),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        if (isSelected) {
                            Text("SOSPECHOSO ELEGIDO", color = Color(0xFFBE123C), fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onReveal,
            enabled = votedPlayerIndex != null,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Revelar Verdad", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}

@Composable
fun RevealImpostorPhase(
    impostorNumber: Int,
    votedNumber: Int?,
    seriousTopic: String,
    impostorTopic: String,
    onRestart: () -> Unit
) {
    val groupWon = votedNumber == impostorNumber
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(if (groupWon) "🕵️‍♂️" else "🎭", fontSize = 54.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (groupWon) "¡El Público Descubrió al Impostor!" else "¡El Impostor Persuadió a Todos!",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (groupWon) Color(0xFF059669) else Color(0xFFE11D48),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "El Impostor era el Orador $impostorNumber",
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF1E293B),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.5.dp, Color(0xFF67E8F9)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("TEMA OFICIAL DE LA SALA:", color = Color(0xFF64748B), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(seriousTopic, color = Color(0xFF0284C7), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

                Spacer(modifier = Modifier.height(18.dp))

                Text("TEMA SECRETO DEL IMPOSTOR:", color = Color(0xFF64748B), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(impostorTopic, color = Color(0xFFE11D48), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onRestart,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Jugar Nueva Partida", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}
