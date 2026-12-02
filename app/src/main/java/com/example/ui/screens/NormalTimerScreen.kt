package com.example.ui.screens

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class AppleStopwatchLap(
    val number: Int,
    val lapMillis: Long,
    val totalMillis: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NormalTimerScreen(
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Cronómetro",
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
        AppleStopwatchView(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        )
    }
}

@Composable
fun AppleStopwatchView(
    modifier: Modifier = Modifier
) {
    var isRunning by remember { mutableStateOf(false) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var lastCompletedLapTotalMillis by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<AppleStopwatchLap>>(emptyList()) }
    var isAnalogView by remember { mutableStateOf(true) }

    LaunchedEffect(isRunning) {
        if (isRunning) {
            var lastTick = System.currentTimeMillis()
            while (isRunning) {
                delay(25L)
                val now = System.currentTimeMillis()
                elapsedMillis += (now - lastTick)
                lastTick = now
            }
        }
    }

    val currentLapMillis = (elapsedMillis - lastCompletedLapTotalMillis).coerceAtLeast(0L)

    // Determinar vuelta más rápida (verde Apple) y más lenta (rojo Apple) cuando hay >= 2 vueltas
    val fastestLapNumber = remember(laps) {
        if (laps.size >= 2) laps.minByOrNull { it.lapMillis }?.number else null
    }
    val slowestLapNumber = remember(laps) {
        if (laps.size >= 2) laps.maxByOrNull { it.lapMillis }?.number else null
    }

    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Selector de Carátula estilo iOS (Analógico / Digital)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF1C1C1E),
            modifier = Modifier
                .width(220.dp)
                .padding(top = 4.dp, bottom = 10.dp)
        ) {
            Row(modifier = Modifier.padding(2.dp)) {
                listOf(true to "Analógico", false to "Digital").forEach { (analogMode, label) ->
                    val selected = isAnalogView == analogMode
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) Color(0xFF3A3A3C) else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { isAnalogView = analogMode }
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else Color(0xFF8E8E93),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Carátula del Cronógrafo Apple (Analógica con sub-esfera o Digital Gigante)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isAnalogView) {
                AppleAnalogChronographDial(
                    totalMillis = elapsedMillis,
                    lapMillis = currentLapMillis,
                    hasLaps = laps.isNotEmpty(),
                    modifier = Modifier.size(286.dp)
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (laps.isNotEmpty() || elapsedMillis > 0L) {
                        Text(
                            text = "VUELTA ${laps.size + 1}  •  ${formatAppleChronoTime(currentLapMillis)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF0A84FF)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = formatAppleChronoTime(elapsedMillis),
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Light,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        letterSpacing = (-1.5).sp
                    )
                }
            }

            // Indicador de puntos de página estilo iOS abajo del reloj
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isAnalogView) Color.White else Color(0xFF3A3A3C))
                        .clickable { isAnalogView = true }
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (!isAnalogView) Color.White else Color(0xFF3A3A3C))
                        .clickable { isAnalogView = false }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Botones Circulares Doble Anillo icónicos de iOS (Vuelta/Reiniciar a la izquierda, Iniciar/Detener a la derecha)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canLapOrReset = isRunning || elapsedMillis > 0L
            AppleDoubleRingButton(
                label = if (isRunning) "Vuelta" else "Reiniciar",
                fillColor = if (canLapOrReset) Color(0xFF2C2C2E) else Color(0xFF141416),
                textColor = if (canLapOrReset) Color.White else Color(0xFF545458),
                enabled = canLapOrReset,
                onClick = {
                    if (isRunning) {
                        val lapDuration = elapsedMillis - lastCompletedLapTotalMillis
                        val nextNumber = laps.size + 1
                        laps = listOf(
                            AppleStopwatchLap(
                                number = nextNumber,
                                lapMillis = lapDuration,
                                totalMillis = elapsedMillis
                            )
                        ) + laps
                        lastCompletedLapTotalMillis = elapsedMillis
                    } else {
                        elapsedMillis = 0L
                        lastCompletedLapTotalMillis = 0L
                        laps = emptyList()
                    }
                }
            )

            // Lectura central compacta cuando está en modo analógico
            Text(
                text = "Vuelta ${laps.size + 1}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF8E8E93)
            )

            AppleDoubleRingButton(
                label = if (isRunning) "Detener" else "Iniciar",
                fillColor = if (isRunning) Color(0xFF340E0B) else Color(0xFF0A2A12),
                textColor = if (isRunning) Color(0xFFFF453A) else Color(0xFF30D158),
                enabled = true,
                onClick = { isRunning = !isRunning }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider(color = Color(0xFF2C2C2E), thickness = 0.8.dp)

        // Tabla de Vueltas en Vivo estilo Apple iOS Clock
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            // Fila de la vuelta actual en curso
            if (elapsedMillis > 0L) {
                item(key = "live_lap") {
                    AppleLapRow(
                        lapLabel = "Vuelta ${laps.size + 1}",
                        lapTimeText = formatAppleChronoTime(currentLapMillis),
                        totalTimeText = formatAppleChronoTime(elapsedMillis),
                        highlightColor = Color.White
                    )
                    HorizontalDivider(color = Color(0xFF1C1C1E), thickness = 0.8.dp)
                }
            }

            items(laps, key = { it.number }) { lap ->
                val rowColor = when (lap.number) {
                    fastestLapNumber -> Color(0xFF30D158) // Más rápida en verde Apple
                    slowestLapNumber -> Color(0xFFFF453A) // Más lenta en rojo Apple
                    else -> Color.White
                }
                val suffix = when (lap.number) {
                    fastestLapNumber -> "  • Rápida"
                    slowestLapNumber -> "  • Lenta"
                    else -> ""
                }
                AppleLapRow(
                    lapLabel = "Vuelta ${lap.number}$suffix",
                    lapTimeText = formatAppleChronoTime(lap.lapMillis),
                    totalTimeText = formatAppleChronoTime(lap.totalMillis),
                    highlightColor = rowColor
                )
                HorizontalDivider(color = Color(0xFF1C1C1E), thickness = 0.8.dp)
            }
        }
    }
}

@Composable
private fun AppleLapRow(
    lapLabel: String,
    lapTimeText: String,
    totalTimeText: String,
    highlightColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = lapLabel,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = highlightColor,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = totalTimeText,
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF8E8E93),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = lapTimeText,
            fontSize = 15.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = highlightColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

// ============================================================================
// CARÁTULA ANALÓGICA DE CRONÓGRAFO APPLE (240 MARCAS + SUB-DIAL 30 MIN + 2 AGUJAS)
// ============================================================================
@Composable
fun AppleAnalogChronographDial(
    totalMillis: Long,
    lapMillis: Long,
    hasLaps: Boolean,
    modifier: Modifier = Modifier
) {
    val formattedDigital = remember(totalMillis) { formatAppleChronoTime(totalMillis) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerRadius = size.minDimension / 2f - 6.dp.toPx()

            val numberPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.WHITE
                textSize = 15.sp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD
                )
            }

            val subNumberPaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.argb(210, 255, 255, 255)
                textSize = 9.5.sp.toPx()
                textAlign = Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD
                )
            }

            // 1. 240 Marcas perimetrales de precisión (cada 1/4 de segundo)
            val totalTicks = 240
            for (i in 0 until totalTicks) {
                val angleDeg = i * (360f / totalTicks) - 90f
                val angleRad = (angleDeg * PI / 180.0).toFloat()

                val isFiveSecond = i % 20 == 0
                val isOneSecond = i % 4 == 0

                val tickLength = when {
                    isFiveSecond -> 14.dp.toPx()
                    isOneSecond -> 10.dp.toPx()
                    else -> 5.dp.toPx()
                }
                val tickStroke = when {
                    isFiveSecond -> 2.3.dp.toPx()
                    isOneSecond -> 1.4.dp.toPx()
                    else -> 0.8.dp.toPx()
                }
                val tickColor = when {
                    isFiveSecond -> Color.White
                    isOneSecond -> Color(0xFFB0B0B8)
                    else -> Color(0xFF48484A)
                }

                val startR = outerRadius - tickLength
                val startX = cx + cos(angleRad) * startR
                val startY = cy + sin(angleRad) * startR
                val endX = cx + cos(angleRad) * outerRadius
                val endY = cy + sin(angleRad) * outerRadius

                drawLine(
                    color = tickColor,
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round
                )

                // Números 60, 05, 10, 15 ... 55
                if (isFiveSecond) {
                    val secNum = if (i == 0) 60 else i / 4
                    val labelRadius = outerRadius - 27.dp.toPx()
                    val tx = cx + cos(angleRad) * labelRadius
                    val ty = cy + sin(angleRad) * labelRadius + (numberPaint.textSize * 0.35f)
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(Locale.US, "%02d", secNum),
                        tx,
                        ty,
                        numberPaint
                    )
                }
            }

            // 2. Sub-esfera superior de 30 minutos estilo Apple Watch Chronograph
            val subCx = cx
            val subCy = cy - outerRadius * 0.37f
            val subRadius = outerRadius * 0.25f

            for (m in 0 until 30) {
                val mAngleDeg = m * (360f / 30f) - 90f
                val mAngleRad = (mAngleDeg * PI / 180.0).toFloat()
                val isFiveMin = m % 5 == 0
                val mLen = if (isFiveMin) 6.dp.toPx() else 3.5.dp.toPx()
                val sx = subCx + cos(mAngleRad) * (subRadius - mLen)
                val sy = subCy + sin(mAngleRad) * (subRadius - mLen)
                val ex = subCx + cos(mAngleRad) * subRadius
                val ey = subCy + sin(mAngleRad) * subRadius

                drawLine(
                    color = if (isFiveMin) Color.White else Color(0xFF636366),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isFiveMin) 1.5.dp.toPx() else 0.9.dp.toPx()
                )

                if (isFiveMin) {
                    val mNum = if (m == 0) 30 else m
                    val numR = subRadius - 13.dp.toPx()
                    val nx = subCx + cos(mAngleRad) * numR
                    val ny = subCy + sin(mAngleRad) * numR + (subNumberPaint.textSize * 0.35f)
                    drawContext.canvas.nativeCanvas.drawText(
                        mNum.toString(),
                        nx,
                        ny,
                        subNumberPaint
                    )
                }
            }

            // Aguja naranja de la sub-esfera de 30 minutos
            val elapsedMinutesFloat = (totalMillis / 60000f) % 30f
            val subHandAngleRad = ((elapsedMinutesFloat / 30f) * 360f - 90f) * (PI / 180.0).toFloat()
            drawLine(
                color = Color(0xFFFF9F0A),
                start = Offset(subCx, subCy),
                end = Offset(
                    subCx + cos(subHandAngleRad) * (subRadius - 5.dp.toPx()),
                    subCy + sin(subHandAngleRad) * (subRadius - 5.dp.toPx())
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFFFF9F0A),
                radius = 3.dp.toPx(),
                center = Offset(subCx, subCy)
            )

            // 3. Aguja Azul de Vuelta Actual (cuando hay vueltas registradas)
            if (hasLaps) {
                val lapSecondsFloat = (lapMillis % 60000L) / 1000f
                val lapAngleRad = ((lapSecondsFloat / 60f) * 360f - 90f) * (PI / 180.0).toFloat()
                val lapTailLength = 22.dp.toPx()
                drawLine(
                    color = Color(0xFF0A84FF),
                    start = Offset(
                        cx - cos(lapAngleRad) * lapTailLength,
                        cy - sin(lapAngleRad) * lapTailLength
                    ),
                    end = Offset(
                        cx + cos(lapAngleRad) * (outerRadius - 4.dp.toPx()),
                        cy + sin(lapAngleRad) * (outerRadius - 4.dp.toPx())
                    ),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 4. Aguja Principal Naranja Apple (#FF9F0A) con contrapeso
            val totalSecondsFloat = (totalMillis % 60000L) / 1000f
            val mainAngleRad = ((totalSecondsFloat / 60f) * 360f - 90f) * (PI / 180.0).toFloat()
            val tailLength = 26.dp.toPx()

            drawLine(
                color = Color(0xFFFF9F0A),
                start = Offset(
                    cx - cos(mainAngleRad) * tailLength,
                    cy - sin(mainAngleRad) * tailLength
                ),
                end = Offset(
                    cx + cos(mainAngleRad) * (outerRadius - 2.dp.toPx()),
                    cy + sin(mainAngleRad) * (outerRadius - 2.dp.toPx())
                ),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Perno central de relojería Apple (anillo naranja + centro negro)
            drawCircle(
                color = Color(0xFFFF9F0A),
                radius = 5.5.dp.toPx(),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.Black,
                radius = 2.2.dp.toPx(),
                center = Offset(cx, cy)
            )
        }

        // Lectura Digital Tabular integrada en el hemisferio inferior de la esfera
        Text(
            text = formattedDigital,
            fontSize = 23.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            color = Color.White,
            modifier = Modifier.offset(y = 52.dp)
        )
    }
}

// ============================================================================
// BOTÓN CIRCULAR DE DOBLE ANILLO CONCÉNTRICO ICÓNICO DE APPLE iOS CLOCK
// ============================================================================
@Composable
fun AppleDoubleRingButton(
    label: String,
    fillColor: Color,
    textColor: Color,
    enabled: Boolean = true,
    size: Dp = 80.dp,
    onClick: () -> Unit
) {
    val animatedFill by animateColorAsState(targetValue = fillColor, animationSpec = tween(180), label = "btn_fill")
    val animatedText by animateColorAsState(targetValue = textColor, animationSpec = tween(180), label = "btn_text")

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(width = 1.8.dp, color = animatedFill, shape = CircleShape)
            .padding(3.5.dp)
            .clip(CircleShape)
            .background(animatedFill)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = animatedText,
            textAlign = TextAlign.Center
        )
    }
}

fun formatAppleChronoTime(millis: Long): String {
    val totalCentiseconds = (millis.coerceAtLeast(0L)) / 10L
    val centiseconds = totalCentiseconds % 100L
    val totalSeconds = totalCentiseconds / 100L
    val seconds = totalSeconds % 60L
    val minutes = totalSeconds / 60L
    return String.format(Locale.US, "%02d:%02d,%02d", minutes, seconds, centiseconds)
}
