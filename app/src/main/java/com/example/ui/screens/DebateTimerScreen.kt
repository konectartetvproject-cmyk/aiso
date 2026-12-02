package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebateTimerScreen(
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Reloj Dual de Debate",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color(0xFFFF9F0A)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        AppleDebateTimerView(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        )
    }
}

@Composable
fun AppleDebateTimerView(
    modifier: Modifier = Modifier
) {
    var presetMinutes by remember { mutableIntStateOf(3) }
    val totalInitialMillis = presetMinutes * 60 * 1000L

    var teamAMillis by remember { mutableLongStateOf(totalInitialMillis) }
    var teamBMillis by remember { mutableLongStateOf(totalInitialMillis) }
    var activeTeam by remember { mutableIntStateOf(0) } // 0 = Pausado, 1 = Equipo A, 2 = Equipo B

    LaunchedEffect(activeTeam) {
        if (activeTeam != 0) {
            var lastTick = System.currentTimeMillis()
            while (activeTeam != 0) {
                delay(40L)
                val now = System.currentTimeMillis()
                val delta = now - lastTick
                lastTick = now
                if (activeTeam == 1) {
                    teamAMillis = (teamAMillis - delta).coerceAtLeast(0L)
                    if (teamAMillis == 0L) activeTeam = 0
                } else if (activeTeam == 2) {
                    teamBMillis = (teamBMillis - delta).coerceAtLeast(0L)
                    if (teamBMillis == 0L) activeTeam = 0
                }
            }
        }
    }

    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Selector de tiempo por turno estilo iOS Segmented Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf(1, 2, 3, 5, 10).forEach { mins ->
                val isSelected = presetMinutes == mins
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) Color(0xFFFF9F0A) else Color(0xFF1C1C1E),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) Color(0xFFFF9F0A) else Color(0xFF2C2C2E)
                    ),
                    modifier = Modifier.clickable(enabled = activeTeam == 0) {
                        presetMinutes = mins
                        val newMillis = mins * 60 * 1000L
                        teamAMillis = newMillis
                        teamBMillis = newMillis
                    }
                ) {
                    Text(
                        text = "$mins min",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.Black else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Panel Equipo B (Naranja Apple #FF9F0A)
        AppleDebateTeamChronoCard(
            teamName = "EQUIPO B • CONTRAPARTE",
            remainingMillis = teamBMillis,
            totalMillis = totalInitialMillis,
            isActive = activeTeam == 2,
            accentColor = Color(0xFFFF9F0A),
            onClick = { activeTeam = if (activeTeam == 2) 0 else 2 },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Barra Central de Control Estilo Apple iOS Clock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppleDoubleRingButton(
                label = "Reiniciar",
                fillColor = Color(0xFF2C2C2E),
                textColor = Color.White,
                size = 68.dp,
                onClick = {
                    activeTeam = 0
                    val resetVal = presetMinutes * 60 * 1000L
                    teamAMillis = resetVal
                    teamBMillis = resetVal
                }
            )

            // Botón central para alternar la palabra al instante
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF1C1C1E),
                border = BorderStroke(1.2.dp, Color(0xFF3A3A3C)),
                modifier = Modifier.clickable {
                    activeTeam = when (activeTeam) {
                        1 -> 2
                        2 -> 1
                        else -> 1
                    }
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Cambiar Turno",
                        tint = Color(0xFFFF9F0A),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Cambiar Turno",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            AppleDoubleRingButton(
                label = if (activeTeam != 0) "Pausar" else "Iniciar",
                fillColor = if (activeTeam != 0) Color(0xFF340E0B) else Color(0xFF0A2A12),
                textColor = if (activeTeam != 0) Color(0xFFFF453A) else Color(0xFF30D158),
                size = 68.dp,
                onClick = {
                    activeTeam = if (activeTeam != 0) 0 else 1
                }
            )
        }

        // Panel Equipo A (Azul Apple #0A84FF)
        AppleDebateTeamChronoCard(
            teamName = "EQUIPO A • PROPOSICIÓN",
            remainingMillis = teamAMillis,
            totalMillis = totalInitialMillis,
            isActive = activeTeam == 1,
            accentColor = Color(0xFF0A84FF),
            onClick = { activeTeam = if (activeTeam == 1) 0 else 1 },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
private fun AppleDebateTeamChronoCard(
    teamName: String,
    remainingMillis: Long,
    totalMillis: Long,
    isActive: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (totalMillis > 0) (remainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(250),
        label = "debate_progress"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isActive) accentColor else Color(0xFF2C2C2E),
        animationSpec = tween(250),
        label = "debate_border"
    )
    val cardBgColor by animateColorAsState(
        targetValue = if (isActive) accentColor.copy(alpha = 0.14f) else Color(0xFF121214),
        animationSpec = tween(250),
        label = "debate_bg"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cardBgColor,
        border = BorderStroke(if (isActive) 2.dp else 1.dp, cardBorderColor),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isActive) accentColor else Color(0xFF636366))
                    )
                    Text(
                        text = teamName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) accentColor else Color(0xFF8E8E93),
                        letterSpacing = 0.7.sp
                    )
                }

                Text(
                    text = formatDebateAppleTime(remainingMillis),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White,
                    letterSpacing = (-1).sp
                )

                Text(
                    text = if (isActive) "🎙️ EN USO DE LA PALABRA (Toca para pausar)" else "Toca para activar el reloj de este equipo",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isActive) Color.White.copy(alpha = 0.9f) else Color(0xFF636366)
                )
            }

            // Mini Esfera Cronógrafo Apple a la derecha
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f - 6.dp.toPx()

                    for (i in 0 until 24) {
                        val angle = ((i * 15f - 90f) * PI / 180.0).toFloat()
                        val tickLen = if (i % 2 == 0) 5.dp.toPx() else 3.dp.toPx()
                        drawLine(
                            color = Color(0xFF3A3A3C),
                            start = Offset(cx + cos(angle) * (r - 8.dp.toPx() - tickLen), cy + sin(angle) * (r - 8.dp.toPx() - tickLen)),
                            end = Offset(cx + cos(angle) * (r - 8.dp.toPx()), cy + sin(angle) * (r - 8.dp.toPx())),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }

                    drawCircle(
                        color = Color(0xFF2C2C2E),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 5.5.dp.toPx())
                    )

                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Text(
                    text = "${(progress * 100).toInt()}%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = accentColor
                )
            }
        }
    }
}

private fun formatDebateAppleTime(millis: Long): String {
    val clamped = millis.coerceAtLeast(0L)
    val tenths = (clamped / 100L) % 10L
    val totalSeconds = clamped / 1000L
    val seconds = totalSeconds % 60L
    val minutes = totalSeconds / 60L
    return String.format(Locale.US, "%02d:%02d,%d", minutes, seconds, tenths)
}
