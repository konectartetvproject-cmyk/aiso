package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EmojiObjects
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Signpost
import androidx.compose.material.icons.filled.SpeakerNotes
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.Lesson
import com.example.model.Technique
import com.example.model.techniquesList
import com.example.viewmodel.DailyChallengeViewModel
import com.example.viewmodel.OratoriaViewModel
import java.util.Locale

data class OratoryWorkshopDailyTip(val title: String, val description: String, val icon: ImageVector)

val oratoryWorkshopDailyTips = listOf(
    OratoryWorkshopDailyTip("Contacto Visual en 180°", "Reparte tu mirada en forma de 'W' o 'Z' para conectar con todos los cuadrantes del auditorio.", Icons.Default.Visibility),
    OratoryWorkshopDailyTip("Pausas Estratégicas", "Guarda 2 segundos de silencio antes de una revelación clave para generar máxima expectativa.", Icons.Default.HourglassEmpty),
    OratoryWorkshopDailyTip("Sonrisa de Conexión", "Una sonrisa inicial sincera disminuye tu cortisol y relaja inmediatamente al público.", Icons.Default.SentimentSatisfiedAlt),
    OratoryWorkshopDailyTip("Volumen Dinámico", "Eleva la voz para enfatizar victorias o conclusiones, y bájala para crear intimidad y reflexión.", Icons.Default.VolumeUp),
    OratoryWorkshopDailyTip("Zona de Influencia", "Mantén tus manos visibles entre el pecho y la cintura con palmas abiertas para proyectar autoridad.", Icons.Default.AccessibilityNew),
    OratoryWorkshopDailyTip("Ritmo y Cadencia", "Varía la velocidad de dicción para evitar un tono monótono y mantener despierto el interés.", Icons.Default.Speed),
    OratoryWorkshopDailyTip("Respiración Diafragmática", "Inhala en 4 segundos inflando el vientre antes de subir al podio para oxigenar tu mente.", Icons.Default.Air),
    OratoryWorkshopDailyTip("Anclaje Emocional", "Abre tu discurso con una historia humana o pregunta reflexiva en vez de un saludo frío.", Icons.Default.AutoAwesome),
    OratoryWorkshopDailyTip("Evita las Muletillas", "Reemplaza el 'ehhh' o 'este' por una pausa en silencio. El silencio denota seguridad.", Icons.Default.Shield),
    OratoryWorkshopDailyTip("Postura de Poder", "Pies alineados con tus hombros y espalda erguida; el cuerpo transmite confianza antes que la voz.", Icons.Default.EmojiPeople)
)

private val WorkshopTabs = listOf(
    "🔥 Inicios" to "Inicio",
    "🏆 Cierres" to "Conclusión",
    "🧭 Método AISO" to "Filosofía",
    "📚 Lecciones" to "LECCIONES",
    "🛡️ Público & Más" to "RECURSOS"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechniquesListScreen(
    viewModel: OratoriaViewModel,
    dailyChallengeViewModel: DailyChallengeViewModel = viewModel(),
    onTechniqueClick: (Technique) -> Unit,
    onToxicParticipantsClick: () -> Unit,
    onAnecdotesClick: () -> Unit,
    onQuotesClick: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    onNavigateToRoute: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentTechnique by viewModel.currentTechnique.collectAsState()
    val isEvaluating by viewModel.isEvaluatingTechnique.collectAsState()
    val aiFeedback by viewModel.aiFeedback.collectAsState()
    val voiceMetrics by viewModel.voiceMetrics.collectAsState()
    val customProfessionExample by viewModel.customProfessionExample.collectAsState()
    val customProfessionBreakdown by viewModel.customProfessionBreakdown.collectAsState()
    val isGeneratingCustomExample by viewModel.isGeneratingCustomExample.collectAsState()

    if (currentTechnique != null) {
        BackHandler {
            viewModel.clearTechnique()
        }
        TechniquePracticeScreen(
            technique = currentTechnique!!,
            isEvaluating = isEvaluating,
            aiFeedback = aiFeedback,
            voiceMetrics = voiceMetrics,
            onEvaluate = { text -> viewModel.evaluateTechniquePractice(text) },
            onEvaluateWithAudio = { bytes -> viewModel.evaluateTechniquePracticeWithAudio(bytes) },
            onComplete = {
                viewModel.completeCurrentTechnique()
                viewModel.clearTechnique()
            },
            onBack = { viewModel.clearTechnique() },
            customProfessionExample = customProfessionExample,
            customProfessionBreakdown = customProfessionBreakdown,
            isGeneratingCustomExample = isGeneratingCustomExample,
            onGenerateCustomExample = { prof -> viewModel.generateCustomTechniqueExample(prof) }
        )
        return
    }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    LaunchedEffect(Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("es", "ES")
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    fun getTechniqueColorAndIcon(id: String): Pair<Color, ImageVector> {
        return when (id) {
            "inicio_1" -> Pair(Color(0xFFD97706), Icons.Default.QuestionMark)
            "inicio_2" -> Pair(Color(0xFFEC4899), Icons.Default.FormatQuote)
            "inicio_3" -> Pair(Color(0xFF9333EA), Icons.Default.AutoStories)
            "inicio_4" -> Pair(Color(0xFF4F46E5), Icons.Default.DirectionsRun)
            "inicio_5" -> Pair(Color(0xFF2563EB), Icons.Default.BarChart)
            "inicio_6" -> Pair(Color(0xFF0284C7), Icons.Default.CardGiftcard)
            "inicio_7" -> Pair(Color(0xFF0891B2), Icons.Default.Extension)
            "inicio_8" -> Pair(Color(0xFFEA580C), Icons.Default.Warning)
            "inicio_9" -> Pair(Color(0xFF0D9488), Icons.Default.Newspaper)
            "inicio_10" -> Pair(Color(0xFF059669), Icons.Default.MergeType)
            "conclusion_1" -> Pair(Color(0xFF059669), Icons.Default.Group)
            "conclusion_2" -> Pair(Color(0xFF65A30D), Icons.Default.SpeakerNotes)
            "conclusion_3" -> Pair(Color(0xFFD97706), Icons.Default.Visibility)
            "conclusion_4" -> Pair(Color(0xFFD97706), Icons.Default.FormatListNumbered)
            "conclusion_5" -> Pair(Color(0xFFEA580C), Icons.Default.Pets)
            "conclusion_6" -> Pair(Color(0xFFE11D48), Icons.Default.Person)
            "conclusion_7" -> Pair(Color(0xFF0284C7), Icons.Default.Signpost)
            "conclusion_8" -> Pair(Color(0xFF0891B2), Icons.Default.Check)
            "conclusion_9" -> Pair(Color(0xFF10B981), Icons.Default.MergeType)
            "metodo_aiso" -> Pair(Color(0xFF1D4ED8), Icons.Default.AutoStories)
            "pasos_11" -> Pair(Color(0xFFDB2777), Icons.Default.FormatListNumbered)
            "orador_consciente" -> Pair(Color(0xFF7C3AED), Icons.Default.Psychology)
            else -> Pair(Color(0xFF2563EB), Icons.Default.AutoFixHigh)
        }
    }

    val completedTechniques by viewModel.completedTechniques.collectAsState()
    val lessons by viewModel.lessons.collectAsState()
    val completedLessons by viewModel.completedLessons.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var oratoryTipIndex by remember { mutableIntStateOf(0) }
    val currentOratoryTip = remember(oratoryTipIndex) {
        oratoryWorkshopDailyTips[oratoryTipIndex % oratoryWorkshopDailyTips.size]
    }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(10_000L)
            oratoryTipIndex++
        }
    }

    val totalItemsCount = (techniquesList.size + lessons.size).coerceAtLeast(1)
    val completedItemsCount = completedTechniques.size + completedLessons.size
    val globalProgress = (completedItemsCount.toFloat() / totalItemsCount.toFloat()).coerceIn(0f, 1f)

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Taller de Oratoria AISO",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            "Los Secretos del Orador Exitoso • Academia IA",
                            fontSize = 11.sp,
                            color = Color(0xFF1D4ED8),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver al inicio",
                                tint = Color(0xFF0F172A)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val tip = currentOratoryTip
                            tts?.speak(
                                "Consejo del día: ${tip.title}. ${tip.description}",
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "workshop_tip_tts"
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Escuchar Consejo del Día",
                            tint = Color(0xFF10B981)
                        )
                    }
                    IconButton(onClick = { oratoryTipIndex++ }) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Siguiente Consejo",
                            tint = Color(0xFFD97706)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(paddingValues),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 1. PANEL DE MAESTRÍA GLOBAL + RACHA DIARIA + CONSEJO DEL DÍA
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val streak by dailyChallengeViewModel.streak.collectAsState()
                    val currentChallenge by dailyChallengeViewModel.currentChallenge.collectAsState()
                    val isCompletedToday by dailyChallengeViewModel.isCompletedToday.collectAsState()

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(20.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFDBEAFE),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.EmojiEvents,
                                                contentDescription = null,
                                                tint = Color(0xFF1D4ED8),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Progreso de Maestría AISO",
                                            color = Color(0xFF0F172A),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${completedTechniques.size}/${techniquesList.size} Técnicas • ${completedLessons.size}/${lessons.size} Lecciones",
                                            color = Color(0xFF2563EB),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Streak Badge
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Whatshot,
                                            contentDescription = null,
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "$streak ${if (streak == 1) "día" else "días"}",
                                            color = Color(0xFFB45309),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LinearProgressIndicator(
                                progress = { globalProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFF10B981),
                                trackColor = Color(0xFFE2E8F0)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Compact Daily Challenge Row
                            Surface(
                                color = if (isCompletedToday) Color(0xFFF0FDF4) else Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCompletedToday) Color(0xFFBBF7D0) else Color(0xFFFDE68A)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isCompletedToday) "✅ RETO DIARIO COMPLETADO" else "⚡ RETO DIARIO: ${currentChallenge.title}",
                                            color = if (isCompletedToday) Color(0xFF059669) else Color(0xFFD97706),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = currentChallenge.description,
                                            color = Color(0xFF334155),
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isCompletedToday) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = {
                                                dailyChallengeViewModel.markAsCompleted()
                                                onNavigateToRoute(currentChallenge.route)
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = Color(0xFF1D4ED8),
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("Ir →", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Rotating Consejo del Día Banner (Hero Gradient Card on White Background)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { oratoryTipIndex++ }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF1E3A8A), Color(0xFF1D4ED8), Color(0xFF0D9488))
                                    )
                                )
                                .padding(14.dp)
                        ) {
                            AnimatedContent(
                                targetState = currentOratoryTip,
                                transitionSpec = {
                                    (fadeIn() + slideInVertically { h -> h / 2 })
                                        .togetherWith(fadeOut() + slideOutVertically { h -> -h / 2 })
                                },
                                label = "DailyTipAnim"
                            ) { tip ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tip.icon,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE047),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "💡 CONSEJO DEL MENTOR • ${tip.title}",
                                                color = Color(0xFFFDE047),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "Toca →",
                                                color = Color.White.copy(alpha = 0.8f),
                                                fontSize = 10.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = tip.description,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. PESTAÑAS DE CATEGORÍAS DEL TALLER (INICIOS, CIERRES, MÉTODO AISO, LECCIONES, PÚBLICO)
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(WorkshopTabs) { idx, (tabTitle, tabKey) ->
                        val isSelected = selectedTabIndex == idx
                        val countBadge = when (tabKey) {
                            "Inicio" -> "${techniquesList.count { it.type == "Inicio" && completedTechniques.contains(it.id) }}/${techniquesList.count { it.type == "Inicio" }}"
                            "Conclusión" -> "${techniquesList.count { it.type == "Conclusión" && completedTechniques.contains(it.id) }}/${techniquesList.count { it.type == "Conclusión" }}"
                            "Filosofía" -> "${techniquesList.count { it.type == "Filosofía" && completedTechniques.contains(it.id) }}/${techniquesList.count { it.type == "Filosofía" }}"
                            "LECCIONES" -> "${completedLessons.size}/${lessons.size}"
                            else -> "3"
                        }

                        val accentColor = when (tabKey) {
                            "Inicio" -> Color(0xFFD97706)
                            "Conclusión" -> Color(0xFF059669)
                            "Filosofía" -> Color(0xFF1D4ED8)
                            "LECCIONES" -> Color(0xFF7C3AED)
                            else -> Color(0xFFE11D48)
                        }

                        Surface(
                            color = if (isSelected) accentColor.copy(alpha = 0.14f) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = if (isSelected) 2.dp else 1.dp,
                            border = BorderStroke(
                                1.4.dp,
                                if (isSelected) accentColor else Color(0xFFE2E8F0)
                            ),
                            modifier = Modifier.clickable { selectedTabIndex = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tabTitle,
                                    color = if (isSelected) Color(0xFF0F172A) else Color(0xFF475569),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp
                                )
                                Surface(
                                    color = if (isSelected) accentColor else Color(0xFFF1F5F9),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = countBadge,
                                        color = if (isSelected) Color.White else Color(0xFF475569),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. CONTENIDO DINÁMICO SEGÚN LA PESTAÑA SELECCIONADA
            val activeTabKey = WorkshopTabs[selectedTabIndex].second

            if (activeTabKey == "Inicio" || activeTabKey == "Conclusión" || activeTabKey == "Filosofía") {
                val filteredTechniques = techniquesList.filter { it.type == activeTabKey }
                val sectionSubtitle = when (activeTabKey) {
                    "Inicio" -> "Domina las 10 llaves para capturar la atención del auditorio en los primeros 15 segundos."
                    "Conclusión" -> "Aprende los 9 cierres de alto impacto para dejar una huella imborrable y movilizar a la acción."
                    else -> "Los pilares maestros del libro: Trinidad de la Influencia, los 11 Pasos y el Orador Consciente."
                }

                item {
                    Text(
                        text = sectionSubtitle,
                        color = Color(0xFF475569),
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                itemsIndexed(filteredTechniques) { idx, technique ->
                    val isCompleted = completedTechniques.contains(technique.id)
                    val (accentColor, icon) = getTechniqueColorAndIcon(technique.id)

                    ModernTechniqueCard(
                        indexNumber = idx + 1,
                        technique = technique,
                        isCompleted = isCompleted,
                        accentColor = accentColor,
                        icon = icon,
                        onClick = {
                            viewModel.startTechniquePractice(technique)
                            onTechniqueClick(technique)
                        }
                    )
                }
            } else if (activeTabKey == "LECCIONES") {
                val groupedLessons = lessons.groupBy { it.areaName }
                groupedLessons.forEach { (areaName, areaLessons) ->
                    item {
                        Text(
                            text = "📘 $areaName",
                            color = Color(0xFF1D4ED8),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(areaLessons) { lesson ->
                        val isCompleted = completedLessons.contains(lesson.id)
                        ModernLessonCard(
                            lesson = lesson,
                            isCompleted = isCompleted,
                            onClick = {
                                viewModel.startLesson(lesson)
                                onNavigateToQuiz()
                            }
                        )
                    }
                }
            } else {
                // PESTAÑA: PÚBLICO & RECURSOS COMPLEMENTARIOS
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WorkshopResourceFeatureCard(
                            title = "Participantes Tóxicos & Tauromaquia Verbal IA",
                            subtitle = "Entrena con Sparring IA en vivo y domina la técnica del Capote A.V.R. ante los 7 arquetipos difíciles.",
                            badge = "SPARRING IA + CASOS",
                            accentColor = Color(0xFFE11D48),
                            icon = Icons.Default.Psychology,
                            onClick = onToxicParticipantsClick
                        )
                        WorkshopResourceFeatureCard(
                            title = "Anécdotas Inspiradoras del Libro",
                            subtitle = "Historias reales de superación escénica (Juan, Laura y grandes líderes) para enriquecer tus discursos.",
                            badge = "STORYTELLING",
                            accentColor = Color(0xFF7C3AED),
                            icon = Icons.Default.HistoryEdu,
                            onClick = onAnecdotesClick
                        )
                        WorkshopResourceFeatureCard(
                            title = "Arsenal de Citas Célebres",
                            subtitle = "Frases de poder clasificadas por tema listas para abrir o cerrar cualquier conferencia.",
                            badge = "CITAS & FRASES",
                            accentColor = Color(0xFFD97706),
                            icon = Icons.Default.FormatQuote,
                            onClick = onQuotesClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernTechniqueCard(
    indexNumber: Int,
    technique: Technique,
    isCompleted: Boolean,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.2.dp,
            if (isCompleted) Color(0xFF10B981).copy(alpha = 0.65f) else Color(0xFFE2E8F0)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor.copy(alpha = 0.14f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "#$indexNumber • ${technique.formula.size} PASOS",
                                    color = accentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (isCompleted) {
                                Surface(
                                    color = Color(0xFFDCFCE7),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFF10B981))
                                ) {
                                    Text(
                                        text = "✓ DOMINADA",
                                        color = Color(0xFF059669),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = technique.name,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp
                        )
                    }
                }

                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = if (isCompleted) Color(0xFF10B981) else accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = technique.purpose,
                color = Color(0xFF475569),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Features Pill Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniFeatureTag(label = "🔊 Voz IA", color = Color(0xFF059669))
                MiniFeatureTag(label = "🃏 Flashcards", color = Color(0xFFD97706))
                MiniFeatureTag(label = "💼 Tu Profesión", color = Color(0xFF1D4ED8))
                MiniFeatureTag(label = "🛠️ Constructor", color = Color(0xFF7C3AED))
            }
        }
    }
}

@Composable
private fun MiniFeatureTag(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f))
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ModernLessonCard(
    lesson: Lesson,
    isCompleted: Boolean,
    onClick: () -> Unit
) {
    val (icon, accentColor) = when (lesson.id) {
        "1_1" -> Pair(Icons.Default.Mood, Color(0xFFE11D48))
        "1_2" -> Pair(Icons.Default.Air, Color(0xFF7C3AED))
        "2_1" -> Pair(Icons.Default.RecordVoiceOver, Color(0xFF4F46E5))
        "2_2" -> Pair(Icons.Default.GraphicEq, Color(0xFF0284C7))
        "3_1" -> Pair(Icons.Default.Architecture, Color(0xFF0D9488))
        "3_2" -> Pair(Icons.Default.DoneAll, Color(0xFF059669))
        "4_1" -> Pair(Icons.Default.EmojiObjects, Color(0xFFD97706))
        "4_2" -> Pair(Icons.Default.Flag, Color(0xFFEA580C))
        else -> Pair(Icons.Default.Star, Color(0xFF1D4ED8))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.2.dp,
            if (isCompleted) Color(0xFF10B981).copy(alpha = 0.65f) else Color(0xFFE2E8F0)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${lesson.questions.size} PREGUNTAS • LECCIÓN INTERACTIVA",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isCompleted) {
                        Text(
                            text = "• ✓ COMPLETADA",
                            color = Color(0xFF059669),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = lesson.title,
                    color = Color(0xFF0F172A),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = lesson.content.replace("\n", " "),
                    color = Color(0xFF64748B),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (isCompleted) Color(0xFF10B981) else accentColor
            )
        }
    }
}

@Composable
private fun WorkshopResourceFeatureCard(
    title: String,
    subtitle: String,
    badge: String,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    color = Color(0xFF0F172A),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF475569),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accentColor
            )
        }
    }
}

@Composable
fun TechniqueNode(
    technique: Technique,
    isLocked: Boolean,
    isCompleted: Boolean,
    customColor: Color,
    customIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable(enabled = !isLocked, onClick = onClick)
    ) {
        val backgroundColor = when {
            isLocked -> Color.LightGray
            isCompleted -> customColor.copy(alpha = 0.6f)
            else -> customColor
        }
        val icon = when {
            isLocked -> Icons.Default.Lock
            else -> customIcon
        }
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = technique.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = if (isLocked) Color.Gray else Color(0xFF0F172A),
            modifier = Modifier.width(110.dp)
        )
    }
}
