package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QuickNoteTemplate(
    val title: String,
    val badge: String,
    val category: NoteCategory,
    val body: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AINotesScreen(
    onBack: () -> Unit,
    viewModel: AINotesViewModel = viewModel()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val state by viewModel.state.collectAsState()
    val savedNotes by viewModel.savedNotes.collectAsState()
    val noteTitle by viewModel.noteTitle.collectAsState()
    val rawNotes by viewModel.rawNotes.collectAsState()
    val aiOutput by viewModel.aiGeneratedOutput.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedTransformMode by viewModel.selectedTransformMode.collectAsState()
    val checklist by viewModel.checklist.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val isPinned by viewModel.isPinned.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val selectedAccentHex by viewModel.selectedAccentHex.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filterCategory by viewModel.filterCategory.collectAsState()
    val isScanningImage by viewModel.isScanningImage.collectAsState()

    // 0 = Estudio & Editor IA, 1 = Biblioteca de Notas Guardadas
    var activeWorkspaceTab by remember { mutableIntStateOf(0) }
    var newChecklistInput by remember { mutableStateOf("") }
    var isSpeakingTts by remember { mutableStateOf(false) }

    // Motor TextToSpeech en Español para ensayar notas o esquemas de discurso en voz alta
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = engine?.setLanguage(Locale("es", "ES"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine?.setLanguage(Locale.getDefault())
                }
                isTtsReady = true
            }
        }
        ttsEngine = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakNoteText(text: String, slowRehearsal: Boolean = false) {
        val engine = ttsEngine ?: return
        if (!isTtsReady || text.isBlank()) return
        engine.setSpeechRate(if (slowRehearsal) 0.8f else 1.0f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aiso_notes_tts_${System.currentTimeMillis()}")
        isSpeakingTts = true
    }

    fun stopSpeakingTts() {
        ttsEngine?.stop()
        isSpeakingTts = false
    }

    // Launchers Multimodales: Voz, Cámara OCR y Galería OCR
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.appendSpokenText(spoken)
                Toast.makeText(context, "🎙️ Dictado añadido a tu nota", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            viewModel.scanHandwrittenOrBoardImage(bitmap)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraOcrLauncher.launch(null)
        } else {
            Toast.makeText(context, "Permiso de cámara requerido para escanear apuntes", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.scanHandwrittenOrBoardImage(bitmap)
            } catch (_: Exception) {
                Toast.makeText(context, "No se pudo procesar la imagen seleccionada", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val quickTemplates = remember {
        listOf(
            QuickNoteTemplate(
                title = "Pitch de Alto Impacto (3 Min)",
                badge = "🎙️ PITCH",
                category = NoteCategory.DISCURSOS,
                body = "Problema que resuelvo:\nSolución única o propuesta de valor:\nDato o historia real de respaldo:\nLlamado a la acción final:"
            ),
            QuickNoteTemplate(
                title = "Minuta Ejecutiva de Reunión",
                badge = "💼 REUNIÓN",
                category = NoteCategory.NEGOCIOS,
                body = "Objetivo de la sesión:\nAcuerdos clave alcanzados:\nResponsables y fechas límite:\nPuntos pendientes para próxima revisión:"
            ),
            QuickNoteTemplate(
                title = "Apuntes Método Cornell",
                badge = "📚 CORNELL",
                category = NoteCategory.ESTUDIO,
                body = "Conceptos y palabras clave:\nNotas detalladas de la clase/libro:\nPreguntas críticas de examen:\nSíntesis en 3 líneas:"
            ),
            QuickNoteTemplate(
                title = "Storytelling Persuasivo AISO",
                badge = "🔥 HISTORIA",
                category = NoteCategory.DISCURSOS,
                body = "Escenario inicial y protagonista:\nObstáculo o momento de crisis:\nDescubrimiento o punto de giro:\nMoraleja conectada con el auditorio:"
            )
        )
    }

    // Métricas en vivo para oradores y ejecutivos
    val wordCount = remember(rawNotes) {
        val trimmed = rawNotes.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
    }
    val charCount = rawNotes.length
    val speechTotalSeconds = remember(wordCount) {
        // 130 palabras por minuto es el ritmo ideal de oratoria persuasiva
        ((wordCount / 130.0) * 60.0).toInt()
    }
    val speechTimeFormatted = remember(speechTotalSeconds) {
        val mins = speechTotalSeconds / 60
        val secs = speechTotalSeconds % 60
        String.format(Locale.US, "%d:%02d min", mins, secs)
    }

    val accentColor by animateColorAsState(
        targetValue = Color(selectedAccentHex),
        label = "note_accent"
    )

    Scaffold(
        containerColor = Color(0xFFF8FAFC)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ================================================================
                // 1. CABECERA BLANCA LIMPIA AISO NOTAS IA
                // ================================================================
                AiNotesStudioHeader(
                    savedCount = savedNotes.size,
                    activeTab = activeWorkspaceTab,
                    accentColor = accentColor,
                    onBack = {
                        stopSpeakingTts()
                        onBack()
                    },
                    onSelectTab = { activeWorkspaceTab = it },
                    onNewNote = {
                        stopSpeakingTts()
                        viewModel.startNewNote()
                        activeWorkspaceTab = 0
                    },
                    onSaveNote = {
                        val saved = viewModel.saveCurrentNote()
                        if (saved != null) {
                            Toast.makeText(context, "💾 Nota guardada en tu Biblioteca", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Escribe contenido antes de guardar", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                // ================================================================
                // 2. ESPACIO DE TRABAJO: ESTUDIO IA (0) vs BIBLIOTECA (1)
                // ================================================================
                if (activeWorkspaceTab == 0) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp)
                    ) {
                        // A. CINTA DE TELEMETRÍA DE ORATORIA Y LECTURA EN TIEMPO REAL
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MetricBadgeItem(
                                        icon = Icons.Default.Notes,
                                        label = "Palabras",
                                        value = "$wordCount"
                                    )
                                    MetricBadgeItem(
                                        icon = Icons.Default.Timer,
                                        label = "Tiempo en Podio",
                                        value = speechTimeFormatted,
                                        valueColor = Color(0xFF1D4ED8)
                                    )
                                    MetricBadgeItem(
                                        icon = Icons.Default.TextFields,
                                        label = "Caracteres",
                                        value = "$charCount"
                                    )
                                }
                            }
                        }

                        // B. BARRA DE CAPTURA MULTIMODAL (VOZ + CÁMARA OCR + GALERÍA OCR + PLANTILLAS)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MultimodalCaptureButton(
                                        icon = Icons.Default.Mic,
                                        title = "Dictar Voz",
                                        accent = Color(0xFFD97706),
                                        circleBg = Color(0xFFFEF9C3),
                                        onClick = {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta tus apuntes o ideas...")
                                            }
                                            try {
                                                speechLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Usa el micrófono de tu teclado para dictar", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    MultimodalCaptureButton(
                                        icon = Icons.Default.PhotoCamera,
                                        title = "Cámara OCR",
                                        accent = Color(0xFF0284C7),
                                        circleBg = Color(0xFFE0F2FE),
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                cameraOcrLauncher.launch(null)
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    MultimodalCaptureButton(
                                        icon = Icons.Default.ImageSearch,
                                        title = "Subir Apunte",
                                        accent = Color(0xFF10B981),
                                        circleBg = Color(0xFFDCFCE7),
                                        onClick = {
                                            galleryOcrLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Carrusel de Plantillas Ejecutivas en 1 Toque
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(quickTemplates) { tpl ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            shadowElevation = 1.dp,
                                            modifier = Modifier.clickable {
                                                viewModel.applyQuickTemplate(tpl.title, tpl.body, tpl.category)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = tpl.badge,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF1D4ED8)
                                                )
                                                Text(
                                                    text = tpl.title,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF334155)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // C. LIENZO DEL EDITOR INTELIGENTE EN TARJETA BLANCA
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                shadowElevation = 3.dp,
                                border = BorderStroke(1.2.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Selector de Categoría + Botones Pin/Favorito
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LazyRow(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            items(NoteCategory.entries) { cat ->
                                                val isSelected = selectedCategory == cat
                                                val catColor = Color(cat.colorHex)
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = if (isSelected) catColor.copy(alpha = 0.16f) else Color(0xFFF1F5F9),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isSelected) catColor else Color(0xFFE2E8F0)
                                                    ),
                                                    modifier = Modifier.clickable { viewModel.selectCategory(cat) }
                                                ) {
                                                    Text(
                                                        text = "${cat.emoji} ${cat.label}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isSelected) Color(0xFF0F172A) else Color(0xFF475569),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = { viewModel.togglePinCurrent() },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PushPin,
                                                    contentDescription = "Fijar nota",
                                                    tint = if (isPinned) Color(0xFFD97706) else Color(0xFF94A3B8),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.toggleFavoriteCurrent() },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                                    contentDescription = "Favorita",
                                                    tint = if (isFavorite) Color(0xFFF59E0B) else Color(0xFF94A3B8),
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Campo de Título Ejecutivo
                                    OutlinedTextField(
                                        value = noteTitle,
                                        onValueChange = { viewModel.updateTitle(it) },
                                        placeholder = {
                                            Text(
                                                "Título de tu nota o discurso (la IA puede sugerirlo)...",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 13.sp
                                            )
                                        },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF0F172A),
                                            unfocusedTextColor = Color(0xFF0F172A),
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = Color(0xFFCBD5E1),
                                            focusedContainerColor = Color(0xFFF8FAFC),
                                            unfocusedContainerColor = Color(0xFFF8FAFC)
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Lienzo de Apuntes e Ideas en Bruto
                                    OutlinedTextField(
                                        value = rawNotes,
                                        onValueChange = { viewModel.updateRawNotes(it) },
                                        placeholder = {
                                            Text(
                                                "Escribe o dicta tus ideas sueltas, argumentos de un discurso, apuntes de clase o tareas pendientes...",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 13.sp
                                            )
                                        },
                                        minLines = 5,
                                        maxLines = 10,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF0F172A),
                                            unfocusedTextColor = Color(0xFF0F172A),
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = Color(0xFFCBD5E1),
                                            focusedContainerColor = Color(0xFFF8FAFC),
                                            unfocusedContainerColor = Color(0xFFF8FAFC)
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Selector de Color de Acento de la Nota + Acciones rápidas del lienzo
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("Acento:", fontSize = 11.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
                                            listOf(0xFF6366F1L, 0xFFF59E0BL, 0xFF10B981L, 0xFF0284C7L, 0xFFF43F5EL).forEach { hex ->
                                                val isChosen = selectedAccentHex == hex
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (isChosen) 22.dp else 18.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(hex))
                                                        .border(
                                                            width = if (isChosen) 2.dp else 0.dp,
                                                            color = if (isChosen) Color(0xFF0F172A) else Color.Transparent,
                                                            shape = CircleShape
                                                        )
                                                        .clickable { viewModel.selectAccentColor(hex) }
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (rawNotes.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        if (isSpeakingTts) stopSpeakingTts()
                                                        else speakNoteText(rawNotes, slowRehearsal = false)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSpeakingTts) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = "Escuchar",
                                                        tint = Color(0xFF1D4ED8),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isSpeakingTts) "Detener" else "Escuchar",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF1D4ED8)
                                                    )
                                                }
                                            }

                                            TextButton(
                                                onClick = {
                                                    viewModel.startNewNote()
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Limpiar", fontSize = 11.5.sp, color = Color(0xFF64748B))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // D. SUITE DE 7 TRANSFORMACIONES CON AISO IA
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFF1D4ED8),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Motor de Transformación IA (7 Modos)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                    Text(
                                        text = selectedTransformMode.badge,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF1D4ED8)
                                    )
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    items(AiNoteTransformMode.entries) { mode ->
                                        val isSelected = selectedTransformMode == mode
                                        val modeColor = Color(mode.colorHex)
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSelected) modeColor.copy(alpha = 0.14f) else Color.White,
                                            shadowElevation = if (isSelected) 2.dp else 1.dp,
                                            border = BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) modeColor else Color(0xFFE2E8F0)
                                            ),
                                            modifier = Modifier
                                                .width(172.dp)
                                                .clickable { viewModel.selectTransformMode(mode) }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = modeColor.copy(alpha = 0.18f)
                                                ) {
                                                    Text(
                                                        text = mode.badge,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color(0xFF0F172A),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = mode.title,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF0F172A),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = mode.subtitle,
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFF64748B),
                                                    maxLines = 2,
                                                    lineHeight = 13.5.sp,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                val isProcessing = state is AINotesState.Loading || isScanningImage
                                Button(
                                    onClick = {
                                        focusManager.clearFocus()
                                        viewModel.organizeNotes(rawNotes, selectedTransformMode)
                                    },
                                    enabled = rawNotes.isNotBlank() && !isProcessing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1D4ED8),
                                        disabledContainerColor = Color(0xFFCBD5E1)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    if (isProcessing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.4.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = if (isScanningImage) "Escaneando imagen con AISO IA..."
                                            else "Procesando «${selectedTransformMode.title}» con IA...",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            fontSize = 13.sp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "✨ Generar ${selectedTransformMode.title} con IA",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        // E. RESULTADO ESTRUCTURADO POR IA + HERRAMIENTAS DE EXPORTACIÓN Y ENSAYO
                        if (aiOutput.isNotBlank() || state is AINotesState.Success || state is AINotesState.Error) {
                            item {
                                val displayedOutput = when (val s = state) {
                                    is AINotesState.Success -> s.organizedNotes
                                    is AINotesState.Error -> s.message
                                    else -> aiOutput
                                }
                                val modeColor = Color(selectedTransformMode.colorHex)

                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = Color.White,
                                    shadowElevation = 3.dp,
                                    border = BorderStroke(
                                        1.4.dp,
                                        Brush.horizontalGradient(listOf(modeColor, Color(0xFF2563EB)))
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color(0xFFEFF6FF)
                                            ) {
                                                Text(
                                                    text = "✨ ${selectedTransformMode.title.uppercase()}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF1D4ED8),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }

                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                IconButton(
                                                    onClick = {
                                                        if (isSpeakingTts) stopSpeakingTts()
                                                        else speakNoteText(displayedOutput, slowRehearsal = false)
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSpeakingTts) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = "Escuchar IA",
                                                        tint = Color(0xFF1D4ED8),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        clipboard.setPrimaryClip(ClipData.newPlainText("Nota AISO IA", displayedOutput))
                                                        Toast.makeText(context, "📋 Resultado copiado al portapapeles", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.ContentCopy,
                                                        contentDescription = "Copiar",
                                                        tint = Color(0xFF10B981),
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(
                                                                Intent.EXTRA_TEXT,
                                                                "📌 *${noteTitle.ifBlank { "Nota Inteligente AISO IA" }}*\n\n$displayedOutput"
                                                            )
                                                        }
                                                        context.startActivity(Intent.createChooser(sendIntent, "Compartir Nota IA..."))
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Share,
                                                        contentDescription = "Compartir",
                                                        tint = Color(0xFFD97706),
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (tags.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(tags) { tag ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = Color(0xFFEFF6FF)
                                                    ) {
                                                        Text(
                                                            text = "#$tag",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1D4ED8),
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFFF8FAFC),
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = displayedOutput,
                                                fontSize = 13.5.sp,
                                                lineHeight = 20.sp,
                                                color = Color(0xFF0F172A),
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.updateRawNotes(displayedOutput)
                                                    Toast.makeText(context, "✍️ Aplicado al editor principal", Toast.LENGTH_SHORT).show()
                                                },
                                                border = BorderStroke(1.dp, Color(0xFF1D4ED8)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Usar como Base", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                                            }

                                            Button(
                                                onClick = {
                                                    viewModel.saveCurrentNote()
                                                    Toast.makeText(context, "💾 Guardado en tu Biblioteca", Toast.LENGTH_SHORT).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.BookmarkAdded, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text("Guardar Nota", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // F. CHECKLIST INTERACTIVO DE PLAN DE ACCIÓN Y TAREAS EXTRAÍDAS
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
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
                                                imageVector = Icons.Default.Checklist,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Checklist & Plan de Acción (${checklist.count { it.isDone }}/${checklist.size})",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF0F172A)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newChecklistInput,
                                            onValueChange = { newChecklistInput = it },
                                            placeholder = {
                                                Text("Añadir tarea o punto a verificar...", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color(0xFF0F172A),
                                                unfocusedTextColor = Color(0xFF0F172A),
                                                focusedBorderColor = Color(0xFF10B981),
                                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                                focusedContainerColor = Color(0xFFF8FAFC),
                                                unfocusedContainerColor = Color(0xFFF8FAFC)
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF10B981),
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clickable {
                                                    if (newChecklistInput.isNotBlank()) {
                                                        viewModel.addChecklistItem(newChecklistInput)
                                                        newChecklistInput = ""
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Add, contentDescription = "Añadir tarea", tint = Color.White)
                                            }
                                        }
                                    }

                                    checklist.forEach { item ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (item.isDone) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (item.isDone) Color(0xFFBBF7D0) else Color(0xFFE2E8F0)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.toggleChecklistItem(item.id) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = item.isDone,
                                                        onCheckedChange = { viewModel.toggleChecklistItem(item.id) },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = Color(0xFF10B981),
                                                            uncheckedColor = Color(0xFF64748B)
                                                        )
                                                    )
                                                    Text(
                                                        text = item.text,
                                                        fontSize = 12.5.sp,
                                                        color = if (item.isDone) Color(0xFF64748B) else Color(0xFF0F172A),
                                                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { viewModel.removeChecklistItem(item.id) },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Quitar",
                                                        tint = Color(0xFF94A3B8),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // ============================================================
                    // PESTAÑA 2: BIBLIOTECA DE NOTAS INTELIGENTES GUARDADAS
                    // ============================================================
                    AiNotesLibraryTab(
                        savedNotes = savedNotes,
                        searchQuery = searchQuery,
                        filterCategory = filterCategory,
                        onSearchChange = { viewModel.updateSearchQuery(it) },
                        onSelectCategoryFilter = { viewModel.setFilterCategory(it) },
                        onOpenNote = { note ->
                            viewModel.loadNoteForEditing(note)
                            activeWorkspaceTab = 0
                        },
                        onTogglePin = { viewModel.togglePinOnSavedNote(it) },
                        onToggleFavorite = { viewModel.toggleFavoriteOnSavedNote(it) },
                        onDeleteNote = { viewModel.deleteNote(it.id) }
                    )
                }
            }
        }
    }
}

// ============================================================================
// CABECERA SUPERIOR BLANCA DE AISO NOTAS IA
// ============================================================================
@Composable
private fun AiNotesStudioHeader(
    savedCount: Int,
    activeTab: Int,
    accentColor: Color,
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onNewNote: () -> Unit,
    onSaveNote: () -> Unit
) {
    Surface(
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .size(38.dp)
                            .clickable { onBack() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AISO Notas IA",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0F172A),
                                letterSpacing = (-0.3).sp
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                            ) {
                                Text(
                                    text = "STUDIO IA",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Segundo Cerebro • Esquemas de Oratoria • OCR & Voz",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.clickable { onNewNote() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Nueva", tint = Color(0xFF1D4ED8), modifier = Modifier.size(15.dp))
                            Text("Nueva", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981),
                        modifier = Modifier.clickable { onSaveNote() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Guardar", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text("Guardar", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color.White)
                        }
                    }
                }
            }

            // Conmutador Segmentado: Estudio IA vs Mi Biblioteca
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    val tabs = listOf(
                        "✍️ Estudio IA & Editor",
                        "🗂️ Mi Biblioteca ($savedCount)"
                    )
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) Color(0xFF1D4ED8) else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectTab(idx) }
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (selected) Color.White else Color(0xFF475569),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBadgeItem(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = Color(0xFF0F172A)
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color(0xFF2563EB),
            modifier = Modifier.size(16.dp)
        )
        Column {
            Text(text = label, fontSize = 9.5.sp, color = Color(0xFF64748B))
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = valueColor
            )
        }
    }
}

@Composable
private fun MultimodalCaptureButton(
    icon: ImageVector,
    title: String,
    accent: Color,
    circleBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                maxLines = 1
            )
        }
    }
}

// ============================================================================
// PESTAÑA 2: BIBLIOTECA DE NOTAS CON FONDO BLANCO
// ============================================================================
@Composable
private fun AiNotesLibraryTab(
    savedNotes: List<SmartNoteItem>,
    searchQuery: String,
    filterCategory: NoteCategory?,
    onSearchChange: (String) -> Unit,
    onSelectCategoryFilter: (NoteCategory?) -> Unit,
    onOpenNote: (SmartNoteItem) -> Unit,
    onTogglePin: (SmartNoteItem) -> Unit,
    onToggleFavorite: (SmartNoteItem) -> Unit,
    onDeleteNote: (SmartNoteItem) -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()) }

    val filteredNotes = remember(savedNotes, searchQuery, filterCategory) {
        savedNotes.filter { note ->
            val matchesCat = filterCategory == null || note.category == filterCategory
            val q = searchQuery.trim().lowercase(Locale.getDefault())
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase(Locale.getDefault()).contains(q) ||
                note.rawContent.lowercase(Locale.getDefault()).contains(q) ||
                note.aiOutput.lowercase(Locale.getDefault()).contains(q)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF2563EB))
            },
            placeholder = {
                Text("Buscar en tus notas, discursos o resúmenes IA...", fontSize = 12.5.sp, color = Color(0xFF94A3B8))
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color(0xFF0F172A),
                unfocusedTextColor = Color(0xFF0F172A),
                focusedBorderColor = Color(0xFF2563EB),
                unfocusedBorderColor = Color(0xFFCBD5E1),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Filtros por carpeta/categoría
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                val allSelected = filterCategory == null
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (allSelected) Color(0xFF1D4ED8) else Color.White,
                    border = BorderStroke(1.dp, if (allSelected) Color(0xFF1D4ED8) else Color(0xFFE2E8F0)),
                    modifier = Modifier.clickable { onSelectCategoryFilter(null) }
                ) {
                    Text(
                        text = "Todas (${savedNotes.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (allSelected) Color.White else Color(0xFF334155),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            items(NoteCategory.entries) { cat ->
                val isSelected = filterCategory == cat
                val catColor = Color(cat.colorHex)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) catColor.copy(alpha = 0.2f) else Color.White,
                    border = BorderStroke(1.dp, if (isSelected) catColor else Color(0xFFE2E8F0)),
                    modifier = Modifier.clickable {
                        onSelectCategoryFilter(if (isSelected) null else cat)
                    }
                ) {
                    Text(
                        text = "${cat.emoji} ${cat.label}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (filteredNotes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderSpecial,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No se encontraron notas",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Crea una nota en el Estudio IA y pulsa «Guardar» para conservarla en tu biblioteca.",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filteredNotes, key = { it.id }) { note ->
                    val noteAccent = Color(note.accentHex)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.2.dp, noteAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenNote(note) }
                    ) {
                        Column(
                            modifier = Modifier.padding(15.dp),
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
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(note.category.colorHex).copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${note.category.emoji} ${note.category.label.uppercase()}",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF0F172A),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFEFF6FF)
                                    ) {
                                        Text(
                                            text = note.lastModeUsed.badge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF1D4ED8),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = { onTogglePin(note) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "Fijar",
                                            tint = if (note.isPinned) Color(0xFFD97706) else Color(0xFF94A3B8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(note) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (note.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = "Favorita",
                                            tint = if (note.isFavorite) Color(0xFFF59E0B) else Color(0xFF94A3B8),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = note.title,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = note.aiOutput.ifBlank { note.rawContent },
                                fontSize = 12.5.sp,
                                color = Color(0xFF475569),
                                maxLines = 3,
                                lineHeight = 17.sp,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatter.format(Date(note.updatedAt)),
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF64748B)
                                )
                                if (note.checklist.isNotEmpty()) {
                                    Text(
                                        text = "✅ ${note.checklist.count { it.isDone }}/${note.checklist.size} tareas",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF10B981)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
