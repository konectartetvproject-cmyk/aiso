package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MidnightIndigo
import com.example.util.rememberInAppSpeechController
import com.example.viewmodel.HistoricalSpeechState
import com.example.viewmodel.HistoricalSpeechViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoricalSpeechDetailScreen(
    viewModel: HistoricalSpeechViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val speech by viewModel.currentSpeech.collectAsState()
    val state by viewModel.state.collectAsState()

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakModel(text: String, rate: Float = 0.95f) {
        tts?.setSpeechRate(rate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hs_detail_tts")
    }

    val speechController = rememberInAppSpeechController(
        language = "es-ES",
        continuous = true,
        onFinalized = { spokenText ->
            if (spokenText.isNotBlank()) {
                viewModel.analyzeReading(spokenText)
            }
        }
    )

    if (speech == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val currentSpeech = speech!!

    Scaffold(
        containerColor = Color(0xFF0B101E),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Cabina de Lectura Escénica",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            text = currentSpeech.author,
                            fontSize = 12.sp,
                            color = AmberGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        tts?.stop()
                        speechController.cancel()
                        onBack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F172A)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0B101E))
                    )
                )
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = AmberGold.copy(alpha = 0.18f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f))
            ) {
                Text(
                    text = currentSpeech.category.uppercase(),
                    color = AmberGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = currentSpeech.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = currentSpeech.context,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Botones para escuchar la entonación modelo antes de grabar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { speakModel(currentSpeech.excerpt, 0.96f) },
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escuchar Modelo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { speakModel(currentSpeech.excerpt, 0.78f) },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ritmo Pausado", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Guía de Dirección Escénica
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF151C2C),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "🎭 ${currentSpeech.rhetoricalTechnique}",
                        color = AmberGold,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentSpeech.stageDirection,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Manuscrito 100% visible durante la lectura escénica
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.55f)),
                border = BorderStroke(
                    width = if (speechController.isListening) 2.dp else 1.dp,
                    color = if (speechController.isListening) EmeraldSuccess else Color.White.copy(alpha = 0.22f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (speechController.isListening) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSuccess.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, EmeraldSuccess),
                            modifier = Modifier.padding(bottom = 14.dp)
                        ) {
                            Text(
                                text = "🎙️ EN AIRE: Declama proyectando desde el diafragma",
                                color = Color(0xFF6EE7B7),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = "«${currentSpeech.excerpt}»",
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Serif,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            when (val currentState = state) {
                is HistoricalSpeechState.Idle -> {
                    if (!speechController.isListening) {
                        Button(
                            onClick = {
                                tts?.stop()
                                speechController.start(resetText = true)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = MidnightIndigo
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Iniciar Lectura Escénica", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        }
                    } else {
                        Button(
                            onClick = { speechController.stopAndFinish() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Detener y Evaluar con IA", fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }

                        if (speechController.liveText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF151C2C),
                                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Transcripción en vivo:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberGold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = speechController.liveText,
                                        fontSize = 13.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                is HistoricalSpeechState.Analyzing -> {
                    CircularProgressIndicator(color = AmberGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "AISO IA está evaluando tu fuerza retórica y dicción...",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp
                    )
                }
                is HistoricalSpeechState.Feedback -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF151C2C)),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AmberGold)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Evaluación Escénica AISO IA",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = AmberGold
                                    )
                                }
                                IconButton(onClick = { speakModel(currentState.text, 0.98f) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Escuchar evaluación",
                                        tint = AmberGold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Se captó: «${currentState.transcription}»",
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                currentState.text,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.resetState() },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = MidnightIndigo),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Practicar Otra Toma", fontWeight = FontWeight.ExtraBold)
                    }
                }
                is HistoricalSpeechState.Error -> {
                    Text(currentState.message, color = Color(0xFFFCA5A5), textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { viewModel.resetState() },
                        border = BorderStroke(1.dp, AmberGold)
                    ) {
                        Text("Reintentar", color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
