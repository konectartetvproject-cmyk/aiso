package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

data class StageAnecdote(
    val id: String,
    val title: String,
    val protagonist: String,
    val category: String,
    val story: String,
    val moralLesson: String,
    val speechUsageTip: String,
    val isFavorite: Boolean = false
)

val initialStageAnecdotes = listOf(
    StageAnecdote(
        id = "an1",
        title = "El Vuelo del Águila y el Miedo de Juan",
        protagonist = "Juan (El Orador Novato • Libro AISO)",
        category = "Miedo Escénico",
        story = "Juan era un joven brillante cuyas ideas se apagaban cada vez que se ponía frente a un público: le temblaban las manos y su voz se quebraba. En lugar de huir, aplicó la respiración diafragmática y recordó la metáfora del águila: el águila no lucha contra la tormenta, sino que extiende sus alas y usa las corrientes de viento para elevarse más alto. En su siguiente conferencia, cuando sintió la adrenalina en el pecho, sonrió y dijo para sí: «Este viento es mi impulso». La sala entera terminó de pie aplaudiendo.",
        moralLesson = "El miedo escénico y el entusiasmo son químicamente idénticos: no elimines la adrenalina, úsala como corriente ascendente.",
        speechUsageTip = "Ideal para abrir una conferencia sobre superación personal, cambio organizacional o liderazgo bajo presión."
    ),
    StageAnecdote(
        id = "an2",
        title = "La Pausa de 4 Segundos de Laura ante Ernesto el Erudito",
        protagonist = "Laura (La Ejecutiva • Libro AISO)",
        category = "Público Difícil",
        story = "Durante una presentación ante la junta directiva, un asistente con perfil de 'Ernesto el Erudito' interrumpió a Laura con una pregunta técnica rebuscada para exhibirse y desacreditarla. Antes, Laura habría respondido a la defensiva. Esta vez guardó silencio durante 4 segundos mirando al interruptor con serenidad, dio un paso al frente y dijo: «Qué interesante ángulo histórico mencionas, Ernesto; conecta exactamente con el tercer pilar que veremos en dos minutos». El público percibió de inmediato quién tenía la autoridad en la sala.",
        moralLesson = "Quien controla el silencio y valida sin engancharse conserva el timón emocional del escenario.",
        speechUsageTip = "Úsala en talleres de negociación o como puente cuando enfrentes una pregunta hostil en una sesión de Q&A."
    ),
    StageAnecdote(
        id = "an3",
        title = "Winston Churchill y la Hoja en Blanco",
        protagonist = "Winston Churchill",
        category = "Preparación & Estructura",
        story = "En sus primeros años como parlamentario, Winston Churchill memorizaba cada palabra al pie de la letra. Un día, en medio de la Cámara de los Comunes, olvidó la frase siguiente y quedó paralizado durante casi un minuto frente a todos antes de sentarse humillado. Desde aquel día juró nunca más memorizar párrafos rígidos, sino estructurar mapas de ideas vivas y ensayar la música emocional de cada argumento.",
        moralLesson = "Memoriza la ruta de tus ideas, nunca una cárcel de palabras exactas.",
        speechUsageTip = "Excelente anécdota para introducir la importancia de la preparación flexible o la resiliencia tras un error público."
    ),
    StageAnecdote(
        id = "an4",
        title = "Demóstenes y los Guijarros frente al Mar",
        protagonist = "Demóstenes de Atenas",
        category = "Voz & Dicción",
        story = "El orador más grande de la Grecia clásica fue abucheado en su primer discurso porque tartamudeaba, tenía voz débil y levantaba un hombro de forma nerviosa. Lejos de resignarse, Demóstenes bajaba cada amanecer a la playa de Falero, colocaba pequeños guijarros limpios en su boca (el origen de nuestra técnica del lápiz) y declamaba versos superando el estruendo de las olas hasta forjar una dicción de acero.",
        moralLesson = "El talento escénico no es un don de nacimiento; es el resultado de una disciplina vocal deliberada.",
        speechUsageTip = "Perfecta para cerrar un discurso sobre disciplina, entrenamiento constante y maestría profesional."
    ),
    StageAnecdote(
        id = "an5",
        title = "Steve Jobs cuando Falló el Clic en Vivo",
        protagonist = "Steve Jobs",
        category = "Humor & Improvisación",
        story = "Durante una keynote mundial, el control remoto de las diapositivas dejó de responder en el momento cumbre de la demostración. Mientras los ingenieros tras bambalinas sudaban frío, Jobs sonrió con absoluta calma, se apoyó en el borde del escenario y contó en 45 segundos una travesura de juventud con Steve Wozniak en la universidad. Para cuando la audiencia terminó de reír, la pantalla ya funcionaba y nadie recordó el fallo técnico.",
        moralLesson = "Si tú no entras en pánico cuando falla la tecnología, el público asume que todo está bajo control.",
        speechUsageTip = "Ten siempre dos anécdotas breves de 40 segundos en tu bolsillo escénico por si falla el proyector o el micrófono."
    ),
    StageAnecdote(
        id = "an6",
        title = "Martin Luther King Jr. y el Grito de Mahalia Jackson",
        protagonist = "Martin Luther King Jr.",
        category = "Cierres Memorables",
        story = "El 28 de agosto de 1963, el texto escrito que Martin Luther King Jr. llevaba al atril no incluía la sección «Tengo un sueño». A mitad del discurso, la cantante Mahalia Jackson le gritó desde primera fila: «¡Háblales del sueño, Martin!». King apartó las hojas impresas, tomó el borde del podio, miró a las 250.000 personas y pronunció desde el corazón la anáfora más famosa del siglo XX.",
        moralLesson = "La técnica prepara el camino, pero la conexión viva con el público en el momento presente crea la leyenda.",
        speechUsageTip = "Ideal para inspirar a tu audiencia a escuchar la intuición y hablar desde la autenticidad."
    ),
    StageAnecdote(
        id = "an7",
        title = "El Vaso de Agua y el Peso del Rencor",
        protagonist = "El Mentor en el Auditorio",
        category = "Storytelling & Metáforas",
        story = "Un conferencista subió al escenario sosteniendo un vaso de agua. Todos esperaban la típica pregunta de si estaba medio lleno o medio vacío. En cambio, preguntó: «¿Cuánto pesa este vaso?». Tras varias respuestas, dijo: «El peso absoluto no importa. Si lo sostengo un minuto, no pasa nada. Si lo sostengo una hora, me dolerá el brazo. Si lo sostengo todo el día, quedaré paralizado. Exactamente igual ocurre con las preocupaciones y el miedo antes de actuar: suéltalo ya».",
        moralLesson = "Un objeto cotidiano en la mano vale más que veinte diapositivas llenas de texto.",
        speechUsageTip = "Úsala con un vaso real en tu mano para captar el 100% de la atención visual en los primeros 15 segundos."
    ),
    StageAnecdote(
        id = "an8",
        title = "El Efecto Faro de Marco en la Sala Oscura",
        protagonist = "Marco (El Conferencista • Libro AISO)",
        category = "Lenguaje Corporal",
        story = "Marco solía mirar únicamente al centro de la primera fila porque allí se sentaba su director. El resto del auditorio se desconectaba a los cinco minutos. Su mentor le enseñó la técnica de la mirada en 'W' o Efecto Faro: iluminar el extremo izquierdo, el centro, el extremo derecho y el fondo de la sala, sosteniendo cada mirada durante una idea completa. En su siguiente charla, asistentes de la última fila le agradecieron diciendo: «Sentí que me hablabas directamente a mí».",
        moralLesson = "Tus ojos son el hilo invisible que cose a toda la audiencia con tu mensaje.",
        speechUsageTip = "Aplícala como recordatorio antes de salir a un auditorio amplio o conferencia híbrida."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnecdotesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var anecdotes by remember { mutableStateOf(initialStageAnecdotes) }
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

    fun speakAnecdote(item: StageAnecdote, slowMode: Boolean = false) {
        val engine = tts ?: return
        engine.language = Locale("es", "ES")
        engine.setSpeechRate(if (slowMode) 0.80f else 0.96f)
        val text = "${item.title}. Protagonista: ${item.protagonist}. ${item.story}. Moraleja escénica: ${item.moralLesson}. Cómo usarla: ${item.speechUsageTip}"
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "anec_${item.id}")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun toggleFavorite(id: String) {
        anecdotes = anecdotes.map {
            if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it
        }
    }

    fun generateAnecdoteWithAi(topic: String, onComplete: () -> Unit) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank() || isGeneratingAi) return
        isGeneratingAi = true
        coroutineScope.launch {
            try {
                val schema = Schema.obj(
                    mapOf(
                        "title" to Schema.string("Título atractivo de la anécdota"),
                        "protagonist" to Schema.string("Orador histórico o protagonista del caso"),
                        "category" to Schema.string("Una de: Miedo Escénico, Público Difícil, Preparación & Estructura, Voz & Dicción, Humor & Improvisación, Storytelling & Metáforas"),
                        "story" to Schema.string("Relato vívido en 4-5 oraciones listo para contar en un discurso"),
                        "moralLesson" to Schema.string("Moraleja o enseñanza clave en 1 oración contundente"),
                        "speechUsageTip" to Schema.string("En qué momento del discurso (inicio, cuerpo o cierre) y cómo contarla")
                    )
                )
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = "gemini-3.8-flash",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        temperature = 0.75f
                    }
                )
                val prompt = """
                    Eres AISO IA, mentor de storytelling y oratoria basado en 'Los secretos del orador exitoso'.
                    Crea una anécdota poderosa y memorable lista para contar en público sobre el tema: "$cleanTopic".
                    Incluye el relato, la moraleja escénica y cómo usarla en un discurso real.
                """.trimIndent()
                val response = model.generateContent(prompt)
                val json = JSONObject(response.text ?: "{}")
                val created = StageAnecdote(
                    id = "an_ai_${System.currentTimeMillis()}",
                    title = json.optString("title", "La Lección de $cleanTopic"),
                    protagonist = json.optString("protagonist", "Storytelling AISO • $cleanTopic"),
                    category = json.optString("category", "Storytelling & Metáforas"),
                    story = json.optString("story", "En una conferencia decisiva sobre $cleanTopic, el orador apagó la pantalla del proyector, guardó silencio durante tres segundos y contó una experiencia real que transformó la duda del auditorio en convicción absoluta."),
                    moralLesson = json.optString("moralLesson", "Las cifras informan a la mente, pero las historias mueven a la acción."),
                    speechUsageTip = json.optString("speechUsageTip", "Úsala en los primeros 60 segundos de tu presentación para conectar emocionalmente."),
                    isFavorite = true
                )
                anecdotes = listOf(created) + anecdotes
                onComplete()
            } catch (_: Exception) {
                val fallback = StageAnecdote(
                    id = "an_ai_${System.currentTimeMillis()}",
                    title = "El Puente de la Historia: $cleanTopic",
                    protagonist = "Mentor AISO IA • $cleanTopic",
                    story = "Cuando un líder necesitaba convencer a un equipo escéptico sobre $cleanTopic, dejó de lado los gráficos complejos y relató el caso de una sola persona cuya vida cambió gracias a esa decisión. En menos de dos minutos, la resistencia de la sala se transformó en compromiso compartido.",
                    category = "Storytelling & Metáforas",
                    moralLesson = "Cuando cuentas una historia específica y humana, la audiencia hace suya tu conclusión.",
                    speechUsageTip = "Ideal para abrir tu discurso sobre $cleanTopic o reconectar a la sala antes del llamado a la acción.",
                    isFavorite = true
                )
                anecdotes = listOf(fallback) + anecdotes
                onComplete()
            } finally {
                isGeneratingAi = false
            }
        }
    }

    val categories = remember(anecdotes) {
        listOf("Todas", "Favoritos ❤️") + anecdotes.map { it.category }.distinct()
    }

    val filteredAnecdotes = remember(anecdotes, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        anecdotes.filter { item ->
            val matchesCat = when (selectedCategory) {
                "Todas" -> true
                "Favoritos ❤️" -> item.isFavorite
                else -> item.category == selectedCategory
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.protagonist.lowercase().contains(q) ||
                item.story.lowercase().contains(q) ||
                item.moralLesson.lowercase().contains(q) ||
                item.speechUsageTip.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    val pagerState = rememberPagerState(pageCount = { filteredAnecdotes.size })

    LaunchedEffect(selectedCategory, searchQuery) {
        if (filteredAnecdotes.isNotEmpty()) {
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
        if (filteredAnecdotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (selectedCategory == "Favoritos ❤️") {
                            "Aún no tienes anécdotas favoritas ❤️.\nToca el corazón en cualquier historia para guardarla."
                        } else {
                            "No se encontraron anécdotas con esos filtros."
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
                        Text("Ver todo el anecdotario", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isCatalogMode) {
            AnecdotesCatalogView(
                anecdotes = filteredAnecdotes,
                topPadding = topContentPadding,
                onSelectStory = { index ->
                    isCatalogMode = false
                    coroutineScope.launch { pagerState.scrollToPage(index) }
                },
                onToggleFavorite = { id -> toggleFavorite(id) },
                onSpeak = { item -> speakAnecdote(item, slowMode = false) }
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val anecdote = filteredAnecdotes[page]
                AnecdoteStoryPage(
                    anecdote = anecdote,
                    topPadding = topContentPadding,
                    onToggleFavorite = { toggleFavorite(anecdote.id) },
                    onSpeakNormal = { speakAnecdote(anecdote, slowMode = false) },
                    onSpeakSlow = { speakAnecdote(anecdote, slowMode = true) },
                    onStopSpeak = { stopSpeaking() }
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
            val count = filteredAnecdotes.size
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
                    IconButton(
                        onClick = {
                            stopSpeaking()
                            onBack()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("anecdotes_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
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
                                imageVector = Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Anecdotario Escénico",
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
                            .testTag("anecdotes_ai_toggle_btn")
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
                            contentDescription = "Buscar anécdota",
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
                            .testTag("anecdotes_catalog_toggle")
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

            // Generador de Anécdotas con IA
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
                            text = "✨ Generar Anécdota para tu Discurso con IA",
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
                                        "Ej. Trabajo en equipo, Ventas, Superar un fracaso...",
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
                                        val topic = aiPromptInput
                                        aiPromptInput = ""
                                        generateAnecdoteWithAi(topic) {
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
                            "Buscar anécdota por protagonista, moraleja o tema...",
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

            // Carrusel de Categorías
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
private fun AnecdoteStoryPage(
    anecdote: StageAnecdote,
    topPadding: Dp,
    onToggleFavorite: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onStopSpeak: () -> Unit
) {
    val context = LocalContext.current

    val palettes = listOf(
        listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF0B101E)),
        listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF0F172A)),
        listOf(Color(0xFF271505), Color(0xFF92400E), Color(0xFF111827)),
        listOf(Color(0xFF141E30), Color(0xFF243B55), Color(0xFF0F172A)),
        listOf(Color(0xFF3B0764), Color(0xFF6B21A8), Color(0xFF111827))
    )
    val palette = palettes[Math.abs(anecdote.id.hashCode()) % palettes.size]
    val random = remember(anecdote.id) { Random(Math.abs(anecdote.id.hashCode().toLong())) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(palette))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 1..3) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = i * 240f,
                    center = Offset(w * 0.5f, h * 0.48f),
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
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(AmberGold.copy(alpha = 0.65f), Color.White.copy(alpha = 0.12f))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = AmberGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = anecdote.category.uppercase(),
                        color = AmberGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = anecdote.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Protagonista: ${anecdote.protagonist}",
                    color = AmberGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = anecdote.story,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    lineHeight = 25.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Moraleja Escénica
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberGold.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "💡 MORALEJA ESCÉNICA",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = anecdote.moralLesson,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Cómo usarla en tu discurso
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "🎙️ CÓMO USARLA EN TU DISCURSO",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = anecdote.speechUsageTip,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StoryCircleActionButton(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Narrar IA",
                    onClick = onSpeakNormal
                )
                StoryCircleActionButton(
                    icon = Icons.Default.Speed,
                    label = "Pausado",
                    onClick = onSpeakSlow
                )
                StoryCircleActionButton(
                    icon = Icons.Default.Stop,
                    label = "Detener",
                    onClick = onStopSpeak
                )
                StoryCircleActionButton(
                    icon = if (anecdote.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = "Favorito",
                    tint = if (anecdote.isFavorite) CoralWarning else Color.White,
                    onClick = onToggleFavorite
                )
                StoryCircleActionButton(
                    icon = Icons.Default.ContentCopy,
                    label = "Copiar",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText(
                            "Anécdota Escénica",
                            "${anecdote.title}\n\n${anecdote.story}\n\nMoraleja: ${anecdote.moralLesson}"
                        )
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Anécdota copiada para tu discurso", Toast.LENGTH_SHORT).show()
                    }
                )
                StoryCircleActionButton(
                    icon = Icons.Default.Share,
                    label = "Compartir",
                    onClick = {
                        val shareText = "📖 ${anecdote.title} (${anecdote.protagonist})\n\n${anecdote.story}\n\n💡 Moraleja: ${anecdote.moralLesson}"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Compartir anécdota"))
                    }
                )
            }
        }
    }
}

@Composable
private fun AnecdotesCatalogView(
    anecdotes: List<StageAnecdote>,
    topPadding: Dp,
    onSelectStory: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSpeak: (StageAnecdote) -> Unit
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
                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = AmberGold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Biblioteca de Storytelling Escénico (${anecdotes.size})",
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Toca cualquier anécdota para abrirla en pantalla completa o escucharla.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(anecdotes, key = { _, a -> a.id }) { index, item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectStory(index) },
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
                                text = item.category,
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row {
                            IconButton(
                                onClick = { onSpeak(item) },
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
                                onClick = { onToggleFavorite(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (item.isFavorite) CoralWarning else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.title,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = item.protagonist,
                        color = AmberGold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.story,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 ${item.moralLesson}",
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
