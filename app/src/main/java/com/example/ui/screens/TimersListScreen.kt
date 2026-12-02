package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimersListScreen(
    onNavigateToSpeechTimer: () -> Unit,
    onNavigateToNormalTimer: () -> Unit,
    onNavigateToDebateTimer: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    // 0 = Cronógrafo Apple (por defecto al abrir), 1 = Temporizador Discurso, 2 = Reloj Debate, 3 = Catálogo Modos
    var activeClockTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Volver",
                                    tint = Color(0xFFFF9F0A)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Reloj & Cronógrafo",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = (-0.4).sp
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFFF9F0A).copy(alpha = 0.18f),
                                    border = BorderStroke(0.8.dp, Color(0xFFFF9F0A))
                                ) {
                                    Text(
                                        text = "CHRONO PRO",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFF9F0A),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Precisión de centésimas • Semáforo de Oratoria • Debate",
                                fontSize = 11.sp,
                                color = Color(0xFF8E8E93)
                            )
                        }
                    }

                    // Botón para expandir el modo actual a pantalla completa dedicada
                    if (activeClockTab in 0..2) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF1C1C1E),
                            border = BorderStroke(1.dp, Color(0xFF2C2C2E)),
                            modifier = Modifier.clickable {
                                when (activeClockTab) {
                                    0 -> onNavigateToNormalTimer()
                                    1 -> onNavigateToSpeechTimer()
                                    2 -> onNavigateToDebateTimer()
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInFull,
                                    contentDescription = "Expandir",
                                    tint = Color(0xFFFF9F0A),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Expandir",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFF9F0A)
                                )
                            }
                        }
                    }
                }

                // Segmented Control estilo Apple iOS Clock
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = Color(0xFF1C1C1E),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(2.5.dp)) {
                        val tabs = listOf(
                            "Cronómetro",
                            "Discurso",
                            "Debate",
                            "Modos"
                        )
                        tabs.forEachIndexed { index, label ->
                            val selected = activeClockTab == index
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) Color(0xFF3A3A3C) else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeClockTab = index }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color(0xFFFF9F0A) else Color(0xFF8E8E93),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(paddingValues)
        ) {
            when (activeClockTab) {
                0 -> {
                    AppleStopwatchView(modifier = Modifier.fillMaxSize())
                }
                1 -> {
                    AppleSpeechTimerView(modifier = Modifier.fillMaxSize())
                }
                2 -> {
                    AppleDebateTimerView(modifier = Modifier.fillMaxSize())
                }
                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Text(
                                text = " INSTRUMENTOS DE PRECISIÓN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF8E8E93),
                                letterSpacing = 1.sp
                            )
                        }

                        item {
                            TimerOptionCard(
                                title = "Cronógrafo Analógico & Digital",
                                description = "Esfera de 240 marcas con sub-dial de 30 minutos, aguja azul de vuelta y tabla con vuelta más rápida en verde y más lenta en rojo.",
                                badge = "00:00,00",
                                accentColor = Color(0xFFFF9F0A),
                                icon = Icons.Default.HourglassEmpty,
                                onClick = onNavigateToNormalTimer
                            )
                        }

                        item {
                            TimerOptionCard(
                                title = "Temporizador de Discurso",
                                description = "Anillo luminoso con semáforo de oratoria (Apertura en Verde, Desarrollo en Azul, Cierre en Naranja) y avisos en vivo.",
                                badge = "15:00",
                                accentColor = Color(0xFF30D158),
                                icon = Icons.Default.Timer,
                                onClick = onNavigateToSpeechTimer
                            )
                        }

                        item {
                            TimerOptionCard(
                                title = "Reloj Dual de Debate",
                                description = "Doble cronógrafo sincronizado para Equipo A (Azul) y Equipo B (Naranja) con cambio instantáneo de palabra.",
                                badge = "03:00 vs 03:00",
                                accentColor = Color(0xFF0A84FF),
                                icon = Icons.Default.Forum,
                                onClick = onNavigateToDebateTimer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimerOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    badge: String = "PRO",
    accentColor: Color = Color(0xFFFF9F0A)
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF1C1C1E),
        border = BorderStroke(1.dp, Color(0xFF2C2C2E)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mini carátula de reloj Apple
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f - 3.dp.toPx()

                    drawCircle(
                        color = Color.Black,
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.45f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    for (i in 0 until 12) {
                        val angle = ((i * 30f - 90f) * PI / 180.0).toFloat()
                        drawLine(
                            color = if (i % 3 == 0) Color.White else Color(0xFF636366),
                            start = Offset(cx + cos(angle) * (r - 6.dp.toPx()), cy + sin(angle) * (r - 6.dp.toPx())),
                            end = Offset(cx + cos(angle) * (r - 2.dp.toPx()), cy + sin(angle) * (r - 2.dp.toPx())),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badge,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = Color(0xFF8E8E93),
                    lineHeight = 16.sp
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = Color(0xFF636366),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
