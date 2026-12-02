package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.OratoryRunnerViewModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OratoryRunnerScreen(
    onBack: () -> Unit,
    viewModel: OratoryRunnerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    BackHandler { onBack() }
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var aiStageMission by remember {
        mutableStateOf("Misión Escénica: Prioriza recolectar Pausas de Poder en el Centro del Escenario.")
    }
    var isGeneratingMission by remember { mutableStateOf(false) }

    fun generateNewRunnerMission() {
        if (isGeneratingMission) return
        isGeneratingMission = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val resp = model.generateContent(
                    "Genera un consejo o misión corta de 1 línea (máximo 18 palabras) sobre dominio del escenario, mirada o pausas para un juego de carrera de oratoria."
                ).text?.trim().orEmpty()
                if (resp.isNotBlank()) {
                    aiStageMission = "✨ Reto IA: $resp"
                }
            } catch (_: Exception) {
                aiStageMission = "✨ Reto IA: Mantén una racha x3 moviéndote entre el Sector Izquierdo y el Centro de Poder."
            } finally {
                isGeneratingMission = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Oratory Runner",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Carrera Escénica Luminosa • Nivel ${state.level}",
                            fontSize = 11.sp,
                            color = Color(0xFFB45309)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color(0xFF1E293B)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { generateNewRunnerMission() },
                        enabled = !isGeneratingMission
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Reto IA",
                            tint = Color(0xFF7C3AED)
                        )
                    }
                    if (state.isPlaying && !state.isGameOver) {
                        IconButton(onClick = { viewModel.togglePause() }) {
                            Icon(
                                imageVector = if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (state.isPaused) "Reanudar" else "Pausar",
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
                            Color(0xFFE0F2FE)
                        )
                    )
                )
        ) {
            if (!state.isPlaying && !state.isGameOver) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.size(96.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("🏃‍♂️", fontSize = 48.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Carrera de Oratoria AISO",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E293B),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Avanza por los 3 sectores del escenario iluminado recolectando técnicas de poder, sumando rachas de combo y esquivando lo que sabotea tu discurso.",
                        textAlign = TextAlign.Center,
                        color = Color(0xFF475569),
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFFCD34D)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "GUÍA RÁPIDA DE ELEMENTOS:",
                                color = Color(0xFFB45309),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                            Text("✅ Recolecta: 💡 Idea Central (+15) • 👀 Mirada (+20) • ⏸️ Pausa de Poder (+25)", color = Color(0xFF047857), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("🛡️ Power-Up: Respiración de Caja (te protege de 1 impacto)", color = Color(0xFF0284C7), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("❌ Esquiva: 🗯️ Muletillas • 😰 Pánico • 🌫️ Mente en Blanco • 🎯 Pregunta Trampa", color = Color(0xFFBE123C), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { generateNewRunnerMission() },
                        enabled = !isGeneratingMission,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF7C3AED)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF7C3AED)
                        ),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isGeneratingMission) "Generando misión IA..." else "+ Generar Misión Escénica con IA", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(
                            "¡Salir al Escenario!",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // HUD Superior Luminoso
                    Surface(
                        color = Color.White,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    for (i in 1..state.maxLives) {
                                        Icon(
                                            imageVector = if (i <= state.lives) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Confianza",
                                            tint = if (i <= state.lives) Color(0xFFE11D48) else Color(0xFFCBD5E1),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    if (state.hasShield) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = Color(0xFFE0F2FE),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, Color(0xFF0284C7))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.Shield,
                                                    contentDescription = "Escudo",
                                                    tint = Color(0xFF0284C7),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Escudo", color = Color(0xFF0284C7), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (state.combo > 1) {
                                        Surface(
                                            color = Color(0xFFFEF3C7),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                        ) {
                                            Text(
                                                text = "🔥 Combo x${(1 + (state.combo / 4)).coerceAtMost(4)} (${state.combo})",
                                                color = Color(0xFFB45309),
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${state.score} pts",
                                        color = Color(0xFF1E293B),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = state.lastFeedback.ifBlank { aiStageMission },
                                color = Color(0xFF475569),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Pista de 3 Carriles Luminosa
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                var dragSwiped = false
                                detectDragGestures(
                                    onDragStart = { dragSwiped = false },
                                    onDragEnd = { dragSwiped = false },
                                    onDragCancel = { dragSwiped = false }
                                ) { change, dragAmount ->
                                    change.consume()
                                    if (!dragSwiped) {
                                        if (dragAmount.x > 25f) {
                                            viewModel.moveRight()
                                            dragSwiped = true
                                        } else if (dragAmount.x < -25f) {
                                            viewModel.moveLeft()
                                            dragSwiped = true
                                        }
                                    }
                                }
                            }
                    ) {
                        val laneWidth = maxWidth / 3
                        val laneNames = listOf("Sector Izq.", "Centro Poder", "Sector Der.")

                        // Fondo de carriles interactivos claros
                        Row(modifier = Modifier.fillMaxSize()) {
                            for (laneIndex in 0..2) {
                                val isCurrentLane = state.playerLane == laneIndex
                                val bgColor by animateColorAsState(
                                    if (isCurrentLane) Color.White.copy(alpha = 0.65f)
                                    else Color.Transparent,
                                    label = "lane_bg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(bgColor)
                                        .clickable { viewModel.setLane(laneIndex) }
                                        .padding(top = 8.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Surface(
                                        color = if (isCurrentLane) Color(0xFFFEF3C7) else Color.White.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrentLane) Color(0xFFF59E0B) else Color(0xFFCBD5E1)
                                        )
                                    ) {
                                        Text(
                                            text = laneNames[laneIndex],
                                            color = if (isCurrentLane) Color(0xFFB45309) else Color(0xFF64748B),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Líneas divisorias de carril punteadas
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val third = size.width / 3f
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 20f), 0f)
                            drawLine(
                                color = Color(0xFFD97706).copy(alpha = 0.35f),
                                start = Offset(third, 0f),
                                end = Offset(third, size.height),
                                strokeWidth = 4f,
                                pathEffect = dashEffect
                            )
                            drawLine(
                                color = Color(0xFFD97706).copy(alpha = 0.35f),
                                start = Offset(third * 2, 0f),
                                end = Offset(third * 2, size.height),
                                strokeWidth = 4f,
                                pathEffect = dashEffect
                            )
                        }

                        // Ítems cayendo con tarjeta y etiqueta
                        state.items.forEach { item ->
                            val isObstacle = item.type.isObstacle
                            val cardColor = when {
                                item.type.grantsShield -> Color(0xFF0284C7)
                                isObstacle -> Color(0xFFE11D48)
                                else -> Color(0xFF059669)
                            }
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = laneWidth * item.lane,
                                        y = maxHeight * item.y
                                    )
                                    .width(laneWidth)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cardColor,
                                    border = BorderStroke(
                                        1.5.dp,
                                        Color.White
                                    ),
                                    shadowElevation = 4.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(item.type.icon, fontSize = 26.sp)
                                        Text(
                                            text = item.type.label,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        // Jugador (Orador en Escena)
                        val animatedPlayerX by animateDpAsState(
                            targetValue = laneWidth * state.playerLane,
                            label = "player_x"
                        )
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = animatedPlayerX,
                                    y = maxHeight * 0.80f
                                )
                                .width(laneWidth),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.hasShield) Color(0xFF0284C7)
                                            else Color(0xFFD97706)
                                        )
                                        .border(
                                            width = 3.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("🎤", fontSize = 30.sp)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFD97706))
                                ) {
                                    Text(
                                        text = if (state.hasShield) "ORADOR BLINDADO" else "ORADOR",
                                        color = Color(0xFF1E293B),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Controles Inferiores Táctiles Luminosos
                    Surface(
                        color = Color.White,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.moveLeft() },
                                enabled = state.playerLane > 0 && !state.isPaused,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFFEF3C7),
                                    contentColor = Color(0xFFB45309)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Izquierda")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Izquierda", fontWeight = FontWeight.ExtraBold)
                            }

                            FilledTonalButton(
                                onClick = { viewModel.moveRight() },
                                enabled = state.playerLane < 2 && !state.isPaused,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFFEF3C7),
                                    contentColor = Color(0xFFB45309)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Text("Derecha", fontWeight = FontWeight.ExtraBold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Derecha")
                            }
                        }
                    }
                }

                // Modal de Fin de Juego Luminoso
                if (state.isGameOver) {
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
                            border = BorderStroke(2.dp, Color(0xFFF59E0B)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("🏆", fontSize = 48.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "¡Fin del Recorrido Escénico!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1E293B),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Puntuación: ${state.score} pts",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFD97706)
                                )
                                Text(
                                    text = "Récord de la sesión: ${state.highScore} pts • Nivel ${state.level}",
                                    fontSize = 13.sp,
                                    color = Color(0xFF64748B)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Surface(
                                    color = Color(0xFFFFFBEB),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "💡 Consejo AISO: Cuando sientas que una muletilla («eh», «este») se acerca, reemplázala por una Pausa de Impacto de 2 segundos y respira con el diafragma.",
                                        color = Color(0xFF334155),
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(
                                    onClick = { viewModel.startGame() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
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
}
