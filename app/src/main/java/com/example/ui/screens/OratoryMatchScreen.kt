package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.MatchItemType
import com.example.viewmodel.OratoryMatchViewModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OratoryMatchScreen(
    onBack: () -> Unit,
    viewModel: OratoryMatchViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    BackHandler { onBack() }
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    var aiCustomTip by remember { mutableStateOf<String?>(null) }
    var isGeneratingTip by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!state.isPlaying && !state.isGameOver) {
            viewModel.startGame(1)
        }
    }

    fun generateAiOratoryPrinciple() {
        if (isGeneratingTip) return
        isGeneratingTip = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val resp = model.generateContent(
                    "Dame un principio poderoso de 1 frase (máximo 20 palabras) sobre la Trinidad de la Influencia (Inteligencia Intrapersonal, Interpersonal o Emocional) del libro Los secretos del orador exitoso."
                ).text?.trim().orEmpty()
                if (resp.isNotBlank()) {
                    aiCustomTip = resp
                }
            } catch (_: Exception) {
                aiCustomTip = "La Trinidad de la Influencia une tu dominio interior, tu empatía con la audiencia y tu regulación emocional."
            } finally {
                isGeneratingTip = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Oratory Match",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Nivel ${state.level} • Conecta Conceptos en Cascada",
                            fontSize = 11.sp,
                            color = Color(0xFFEA580C)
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
                        onClick = { generateAiOratoryPrinciple() },
                        enabled = !isGeneratingTip
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Principio IA", tint = Color(0xFF7C3AED))
                    }
                    IconButton(onClick = { viewModel.showHint() }) {
                        Icon(Icons.Default.Lightbulb, contentDescription = "Pista", tint = Color(0xFFD97706))
                    }
                    IconButton(
                        onClick = { viewModel.shuffleBoard() },
                        enabled = state.shufflesLeft > 0
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Mezclar", tint = Color(0xFF0284C7))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFFFF7ED)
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
                            Color(0xFFFFF7ED),
                            Color(0xFFFFEDD5),
                            Color(0xFFFEF3C7)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // HUD de Puntuación, Meta y Movimientos Luminoso
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.5.dp, Color(0xFFFED7AA)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("PUNTUACIÓN / META", color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${state.score} / ${state.targetScore}",
                                    color = Color(0xFF1E293B),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (state.lastCombo > 1) {
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                ) {
                                    Text(
                                        text = "🔥 Combo Cascada x${state.lastCombo}",
                                        color = Color(0xFFB45309),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("MOVIMIENTOS", color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${state.moves}",
                                    color = if (state.moves <= 5) Color(0xFFE11D48) else Color(0xFFEA580C),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = (state.score.toFloat() / state.targetScore.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFEA580C),
                            trackColor = Color(0xFFFFEDD5)
                        )
                    }
                }

                // Tablero 6x6 Responsivo sobre Superficie Marfil Luminosa
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(2.dp, Color(0xFFFDBA74)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.grid.forEachIndexed { r, row ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEachIndexed { c, item ->
                                    val isSelected = state.selectedItem?.first == r && state.selectedItem?.second == c
                                    val isHint = state.hintCells.contains(Pair(r, c))
                                    val scale by animateFloatAsState(
                                        targetValue = if (isSelected || isHint) 1.08f else 1f,
                                        label = "tile_scale"
                                    )
                                    val tileColor = if (item.type == MatchItemType.EMPTY) {
                                        Color.Transparent
                                    } else {
                                        Color(item.type.color)
                                    }
                                    val borderColor by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> Color(0xFF1E293B)
                                            isHint -> Color(0xFFD97706)
                                            else -> tileColor.copy(alpha = 0.85f)
                                        },
                                        label = "tile_border"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .scale(scale)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (item.type == MatchItemType.EMPTY) Color(0xFFFFF7ED)
                                                else tileColor.copy(alpha = if (isSelected) 1f else 0.88f)
                                            )
                                            .border(
                                                width = if (isSelected || isHint) 2.5.dp else 1.dp,
                                                color = borderColor,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(enabled = item.type != MatchItemType.EMPTY) {
                                                viewModel.selectItem(r, c)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (item.type != MatchItemType.EMPTY) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(item.type.icon, fontSize = 22.sp)
                                                Text(
                                                    text = item.type.label,
                                                    color = Color.White,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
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
                }

                // Tarjeta Pedagógica del Principio Desbloqueado + Botones de Ayuda
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Color(0xFFFDBA74)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFEA580C),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (aiCustomTip != null) "✨ Sabiduría AISO Generada con IA" else state.activeTipTitle,
                                    color = Color(0xFFEA580C),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = aiCustomTip ?: state.activeTipBody,
                                    color = Color(0xFF334155),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.showHint() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(0xFFD97706)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFFB45309)
                            ),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver Pista", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = { viewModel.shuffleBoard() },
                            enabled = state.shufflesLeft > 0,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0284C7)
                            ),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mezclar (${state.shufflesLeft})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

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
                        border = BorderStroke(
                            2.dp,
                            if (state.isLevelWon) Color(0xFF10B981) else Color(0xFFEA580C)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(if (state.isLevelWon) "🏆" else "⏳", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (state.isLevelWon) "¡Nivel ${state.level} Superado!" else "¡Sin Movimientos!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Puntuación: ${state.score} / ${state.targetScore}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEA580C)
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    if (state.isLevelWon) viewModel.nextLevel() else viewModel.startGame(1)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isLevelWon) Color(0xFF059669) else Color(0xFFEA580C)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (state.isLevelWon) "Siguiente Nivel (${state.level + 1})" else "Jugar de Nuevo",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
