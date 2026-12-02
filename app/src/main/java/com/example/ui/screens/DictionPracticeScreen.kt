package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.viewmodel.DictionPracticeViewModel
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionPracticeScreen(
    onBack: () -> Unit,
    viewModel: DictionPracticeViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val transcription by viewModel.transcription.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val error by viewModel.error.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val feedback by viewModel.feedback.collectAsState()

    var streak by remember { mutableIntStateOf(0) }
    var isGeneratingAiPhrase by remember { mutableStateOf(false) }

    val practicePhrases = remember {
        mutableStateListOf(
            "Consonantes finales (-d, -r, -s)" to "La libertad de la ciudad depende de nuestra capacidad de decir la verdad con claridad, respeto y dignidad.",
            "Precisión léxica RAE" to "Hubo varias preguntas en la sala, y aunque estaban medio confundidos, aclaramos el propósito a partir de datos verificados.",
            "Articulación y Ritmo" to "El orador consciente comprende el concepto, comparte la historia y propone técnicas claras hablando desde el corazón.",
            "Ejercicio del Lápiz" to "Tres tristes tigres tragaban trigo en un trigal mientras estructuraban argumentos extraordinariamente persuasivos."
        )
    }

    fun generateAiDictionChallenge() {
        if (isGeneratingAiPhrase) return
        isGeneratingAiPhrase = true
        scope.launch {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-3.8-flash")
                val resp = model.generateContent(
                    "Escribe una sola frase desafiante de articulación y dicción en español (entre 16 y 24 palabras) rica en consonantes (r, tr, pr, d final, c, s) para entrenar vocalización profesional. Sin comillas."
                ).text?.trim().orEmpty()
                if (resp.isNotBlank()) {
                    practicePhrases.add(0, "✨ Reto IA" to resp)
                    viewModel.updateTranscription(resp)
                    streak++
                }
            } catch (_: Exception) {
                viewModel.updateTranscription(practicePhrases.first().second)
            } finally {
                isGeneratingAiPhrase = false
            }
        }
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        hasPermission = isGranted
        if (isGranted) {
            viewModel.startListening()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Práctica de Dicción y Articulación",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "Claridad Fonética • Retos con IA en Vivo",
                            fontSize = 11.sp,
                            color = Color(0xFF2563EB)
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
                    TextButton(
                        onClick = { generateAiDictionChallenge() },
                        enabled = !isGeneratingAiPhrase
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isGeneratingAiPhrase) "IA..." else "+ Frase IA",
                            color = Color(0xFF7C3AED),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFEFF6FF)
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
                        listOf(
                            Color(0xFFEFF6FF),
                            Color(0xFFE0F2FE),
                            Color(0xFFF5F3FF)
                        )
                    )
                )
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, Color(0xFFBFDBFE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pronuncia cada sílaba completa o usa el ejercicio del lápiz entre los dientes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF334155),
                        modifier = Modifier.weight(1f)
                    )
                    if (streak > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B))
                        ) {
                            Text(
                                text = "🔥 Racha x$streak",
                                color = Color(0xFFB45309),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Ejercicios de Articulación (toca para cargar):",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1E3A8A),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(practicePhrases) { (label, phrase) ->
                    ElevatedSuggestionChip(
                        onClick = { viewModel.updateTranscription(phrase) },
                        colors = SuggestionChipDefaults.elevatedSuggestionChipColors(
                            containerColor = Color.White,
                            labelColor = Color(0xFF1D4ED8)
                        ),
                        label = { Text(label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = transcription,
                onValueChange = { viewModel.updateTranscription(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Color(0xFF2563EB),
                    unfocusedBorderColor = Color(0xFF93C5FD)
                ),
                placeholder = {
                    Text(
                        if (isRecording) "Escuchando tu pronunciación en tiempo real..."
                        else "Presiona el micrófono para hablar, o elige una frase arriba para practicar..."
                    )
                },
                label = { Text("Lectura / Transcripción de Voz") }
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (transcription.isNotBlank() && !isRecording && !isAnalyzing) {
                Button(
                    onClick = {
                        streak++
                        viewModel.analyzeCurrentText()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Evaluar Dicción y Claridad con IA", fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (isAnalyzing) {
                CircularProgressIndicator(
                    color = Color(0xFF2563EB),
                    modifier = Modifier.padding(16.dp)
                )
                Text(
                    text = "Analizando tu dicción con AISO IA...",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1D4ED8)
                )
                Spacer(modifier = Modifier.height(16.dp))
            } else if (feedback != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "📊 Diagnóstico Vocal de AISO IA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0284C7)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = feedback!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF1E293B),
                            lineHeight = 22.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (error != null) {
                Text(
                    text = error!!,
                    color = Color(0xFFE11D48),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(if (isRecording) Color(0xFFE11D48) else Color(0xFF2563EB))
                    .clickable {
                        if (isRecording) {
                            viewModel.stopListening()
                        } else if (!isAnalyzing) {
                            if (hasPermission) {
                                viewModel.startListening()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isRecording) "Detener" else "Grabar",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isRecording) "Detener Grabación" else "Grabar por Micrófono",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1E293B)
            )
        }
    }
}
