package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.SpeechPhase
import com.example.viewmodel.SpeechTimerViewModel
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechTimerScreen(
    onBack: () -> Unit,
    viewModel: SpeechTimerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Temporizador de Discurso",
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
        AppleSpeechTimerView(
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        )
    }
}

@Composable
fun AppleSpeechTimerView(
    viewModel: SpeechTimerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    modifier: Modifier = Modifier
) {
    val totalTimeMinutes by viewModel.totalTimeMinutes.collectAsState()
    val remainingTimeSeconds by viewModel.remainingTimeSeconds.collectAsState()
    val isRunning by viewModel.isRunning.collectAsState()
    val currentPhase by viewModel.currentPhase.collectAsState()
    val currentHint by viewModel.currentHint.collectAsState()

    val totalSeconds = (totalTimeMinutes * 60).coerceAtLeast(1)
    val rawProgress = remainingTimeSeconds.toFloat() / totalSeconds.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "speech_ring_progress"
    )

    val phaseAccentColor by animateColorAsState(
        targetValue = when (currentPhase) {
            SpeechPhase.NOT_STARTED -> Color(0xFFFF9F0A) // Apple Orange
            SpeechPhase.INTRO -> Color(0xFF30D158)       // Apple Green (Semáforo Verde)
            SpeechPhase.DEVELOPMENT -> Color(0xFF0A84FF) // Apple Blue
            SpeechPhase.CONCLUSION -> Color(0xFFFF9F0A)  // Apple Amber/Orange (Semáforo Ámbar)
            SpeechPhase.FINISHED -> Color(0xFFFF453A)    // Apple Red (Semáforo Rojo)
        },
        animationSpec = tween(350),
        label = "phase_color"
    )

    val presets = remember { listOf(3, 5, 7, 10, 15, 20, 30) }

    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cápsula estilo Dynamic Island para avisos en tiempo real del discurso
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF1C1C1E),
                border = BorderStroke(1.dp, phaseAccentColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(phaseAccentColor)
                    )
                    Text(
                        text = currentHint ?: when (currentPhase) {
                            SpeechPhase.NOT_STARTED -> "Semáforo de Oratoria: Apertura • Desarrollo • Cierre"
                            SpeechPhase.INTRO -> "Fase 1: Captura la atención del auditorio (1er min)"
                            SpeechPhase.DEVELOPMENT -> "Fase 2: Desarrolla tus argumentos con pausas y ritmo"
                            SpeechPhase.CONCLUSION -> "Fase 3: Último minuto • Cierra con llamado a la acción"
                            SpeechPhase.FINISHED -> "¡Tiempo completado! Concluye tu intervención"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Anillo Circular de Temporizador estilo Apple iOS / watchOS
        Box(
            modifier = Modifier.size(286.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringRadius = size.minDimension / 2f - 16.dp.toPx()
                val strokeWidth = 10.dp.toPx()

                // 60 Marcas finas interiores tipo bisel Apple Watch
                val tickOuter = ringRadius - 14.dp.toPx()
                for (i in 0 until 60) {
                    val angleRad = ((i * 6f - 90f) * PI / 180.0).toFloat()
                    val isMajor = i % 5 == 0
                    val len = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                    drawLine(
                        color = if (isMajor) Color(0xFF48484A) else Color(0xFF2C2C2E),
                        start = Offset(
                            cx + cos(angleRad) * (tickOuter - len),
                            cy + sin(angleRad) * (tickOuter - len)
                        ),
                        end = Offset(
                            cx + cos(angleRad) * tickOuter,
                            cy + sin(angleRad) * tickOuter
                        ),
                        strokeWidth = if (isMajor) 1.6.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Pista base oscura del anillo (#1C1C1E)
                drawCircle(
                    color = Color(0xFF1C1C1E),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeWidth)
                )

                // Arco luminoso de progreso Apple
                val sweepAngle = 360f * animatedProgress
                drawArc(
                    color = phaseAccentColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(cx - ringRadius, cy - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Punto luminoso en la punta del arco
                val tipAngleRad = ((-90f + sweepAngle) * PI / 180.0).toFloat()
                val tipX = cx + cos(tipAngleRad) * ringRadius
                val tipY = cy + sin(tipAngleRad) * ringRadius
                drawCircle(
                    color = Color.White,
                    radius = 3.8.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = Color(0xFF8E8E93),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$totalTimeMinutes MIN TOTALES",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF8E8E93),
                        letterSpacing = 0.8.sp
                    )
                }

                val minutes = remainingTimeSeconds / 60
                val seconds = remainingTimeSeconds % 60
                Text(
                    text = String.format(Locale.US, "%02d:%02d", minutes, seconds),
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White,
                    letterSpacing = (-1.5).sp
                )

                val phaseBadgeText = when (currentPhase) {
                    SpeechPhase.NOT_STARTED -> "LISTO PARA INICIAR"
                    SpeechPhase.INTRO -> "🟢 APERTURA (1 MIN)"
                    SpeechPhase.DEVELOPMENT -> "🔵 DESARROLLO CENTRAL"
                    SpeechPhase.CONCLUSION -> "🟠 CIERRE (ÚLTIMO MIN)"
                    SpeechPhase.FINISHED -> "🔴 TIEMPO TERMINADO"
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = phaseAccentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = phaseBadgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = phaseAccentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selector rápido de minutos estilo píldoras Apple Watch + Slider fino
        AnimatedVisibility(visible = currentPhase == SpeechPhase.NOT_STARTED && !isRunning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(presets) { mins ->
                        val isSelected = totalTimeMinutes == mins
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) Color(0xFFFF9F0A) else Color(0xFF1C1C1E),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFFFF9F0A) else Color(0xFF2C2C2E)
                            ),
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { viewModel.setTotalTime(mins) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${mins}m",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.Black else Color.White
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = "3m",
                        fontSize = 11.sp,
                        color = Color(0xFF8E8E93),
                        fontFamily = FontFamily.Monospace
                    )
                    Slider(
                        value = totalTimeMinutes.toFloat(),
                        onValueChange = { viewModel.setTotalTime(it.toInt()) },
                        valueRange = 3f..30f,
                        steps = 26,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFFF9F0A),
                            activeTrackColor = Color(0xFFFF9F0A),
                            inactiveTrackColor = Color(0xFF2C2C2E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = "30m",
                        fontSize = 11.sp,
                        color = Color(0xFF8E8E93),
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Botones Circulares Doble Anillo de Apple iOS (Cancelar / Iniciar-Pausar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canCancel = isRunning || currentPhase != SpeechPhase.NOT_STARTED
            AppleDoubleRingButton(
                label = "Cancelar",
                fillColor = if (canCancel) Color(0xFF2C2C2E) else Color(0xFF141416),
                textColor = if (canCancel) Color.White else Color(0xFF545458),
                enabled = canCancel,
                onClick = { viewModel.resetTimer() }
            )

            // Leyenda central de fases
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "1m Intro • Desarrollo • 1m Cierre",
                    fontSize = 11.sp,
                    color = Color(0xFF8E8E93)
                )
            }

            AppleDoubleRingButton(
                label = when {
                    isRunning -> "Pausar"
                    currentPhase != SpeechPhase.NOT_STARTED && remainingTimeSeconds > 0 -> "Reanudar"
                    else -> "Iniciar"
                },
                fillColor = if (isRunning) Color(0xFF332104) else Color(0xFF0A2A12),
                textColor = if (isRunning) Color(0xFFFF9F0A) else Color(0xFF30D158),
                enabled = true,
                onClick = { viewModel.toggleTimer() }
            )
        }
    }
}
