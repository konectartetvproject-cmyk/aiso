package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.BodyDimension
import com.example.viewmodel.BodyLanguageViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyLanguageScreen(
    onBack: () -> Unit,
    viewModel: BodyLanguageViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsState()

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Motor TextToSpeech en español para que el Coach IA hable mientras el usuario practica a distancia
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                isTtsReady = true
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakCoachMessage(text: String) {
        val engine = tts ?: return
        if (!isTtsReady || !state.voiceCoachEnabled) return
        val clean = text.replace("*", "").replace("#", "")
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "body_coach_${System.currentTimeMillis()}")
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasCameraPermission = isGranted
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Radar IA Automático cada 7 segundos cuando está activo
    LaunchedEffect(state.autoRadarEnabled, hasCameraPermission) {
        if (!state.autoRadarEnabled || !hasCameraPermission) return@LaunchedEffect
        while (isActive && state.autoRadarEnabled) {
            if (!state.isAnalyzing) {
                val bmp = previewViewRef?.bitmap
                if (bmp != null) {
                    viewModel.analyzeCameraBitmap(bmp) { spoken ->
                        speakCoachMessage(spoken)
                    }
                }
            }
            delay(7500L)
        }
    }

    BackHandler {
        tts?.stop()
        onBack()
    }

    Scaffold(
        containerColor = Color(0xFF060B19),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Espejo Corporal 180° IA",
                                fontWeight = FontWeight.Black,
                                fontSize = 17.5.sp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF10B981).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color(0xFF34D399))
                            ) {
                                Text(
                                    text = "AISO IA VISION",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF34D399),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Diagnóstico biomecánico real con cámara e IA",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            tts?.stop()
                            onBack()
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Atrás",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    // Activar / Silenciar Voz del Coach
                    IconButton(
                        onClick = {
                            viewModel.toggleVoiceCoach()
                            if (state.voiceCoachEnabled) tts?.stop()
                        }
                    ) {
                        Icon(
                            imageVector = if (state.voiceCoachEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = "Voz del Coach IA",
                            tint = if (state.voiceCoachEnabled) Color(0xFFFDE047) else Color(0xFF64748B)
                        )
                    }
                    // Mostrar / Ocultar Guías Biomecánicas HUD
                    IconButton(onClick = viewModel::toggleGuides) {
                        Icon(
                            imageVector = if (state.showGuides) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = "Guías Biomecánicas",
                            tint = if (state.showGuides) Color(0xFF38BDF8) else Color(0xFF64748B)
                        )
                    }
                    // Cambiar cámara frontal/trasera
                    IconButton(onClick = viewModel::toggleCamera) {
                        Icon(
                            imageVector = Icons.Default.FlipCameraAndroid,
                            contentDescription = "Cambiar Cámara",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF060B19),
                    titleContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        if (hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF060B19), Color(0xFF0B132B), Color(0xFF060B19))
                        )
                    )
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. SELECTOR DE DIMENSIÓN BIOMECÁNICA A EVALUAR CON IA
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BodyDimension.entries) { dimension ->
                        val isSelected = state.activeDimension == dimension
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color(0xFF111C35),
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.clickable { viewModel.setDimension(dimension) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = dimension.iconLabel, fontSize = 13.sp)
                                Text(
                                    text = dimension.title,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) Color.White else Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }

                // 2. VISOR DE CÁMARA EN VIVO + HUD BIOMECÁNICO INTELIGENTE
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .border(
                            width = 1.6.dp,
                            brush = Brush.horizontalGradient(
                                when {
                                    state.isAnalyzing -> listOf(Color(0xFFFDE047), Color(0xFF38BDF8))
                                    !state.personDetected && state.framesAnalyzed > 0 -> listOf(Color(0xFFF43F5E), Color(0xFFFB7185))
                                    state.overallScore >= 80 -> listOf(Color(0xFF10B981), Color(0xFF38BDF8))
                                    else -> listOf(Color(0xFF38BDF8), Color(0xFF6366F1))
                                }
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    key(state.isFrontCamera) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    previewViewRef = this
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            update = { previewView ->
                                previewViewRef = previewView
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val selector = if (state.isFrontCamera) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
                                    } catch (e: Exception) {
                                        Log.e("BodyLanguageCamera", "Error binding camera", e)
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            }
                        )
                    }

                    // Guías Biomecánicas HUD (Columna de Oro, Zona de Mirada 180° y Plexo Solar)
                    if (state.showGuides) {
                        val postureZoneColor = when {
                            !state.personDetected && state.framesAnalyzed > 0 -> Color(0xFFF43F5E)
                            state.postureScore >= 80 -> Color(0xFF34D399)
                            state.postureScore >= 60 -> Color(0xFFFDE047)
                            else -> Color(0xFF38BDF8)
                        }
                        val handsZoneColor = when {
                            !state.personDetected && state.framesAnalyzed > 0 -> Color(0xFFF43F5E)
                            state.handsScore >= 80 -> Color(0xFF34D399)
                            state.handsScore >= 60 -> Color(0xFFFDE047)
                            else -> Color(0xFF38BDF8)
                        }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)

                            // Eje Central Vertical "Columna de Oro"
                            drawLine(
                                color = postureZoneColor.copy(alpha = 0.55f),
                                start = Offset(w / 2f, h * 0.04f),
                                end = Offset(w / 2f, h * 0.96f),
                                strokeWidth = 2.5f,
                                pathEffect = dashEffect
                            )

                            // Eje Horizontal de Nivel de Hombros
                            drawLine(
                                color = postureZoneColor.copy(alpha = 0.45f),
                                start = Offset(w * 0.16f, h * 0.38f),
                                end = Offset(w * 0.84f, h * 0.38f),
                                strokeWidth = 2f,
                                pathEffect = dashEffect
                            )

                            // Óvalo Superior: Cabeza y Mirada al Lente 180°
                            drawOval(
                                color = Color(0xFFFDE047).copy(alpha = 0.65f),
                                topLeft = Offset(w * 0.31f, h * 0.06f),
                                size = Size(w * 0.38f, h * 0.28f),
                                style = Stroke(width = 2.8f, pathEffect = dashEffect)
                            )

                            // Marco Inferior: Zona de Influencia (Plexo Solar / Manos)
                            drawRoundRect(
                                color = handsZoneColor.copy(alpha = 0.65f),
                                topLeft = Offset(w * 0.14f, h * 0.40f),
                                size = Size(w * 0.72f, h * 0.47f),
                                cornerRadius = CornerRadius(24f, 24f),
                                style = Stroke(width = 2.8f, pathEffect = dashEffect)
                            )
                        }
                    }

                    // Overlay Superior: Estado del Radar IA + Puntaje Global en Vivo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF060B19).copy(alpha = 0.82f),
                            border = BorderStroke(
                                1.dp,
                                if (state.isAnalyzing) Color(0xFFFDE047) else Color(0xFF34D399)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.isAnalyzing) Color(0xFFFDE047)
                                            else if (!state.personDetected && state.framesAnalyzed > 0) Color(0xFFF43F5E)
                                            else Color(0xFF34D399)
                                        )
                                )
                                Text(
                                    text = when {
                                        state.isAnalyzing -> "Analizando imagen real con AISO IA..."
                                        !state.personDetected && state.framesAnalyzed > 0 -> "Sin orador en encuadre"
                                        state.autoRadarEnabled -> "Radar IA Activo (cada 7s)"
                                        else -> "Visión IA Lista • ${state.activeDimension.title}"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }

                        if (state.framesAnalyzed > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF060B19).copy(alpha = 0.85f),
                                border = BorderStroke(
                                    1.dp,
                                    if (state.personDetected) Color(0xFF38BDF8) else Color(0xFFF43F5E)
                                )
                            ) {
                                Text(
                                    text = if (state.personDetected) "Dominio: ${state.overallScore}%" else "0%",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (state.personDetected) Color(0xFF38BDF8) else Color(0xFFF87171),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Overlay Inferior dentro de la cámara: Botón Escanear Ahora + Toggle Radar Automático
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xFF060B19).copy(alpha = 0.92f))
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val bmp = previewViewRef?.bitmap
                                if (bmp != null) {
                                    viewModel.analyzeCameraBitmap(bmp) { spoken ->
                                        speakCoachMessage(spoken)
                                    }
                                } else {
                                    Toast.makeText(context, "Esperando cuadro de cámara...", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !state.isAnalyzing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color(0xFF042F2E)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("btn_scan_body_ai")
                        ) {
                            if (state.isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color(0xFF042F2E),
                                    strokeWidth = 2.2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Escaneando Postura...", fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            } else {
                                Icon(Icons.Default.CameraEnhance, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Escanear Postura con IA", fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            }
                        }

                        // Botón Radar Continuo cada 7s
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (state.autoRadarEnabled) Color(0xFFF59E0B) else Color(0xFF111C35),
                            border = BorderStroke(
                                1.dp,
                                if (state.autoRadarEnabled) Color(0xFFFDE047) else Color.White.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .height(46.dp)
                                .clickable {
                                    viewModel.toggleAutoRadar()
                                    val msg = if (!state.autoRadarEnabled) {
                                        "🔄 Radar IA activado: escaneo automático cada 7 segundos"
                                    } else {
                                        "⏸️ Radar IA automático pausado"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.autoRadarEnabled) Icons.Default.Radar else Icons.Default.Sync,
                                    contentDescription = "Radar Automático",
                                    tint = if (state.autoRadarEnabled) Color(0xFF060B19) else Color(0xFFFDE047),
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (state.autoRadarEnabled) "Auto ON" else "Auto 7s",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (state.autoRadarEnabled) Color(0xFF060B19) else Color(0xFFFDE047)
                                )
                            }
                        }
                    }
                }

                // Mensaje de error si ocurre algún problema de red o timeout
                state.error?.let { errMsg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF7F1D1D).copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color(0xFFF87171)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFF87171))
                            Text(text = errMsg, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // 3. QUÉ VE LA CÁMARA IA EN TIEMPO REAL (OBSERVACIÓN VISUAL REALISTA)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(
                        1.2.dp,
                        if (!state.personDetected && state.framesAnalyzed > 0) Color(0xFFF43F5E)
                        else Color(0xFF38BDF8).copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "LO QUE AISO IA OBSERVA EN TU CÁMARA",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                            if (state.framesAnalyzed > 0) {
                                Text(
                                    text = "Escaneo #${state.framesAnalyzed}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Text(
                            text = state.whatAiSees,
                            fontSize = 13.sp,
                            color = Color.White,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // 4. TELEMETRÍA BIOMECÁNICA DE 4 EJES (BASADA EN LA CAPTURA REAL)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📊 TELEMETRÍA BIOMECÁNICA REAL",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                color = Color(0xFFFDE047)
                            )
                            Text(
                                text = if (state.framesAnalyzed == 0) "Pendiente de escaneo" else "Promedio: ${state.overallScore}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF34D399)
                            )
                        }

                        MetricProgressBar(
                            label = "📏 Columna de Oro (Cabeza, Cuello y Hombros)",
                            score = state.postureScore,
                            color = Color(0xFF34D399)
                        )
                        MetricProgressBar(
                            label = "👀 Contacto Visual con el Lente (Abanico 180°)",
                            score = state.eyeContactScore,
                            color = Color(0xFF38BDF8)
                        )
                        MetricProgressBar(
                            label = "👐 Zona de Influencia (Manos en Plexo Solar)",
                            score = state.handsScore,
                            color = Color(0xFFF59E0B)
                        )
                        MetricProgressBar(
                            label = "✨ Expresión Facial, Serenidad y Carisma",
                            score = state.expressionScore,
                            color = Color(0xFFC084FC)
                        )
                    }
                }

                // 5. DIAGNÓSTICO DEL MENTOR + CORRECCIONES FÍSICAS INMEDIATAS Y FORTALEZAS
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(1.2.dp, Color(0xFFFDE047).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "COACHING ESCÉNICO AISO IA",
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE047),
                                    fontSize = 12.sp
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { speakCoachMessage("${state.feedback}. ${state.corrections.joinToString(". ")}") },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.RecordVoiceOver,
                                        contentDescription = "Escuchar diagnóstico",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val summary = buildString {
                                            appendLine("Espejo Corporal 180° AISO IA:")
                                            appendLine("Observación: ${state.whatAiSees}")
                                            appendLine("Diagnóstico: ${state.feedback}")
                                            if (state.corrections.isNotEmpty()) {
                                                appendLine("Ajustes: ${state.corrections.joinToString(" | ")}")
                                            }
                                        }
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Diagnóstico Corporal IA", summary))
                                        Toast.makeText(context, "✅ Diagnóstico copiado", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Copiar",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = state.feedback,
                            fontSize = 13.5.sp,
                            color = Color.White,
                            lineHeight = 20.sp
                        )

                        if (state.corrections.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF78350F).copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "🎯 AJUSTES FÍSICOS INMEDIATOS:",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFDE047)
                                    )
                                    state.corrections.forEach { correction ->
                                        Text(
                                            text = "• $correction",
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            lineHeight = 17.sp
                                        )
                                    }
                                }
                            }
                        }

                        if (state.strengths.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF064E3B).copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "✅ FORTALEZAS DETECTADAS EN CÁMARA:",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF34D399)
                                    )
                                    state.strengths.forEach { strength ->
                                        Text(
                                            text = "• $strength",
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            lineHeight = 17.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Reto / Ejercicio activo de 15 segundos
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1E1B4B).copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = Color(0xFFC4B5FD),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "EJERCICIO PRÁCTICO EN ESCENA (15s)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFC4B5FD)
                                    )
                                    Text(
                                        text = state.activeDrill,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. HISTORIAL DE ESCANEOS BIOMECÁNICOS DE LA SESIÓN
                AnimatedVisibility(visible = state.history.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF111C35),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🕒 EVOLUCIÓN DE TU POSTURA EN ESTA SESIÓN (${state.history.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF38BDF8)
                            )
                            state.history.take(4).forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF0A1128),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = item.dimensionTitle,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFFDE047)
                                            )
                                            Text(
                                                text = "${item.overallScore}%",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (item.overallScore >= 75) Color(0xFF34D399) else Color(0xFFFB7185)
                                            )
                                        }
                                        Text(
                                            text = item.whatAiSaw,
                                            fontSize = 11.sp,
                                            color = Color(0xFFCBD5E1),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.VideocamOff,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = Color(0xFFF87171)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Acceso a Cámara Necesario",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "El Espejo Corporal 180° utiliza visión artificial AISO IA para evaluar tu postura real, contacto visual con el lente y gestos en la Zona de Influencia.",
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            color = Color(0xFFCBD5E1)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color(0xFF042F2E))
                        ) {
                            Text("Activar Cámara", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricProgressBar(
    label: String,
    score: Int,
    color: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                color = Color(0xFFCBD5E1),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$score%",
                fontSize = 12.sp,
                color = color,
                fontWeight = FontWeight.Black
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = Color(0xFF0A1128)
        )
    }
}

fun android.graphics.Bitmap.rotate(degrees: Float): android.graphics.Bitmap {
    if (degrees == 0f) return this
    val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
    return android.graphics.Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

