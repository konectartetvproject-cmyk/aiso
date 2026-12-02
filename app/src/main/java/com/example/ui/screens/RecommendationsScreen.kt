package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralWarning
import com.example.ui.theme.MidnightIndigo
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.random.Random

data class Recommendation(
    val title: String,
    val text: String,
    val category: String,
    val colors: List<Color>,
    val quickExercise: String = "Aplica esta técnica durante 30 segundos en voz alta frente al espejo antes de tu próxima intervención.",
    val bookPrinciple: String = "Trinidad de la Influencia • Método AISO",
    val isFavorite: Boolean = false
)

val recommendationsList = listOf(
    Recommendation("Conexión Inicial", "Empieza con una historia breve, una pregunta retórica o un dato impactante para captar la atención desde el primer segundo.", "Inicio", listOf(Color(0xFF1E3C72), Color(0xFF2A5298)), "Formula ahora mismo en voz alta una pregunta retórica sobre tu tema profesional.", "7 Técnicas de Inicio Exitoso"),
    Recommendation("El Silencio Atrapa", "Antes de pronunciar tu primera palabra, haz contacto visual y sonríe ligeramente durante 3 segundos. Ese silencio crea expectativa.", "Inicio", listOf(Color(0xFF2B1055), Color(0xFF552586)), "Ponte de pie, cuenta 3 segundos en silencio mirando al frente y luego di tu primera frase.", "Dominio del Escenario"),
    Recommendation("Promesa de Valor", "Dile a tu audiencia exactamente qué van a ganar o aprender al escucharte en los próximos minutos.", "Inicio", listOf(Color(0xFF4A0E4E), Color(0xFF811331)), "Completa en voz alta: «En los próximos 3 minutos descubrirán cómo...».", "Inteligencia Interpersonal"),
    Recommendation("Declaración Sorprendente", "Inicia con una afirmación contraintuitiva o sorprendente que desafíe las creencias comunes y despierte la curiosidad.", "Inicio", listOf(Color(0xFF042F2E), Color(0xFF115E59)), "Toma una creencia común de tu sector y dale un giro inesperado en una sola oración.", "Inicio con Datos y Contraste"),
    Recommendation("Interacción Inmediata", "Haz que la audiencia levante la mano o responda a una pregunta sencilla para romper el hielo e involucrarlos activamente.", "Inicio", listOf(Color(0xFF1E1B4B), Color(0xFF4338CA)), "Pregunta: «¿Cuántos de ustedes han sentido alguna vez que...? Levanten la mano».", "Participación Activa"),

    Recommendation("Cierre Circular", "Termina tu presentación haciendo referencia a la misma historia o concepto con el que empezaste.", "Cierre", listOf(Color(0xFF0F2027), Color(0xFF2C5364)), "Toma la metáfora de tu inicio y úsala como frase final de conclusión.", "Arquitectura del Discurso"),
    Recommendation("Llamado a la Acción (Call to Action)", "No dejes a tu audiencia a la deriva. Diles exactamente qué acción concreta quieres que tomen hoy.", "Cierre", listOf(Color(0xFF271505), Color(0xFF92400E)), "Resume tu cierre en un verbo imperativo claro: «Hoy mismo, al salir de esta sala...».", "6 Técnicas de Cierre"),
    Recommendation("La Última Frase", "La última oración que digas debe ser breve, poderosa y fácil de recordar. Es lo que se llevarán a casa.", "Cierre", listOf(Color(0xFF141E30), Color(0xFF243B55)), "Reduce el mensaje de tu discurso a una frase máxima de 8 palabras.", "Efecto de Recencia"),
    Recommendation("Cita Inspiradora", "Termina con una frase célebre bien elegida que encapsule perfectamente tu mensaje principal.", "Cierre", listOf(Color(0xFF3A1C71), Color(0xFF8E3B46)), "Declama una cita clásica haciendo una pausa de 2 segundos antes del nombre del autor.", "Cierre por Autoridad"),
    Recommendation("Visión del Futuro", "Pinta una imagen mental clara y positiva de cómo será la vida de la audiencia si aplican tu mensaje.", "Cierre", listOf(Color(0xFF23074D), Color(0xFF753A88)), "Inicia tu cierre diciendo: «Imaginen por un momento cómo será dentro de un año cuando...».", "Visualización Persuasiva"),

    Recommendation("Matices y Volumen", "Evita hablar siempre al mismo volumen. Usa un tono más bajo para crear intimidad y sube el volumen para enfatizar puntos clave.", "Voz", listOf(Color(0xFF450A0A), Color(0xFF7F1D1D)), "Lee una frase primero en susurro proyectado y luego con voz plena de escenario.", "Modulación y Dinámica Vocal"),
    Recommendation("Pausas Estratégicas", "Las pausas son la puntuación de tu voz. Úsalas antes de revelar algo importante y después para dejar que se asimile.", "Voz", listOf(Color(0xFF042F2E), Color(0xFF0F766E)), "Di tu idea principal y sostén 2 segundos de silencio absoluto justo después.", "El Poder del Silencio"),
    Recommendation("Articulación Clara", "Mueve bien los músculos de tu boca al hablar. Si no se te entiende, el mensaje se pierde.", "Voz", listOf(Color(0xFF271505), Color(0xFF78350F)), "Practica 20 segundos con un lápiz entre los dientes pronunciando cada consonante.", "Técnica del Lápiz AISO"),
    Recommendation("Velocidad Controlada", "Habla más rápido para inyectar energía y entusiasmo, y más lento para enfatizar puntos graves o complejos.", "Voz", listOf(Color(0xFF1E3C72), Color(0xFF2A5298)), "Acelera al narrar la acción y frena a la mitad de velocidad al pronunciar la moraleja.", "Cadencia y Ritmo"),
    Recommendation("Inflexión de Autoridad", "Evita terminar tus oraciones afirmativas con un tono ascendente (como si fuera pregunta). Un tono final descendente denota seguridad.", "Voz", listOf(Color(0xFF1E1B4B), Color(0xFF312E81)), "Pronuncia tres afirmaciones bajando firmemente la nota musical en la última palabra.", "Voz de Mando y Seguridad"),

    Recommendation("Contacto Visual en W o Z", "No mires al suelo ni al techo. Reparte tu mirada en forma de 'W' o 'Z' para incluir a toda la audiencia.", "Lenguaje Corporal", listOf(Color(0xFF0F2027), Color(0xFF203A43)), "Mira 3 segundos a la izquierda, 3 al centro y 3 a la derecha mientras expones una idea.", "Efecto Faro Escénico"),
    Recommendation("Manos Abiertas", "Mostrar las palmas de las manos transmite honestidad y confianza. Evita cruzarte de brazos o esconder las manos.", "Lenguaje Corporal", listOf(Color(0xFF3B0764), Color(0xFF581C87)), "Explica un argumento manteniendo las manos visibles en la 'caja de poder' a la altura del pecho.", "Quinésica Persuasiva"),
    Recommendation("Uso Intencional del Espacio", "No te quedes estático como una estatua, pero tampoco camines sin sentido (efecto león enjaulado). Muévete al cambiar de idea.", "Lenguaje Corporal", listOf(Color(0xFF23074D), Color(0xFF753A88)), "Da tres pasos firmes al pasar del punto 1 al punto 2 y luego plántate con firmeza.", "Triángulo de Desplazamiento"),
    Recommendation("Sonrisa Genuina", "Una sonrisa al subir al escenario relaja a la audiencia y proyecta carisma, serenidad y dominio.", "Lenguaje Corporal", listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)), "Sonríe suavemente mientras inhalas por la nariz antes de tu saludo inicial.", "Empatía Escénica"),
    Recommendation("Columna de Oro y Postura", "Mantén la espalda recta, los hombros relajados y los pies firmes a la anchura de los hombros para proyectar autoridad.", "Lenguaje Corporal", listOf(Color(0xFF4A0E4E), Color(0xFF811331)), "Alinea coronilla, hombros y talones como si un hilo dorado te elevara desde el techo.", "Postura de Poder AISO"),

    Recommendation("El Silencio Cura las Muletillas", "La mejor cura para las muletillas ('eh', 'mmm', 'este') es cerrar los labios y respirar durante la transición entre ideas.", "Muletillas", listOf(Color(0xFF141E30), Color(0xFF243B55)), "Habla durante 30 segundos sobre tu día prohibiéndote rellenar los silencios con sonidos.", "Higiene Verbal"),
    Recommendation("Grabación de Diagnóstico", "Grábate hablando 2 minutos sobre cualquier tema. Escúchate para detectar tu muletilla inconsciente.", "Muletillas", listOf(Color(0xFF0C4A6E), Color(0xFF0369A1)), "Usa AISO Live o Análisis de Discursos durante 1 minuto y revisa tu contador de muletillas.", "Autoconciencia Intrapersonal"),
    Recommendation("Respiración Diafragmática 4x4", "Muchas muletillas aparecen por falta de aire. Respira desde el abdomen para sostener frases completas.", "Muletillas", listOf(Color(0xFF1E3C72), Color(0xFF2A5298)), "Inhala 4 segundos inflando el abdomen, retén 4 y exhala hablando con fluidez.", "Respiración de Caja"),
    Recommendation("Puentes de Transición", "Las muletillas ocurren al pasar de una idea a otra. Ten listos 3 conectores elegantes ('Por consiguiente', 'El segundo pilar es...').", "Muletillas", listOf(Color(0xFF2B1055), Color(0xFF552586)), "Enlaza dos ideas opuestas usando el conector: «Ahora bien, lo verdaderamente decisivo es...».", "Conectores Retóricos"),
    Recommendation("Freno Visual", "Cuando sientas que vas a soltar una muletilla, fija la mirada en un oyente y haz una pausa limpia.", "Muletillas", listOf(Color(0xFF042F2E), Color(0xFF115E59)), "Cada vez que dudes qué palabra sigue, cierra la boca 1 segundo y mantén contacto visual.", "Control Bajo Presión"),

    Recommendation("Nervios en Entusiasmo (Efecto Águila)", "Físicamente, el miedo y la emoción son idénticos. Reinterpreta tus latidos como energía lista para volar.", "Inteligencia Emocional", listOf(Color(0xFF450A0A), Color(0xFF991B1B)), "Pon tu mano en el pecho y repite con fuerza: «No estoy nervioso, estoy listo para impactar».", "Inteligencia Emocional"),
    Recommendation("Enfoque en el Servicio", "El miedo escénico nace del ego ('¿qué pensarán de mí?'). La seguridad nace del servicio ('¿cómo puedo ayudarlos hoy?').", "Inteligencia Emocional", listOf(Color(0xFF23074D), Color(0xFF753A88)), "Define en una frase qué problema le vas a resolver hoy a quienes te escuchan.", "Trinidad de la Influencia"),
    Recommendation("Elegancia ante el Error", "Si te equivocas, no pidas perdón diez veces. Sonríe, corrige con naturalidad y continúa con aplomo.", "Inteligencia Emocional", listOf(Color(0xFF271505), Color(0xFF92400E)), "Practica decir con una sonrisa: «Permítanme reformular esa idea con mayor claridad».", "Dominio Intrapersonal"),
    Recommendation("Lectura de Sala (Read the Room)", "Observa la postura de tu público. Si pierden atención, cambia el tono de voz, haz una pregunta o cuenta una anécdota.", "Inteligencia Emocional", listOf(Color(0xFF0F2027), Color(0xFF2C5364)), "Prepara una pregunta relámpago para reactivar a una audiencia cansada.", "Inteligencia Interpersonal"),
    Recommendation("Neutralizar al Público Tóxico", "Ante 'Susana la Sniper' o 'Nicanor el Negativo', nunca pierdas la calma: agradece el comentario y redirige al objetivo grupal.", "Inteligencia Emocional", listOf(Color(0xFF042F2E), Color(0xFF0F766E)), "Responde en voz alta: «Entiendo tu inquietud; veamos qué muestran los datos objetivos».", "Escudo Antitóxico AISO"),

    Recommendation("La Regla de Tres (Tríada)", "La mente humana recuerda la información agrupada de tres en tres ('Sangre, esfuerzo, lágrimas y sudor'; 'Vida, libertad y felicidad').", "Persuasión", listOf(Color(0xFF042F2E), Color(0xFF115E59)), "Resume tu propuesta o proyecto en exactamente 3 palabras o 3 beneficios clave.", "Estructuras Persuasivas"),
    Recommendation("Logos, Ethos y Pathos", "Los datos (Logos) convencen al intelecto, la credibilidad (Ethos) genera confianza, pero la emoción (Pathos) mueve a la acción.", "Persuasión", listOf(Color(0xFF3B0764), Color(0xFF6B21A8)), "Combina en 20 segundos un dato estadístico con una historia humana breve.", "Retórica Clásica & AISO"),
    Recommendation("El Contraste Dramático", "Contrasta la realidad actual ('Lo que hoy sufrimos') con la visión futura ('Lo que juntos lograremos').", "Persuasión", listOf(Color(0xFF271505), Color(0xFF78350F)), "Construye una frase con la estructura: «Hoy enfrentamos X, pero mañana conquistaremos Y».", "Figuras de Impacto"),
    Recommendation("Prueba Social y Casos Reales", "Respalda tus promesas con casos concretos de personas o equipos que ya aplicaron tu solución con éxito.", "Persuasión", listOf(Color(0xFF1E3C72), Color(0xFF2A5298)), "Menciona un caso real en dos oraciones: situación inicial y resultado obtenido.", "Autoridad Práctica"),
    Recommendation("El Poder de la Palabra 'Porque'", "El cerebro humano acepta mucho mejor una petición cuando va acompañada de una razón clara introducida por 'porque'.", "Persuasión", listOf(Color(0xFF1E1B4B), Color(0xFF312E81)), "Formula tu llamado a la acción usando: «Debemos dar este paso hoy, porque...».", "Psicología de la Influencia")
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecommendationsScreen(onBack: () -> Unit, showBackButton: Boolean = true) {
    if (showBackButton) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var tipsState by remember { mutableStateOf(recommendationsList) }
    var isCatalogMode by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showAiGeneratorSheet by remember { mutableStateOf(false) }
    var aiPromptInput by remember { mutableStateOf("") }
    var isGeneratingAi by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todas") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("es", "ES")
                engine?.setSpeechRate(0.95f)
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    fun speakTip(tip: Recommendation) {
        tts?.speak(
            "${tip.title}. Categoría ${tip.category}. ${tip.text}. Ejercicio de 30 segundos: ${tip.quickExercise}",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "tip_${tip.title.hashCode()}"
        )
    }

    fun toggleFavorite(title: String) {
        tipsState = tipsState.map {
            if (it.title == title) it.copy(isFavorite = !it.isFavorite) else it
        }
    }

    fun generateTipWithAi(situation: String, onComplete: () -> Unit) {
        val cleanSituation = situation.trim()
        if (cleanSituation.isBlank() || isGeneratingAi) return
        isGeneratingAi = true
        coroutineScope.launch {
            try {
                val schema = Schema.obj(
                    mapOf(
                        "title" to Schema.string("Título directo y memorable del tip"),
                        "category" to Schema.string("Una de: Inicio, Cierre, Voz, Lenguaje Corporal, Muletillas, Inteligencia Emocional, Persuasión"),
                        "text" to Schema.string("Consejo práctico y accionable en 2-3 oraciones"),
                        "quickExercise" to Schema.string("Ejercicio relámpago de 30 segundos para aplicarlo ahora mismo"),
                        "bookPrinciple" to Schema.string("Principio del libro 'Los secretos del orador exitoso' relacionado")
                    )
                )
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = "gemini-3.8-flash",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        temperature = 0.7f
                    }
                )
                val prompt = """
                    Eres AISO IA, mentor experto en oratoria ('Los secretos del orador exitoso').
                    Genera un tip de oratoria de alto impacto para esta situación o reto: "$cleanSituation".
                    Incluye un ejercicio práctico de 30 segundos y el principio del libro.
                """.trimIndent()
                val response = model.generateContent(prompt)
                val json = JSONObject(response.text ?: "{}")
                val created = Recommendation(
                    title = json.optString("title", "Estrategia para $cleanSituation"),
                    text = json.optString("text", "Respira profundamente desde el diafragma, fija la mirada en un punto amigable de la sala y estructura tu mensaje en tres ideas claras."),
                    category = json.optString("category", "Persuasión"),
                    colors = listOf(Color(0xFF1E1B4B), Color(0xFF4338CA)),
                    quickExercise = json.optString("quickExercise", "Explica tu idea central para $cleanSituation en 30 segundos haciendo una pausa de 2 segundos antes del cierre."),
                    bookPrinciple = json.optString("bookPrinciple", "Trinidad de la Influencia • Método AISO"),
                    isFavorite = true
                )
                tipsState = listOf(created) + tipsState
                onComplete()
            } catch (_: Exception) {
                val fallback = Recommendation(
                    title = "Clave Escénica: $cleanSituation",
                    text = "Ante $cleanSituation, aplica una pausa inicial de 3 segundos, proyecta tu voz desde el diafragma y entrega tu argumento en una tríada clara de beneficios.",
                    category = "Persuasión",
                    colors = listOf(Color(0xFF1E1B4B), Color(0xFF4338CA)),
                    quickExercise = "Ensaya en voz alta tu primera oración sobre $cleanSituation con postura de columna de oro.",
                    bookPrinciple = "Trinidad de la Influencia • Método AISO",
                    isFavorite = true
                )
                tipsState = listOf(fallback) + tipsState
                onComplete()
            } finally {
                isGeneratingAi = false
            }
        }
    }

    val categories = remember(tipsState) {
        listOf("Todas", "Favoritos ❤️", "Inicio", "Cierre", "Voz", "Lenguaje Corporal", "Muletillas", "Inteligencia Emocional", "Persuasión")
    }

    val filteredRecommendations = remember(tipsState, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tipsState.filter { item ->
            val matchesCat = when (selectedCategory) {
                "Todas" -> true
                "Favoritos ❤️" -> item.isFavorite
                else -> item.category == selectedCategory
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.text.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.quickExercise.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredRecommendations.size })

    LaunchedEffect(selectedCategory, searchQuery) {
        if (filteredRecommendations.isNotEmpty()) {
            pagerState.scrollToPage(0)
        }
    }

    val density = LocalDensity.current
    var headerHeightDp by remember { mutableStateOf(190.dp) }
    val topContentPadding = headerHeightDp + 12.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B101E))
    ) {
        if (filteredRecommendations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedCategory == "Favoritos ❤️") {
                            "Aún no has guardado tips en Favoritos ❤️.\nToca el corazón en cualquier consejo para guardarlo."
                        } else {
                            "No se encontraron tips con esos filtros."
                        },
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            selectedCategory = "Todas"
                            searchQuery = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = MidnightIndigo),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ver todos los tips", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isCatalogMode) {
            RecommendationsCatalogView(
                tips = filteredRecommendations,
                topPadding = topContentPadding,
                onSelectTip = { index ->
                    isCatalogMode = false
                    coroutineScope.launch { pagerState.scrollToPage(index) }
                },
                onToggleFavorite = { title -> toggleFavorite(title) },
                onSpeak = { tip -> speakTip(tip) }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val recommendation = filteredRecommendations[page]
                RecommendationCard(
                    recommendation = recommendation,
                    topPadding = topContentPadding,
                    onToggleFavorite = { toggleFavorite(recommendation.title) },
                    onSpeak = { speakTip(recommendation) }
                )
            }
        }

        // Overlay Superior estilo Historias de Inspiración
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { size ->
                    val measured = with(density) { size.height.toDp() }
                    if (measured > 80.dp) {
                        headerHeightDp = measured
                    }
                }
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.88f),
                            Color.Black.copy(alpha = 0.62f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(top = 4.dp, bottom = 14.dp)
        ) {
            val count = filteredRecommendations.size
            val currentPage = pagerState.currentPage.coerceIn(0, (count - 1).coerceAtLeast(0))
            if (count > 0 && !isCatalogMode) {
                val totalBars = count.coerceAtMost(16)
                val currentBarIndex = (currentPage * totalBars) / count.coerceAtLeast(1)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(totalBars) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (idx <= currentBarIndex) AmberGold
                                    else Color.White.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = {
                                tts?.stop()
                                onBack()
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("tips_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Atrás",
                                tint = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tips de Oratoria",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AmberGold,
                        modifier = Modifier
                            .clickable { showAiGeneratorSheet = !showAiGeneratorSheet }
                            .testTag("tips_ai_toggle_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MidnightIndigo,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "+ IA",
                                color = MidnightIndigo,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (showSearchBar || searchQuery.isNotEmpty()) AmberGold else Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Buscar tip",
                            tint = if (showSearchBar || searchQuery.isNotEmpty()) MidnightIndigo else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { isCatalogMode = !isCatalogMode },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isCatalogMode) AmberGold else Color.Black.copy(alpha = 0.55f))
                            .testTag("tips_catalog_toggle")
                    ) {
                        Icon(
                            imageVector = if (isCatalogMode) Icons.Default.ViewCarousel else Icons.Default.ViewList,
                            contentDescription = if (isCatalogMode) "Modo Historias" else "Modo Biblioteca",
                            tint = if (isCatalogMode) MidnightIndigo else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isCatalogMode) "$count" else "${if (count == 0) 0 else currentPage + 1}/$count",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Consultor de Tips con IA Gemini 3.8 Flash
            AnimatedVisibility(visible = showAiGeneratorSheet) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF151C2C).copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "✨ Generar Tip de Oratoria Personalizado con IA",
                            color = AmberGold,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = aiPromptInput,
                                onValueChange = { aiPromptInput = it },
                                placeholder = {
                                    Text(
                                        "Ej. Defensa de tesis, Entrevista laboral, Pitch...",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.55f)
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = AmberGold,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (aiPromptInput.isNotBlank()) {
                                        val query = aiPromptInput
                                        aiPromptInput = ""
                                        generateTipWithAi(query) {
                                            selectedCategory = "Todas"
                                            showAiGeneratorSheet = false
                                            coroutineScope.launch { pagerState.scrollToPage(0) }
                                        }
                                    }
                                },
                                enabled = !isGeneratingAi && aiPromptInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold,
                                    contentColor = MidnightIndigo
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isGeneratingAi) {
                                    CircularProgressIndicator(
                                        color = MidnightIndigo,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Crear", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Buscador desplegable
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Buscar tip por tema, técnica o ejercicio...",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = AmberGold)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar", tint = Color.White)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Black.copy(alpha = 0.7f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.55f),
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categories) { category ->
                    val isSelected = selectedCategory == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) Color.White else Color.Black.copy(alpha = 0.6f))
                            .border(
                                width = if (isSelected) 0.dp else 1.dp,
                                color = Color.White.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = category,
                            color = if (isSelected) Color.Black else Color.White,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecommendationCard(
    recommendation: Recommendation,
    topPadding: Dp = 195.dp,
    onToggleFavorite: () -> Unit = {},
    onSpeak: () -> Unit = {}
) {
    val context = LocalContext.current
    val random = remember(recommendation.title) { Random(Math.abs(recommendation.title.hashCode().toLong())) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(recommendation.colors + listOf(Color(0xFF0B101E))))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 1..3) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = i * 230f,
                    center = Offset(w * 0.5f, h * 0.46f),
                    style = Stroke(width = 3f)
                )
            }
            for (i in 0..14) {
                val r = random.nextFloat() * 8f + 3f
                val a = random.nextFloat() * 0.22f + 0.05f
                drawCircle(
                    color = AmberGold.copy(alpha = a),
                    radius = r,
                    center = Offset(random.nextFloat() * w, random.nextFloat() * h)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPadding)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black.copy(alpha = 0.50f))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(AmberGold.copy(alpha = 0.65f), Color.White.copy(alpha = 0.12f))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = AmberGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "TIP DE ${recommendation.category.uppercase()}",
                        color = AmberGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(AmberGold.copy(alpha = 0.18f))
                        .border(1.dp, AmberGold.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.TipsAndUpdates,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = recommendation.title,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp,
                    modifier = Modifier.graphicsLayer {
                        shadowElevation = 8.dp.toPx()
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = recommendation.bookPrinciple,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberGold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = recommendation.text,
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Serif,
                    color = Color.White.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Ejercicio Rápido de 30 Segundos
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "MICRO-RETO DE 30 SEGUNDOS",
                                color = AmberGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = recommendation.quickExercise,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StoryCircleActionButton(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Voz IA",
                    onClick = onSpeak
                )
                StoryCircleActionButton(
                    icon = if (recommendation.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = "Favorito",
                    tint = if (recommendation.isFavorite) CoralWarning else Color.White,
                    onClick = onToggleFavorite
                )
                StoryCircleActionButton(
                    icon = Icons.Default.ContentCopy,
                    label = "Copiar",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText(
                            "Tip de Oratoria",
                            "💡 ${recommendation.title} (${recommendation.category})\n${recommendation.text}\n⚡ Reto 30s: ${recommendation.quickExercise}"
                        )
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Tip copiado al portapapeles", Toast.LENGTH_SHORT).show()
                    }
                )
                StoryCircleActionButton(
                    icon = Icons.Default.Share,
                    label = "Compartir",
                    onClick = {
                        val shareText = "💡 Tip de Oratoria AISO IA: ${recommendation.title}\n\n${recommendation.text}\n\n⚡ Ejercicio rápido: ${recommendation.quickExercise}"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Compartir tip de oratoria"))
                    }
                )
            }
        }
    }
}

@Composable
private fun RecommendationsCatalogView(
    tips: List<Recommendation>,
    topPadding: Dp,
    onSelectTip: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSpeak: (Recommendation) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0F172A))
                )
            ),
        contentPadding = PaddingValues(top = topPadding + 6.dp, bottom = 40.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = AmberGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = AmberGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Manual Rápido de Tips Escénicos (${tips.size})",
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Toca cualquier tarjeta para abrirla en pantalla completa o escuchar su micro-reto.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(tips, key = { idx, t -> "${t.title}_$idx" }) { index, tip ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectTip(index) },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = AmberGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = tip.category,
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row {
                            IconButton(
                                onClick = { onSpeak(tip) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Escuchar",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(tip.title) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (tip.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (tip.isFavorite) CoralWarning else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = tip.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = tip.text,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚡ Reto 30s: ${tip.quickExercise}",
                            color = AmberGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}
