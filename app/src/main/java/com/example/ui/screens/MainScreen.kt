package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.isActive
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.example.model.QuotesCatalog
import com.example.model.sampleAffirmations
import com.example.ui.theme.*
import com.example.util.HypnoticAmbientMusicManager
import com.example.viewmodel.OratoriaViewModel

data class InspirationStoryPreviewItem(
    val typeBadge: String,
    val quoteOrTipText: String,
    val authorOrSubtitle: String
)

enum class UniversalTipCategory(
    val chipLabel: String,
    val badgeLabel: String,
    val accentColor: Color,
    val gradientColors: List<Color>
) {
    ALL(
        chipLabel = "✨ Todos",
        badgeLabel = "CONSEJO UNIVERSAL",
        accentColor = Color(0xFFFDE047),
        gradientColors = listOf(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF3730A3))
    ),
    LEARNING(
        chipLabel = "🧠 Aprendizaje",
        badgeLabel = "APRENDIZAJE & FEYNMAN",
        accentColor = Color(0xFFD8B4FE),
        gradientColors = listOf(Color(0xFF1E1035), Color(0xFF3B0764), Color(0xFF5B21B6))
    ),
    AI_TECH(
        chipLabel = "🤖 IA & Tech",
        badgeLabel = "IA & PRODUCTIVIDAD",
        accentColor = Color(0xFF38BDF8),
        gradientColors = listOf(Color(0xFF0F172A), Color(0xFF0C4A6E), Color(0xFF0284C7))
    ),
    HABITS_BOOKS(
        chipLabel = "📚 Hábitos & Libros",
        badgeLabel = "MENTALIDAD & LIBROS",
        accentColor = Color(0xFFFBBF24),
        gradientColors = listOf(Color(0xFF271505), Color(0xFF78350F), Color(0xFFB45309))
    ),
    FINANCE_LEADERSHIP(
        chipLabel = "📈 Finanzas & Líder",
        badgeLabel = "FINANZAS, LÍDER & IDIOMAS",
        accentColor = Color(0xFF34D399),
        gradientColors = listOf(Color(0xFF042F2E), Color(0xFF065F46), Color(0xFF0D9488))
    )
}

data class UniversalDailyTip(
    val category: UniversalTipCategory,
    val title: String,
    val description: String,
    val actionStep: String,
    val icon: ImageVector
)

val universalDailyTips = listOf(
    // 1. APRENDIZAJE ACELERADO, MEMORIA Y MÉTODO FEYNMAN
    UniversalDailyTip(
        category = UniversalTipCategory.LEARNING,
        title = "Técnica Feynman de Simplificación",
        description = "Si no puedes explicarle un concepto complejo a un niño de 12 años usando una analogía cotidiana, aún no lo has comprendido a fondo.",
        actionStep = "Explica en voz alta en 30 segundos lo último que estudiaste sin usar tecnicismos.",
        icon = Icons.Default.Psychology
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.LEARNING,
        title = "Aprendizaje Inductivo: De la Escena a la Regla",
        description = "El cerebro humano retiene 3 veces más cuando primero observa un caso real o problema concreto y luego deduce el principio teórico.",
        actionStep = "Antes de memorizar una definición, busca un ejemplo de la vida diaria donde ocurra.",
        icon = Icons.Default.School
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.LEARNING,
        title = "Evocación Activa vs. Relectura Pasiva",
        description = "Subrayar y releer crea una ilusión de competencia. Cerrar el libro y esforzarte por recordar fortalece las conexiones neuronales.",
        actionStep = "Al terminar una página o video, escribe 3 ideas clave de memoria sin mirar la fuente.",
        icon = Icons.Default.AutoAwesome
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.LEARNING,
        title = "Repetición Espaciada Inteligente",
        description = "Repasar un conocimiento justo antes de olvidarlo (a las 24 horas, 3 días y 7 días) consolida la memoria a largo plazo con mínimo esfuerzo.",
        actionStep = "Dedica 5 minutos hoy a repasar un concepto que aprendiste hace dos días.",
        icon = Icons.Default.HistoryEdu
    ),

    // 2. INTELIGENCIA ARTIFICIAL, TECNOLOGÍA Y PRODUCTIVIDAD
    UniversalDailyTip(
        category = UniversalTipCategory.AI_TECH,
        title = "Fórmula de Prompt: Rol + Contexto + Formato",
        description = "La IA multiplica su precisión cuando le asignas un rol experto, le das contexto concreto de tu objetivo y defines cómo quieres la respuesta.",
        actionStep = "Añade «Actúa como experto en... y responde con pasos accionables» en tu próxima consulta.",
        icon = Icons.Default.RocketLaunch
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.AI_TECH,
        title = "De Consumidor a Creador con AI Studio",
        description = "No uses la IA solo para buscar datos; úsala para prototipar herramientas, automatizar flujos repetitivos y convertir tus apuntes en sistemas interactivos.",
        actionStep = "Transforma hoy un PDF, nota o video de YouTube en una lección práctica dentro de la app.",
        icon = Icons.Default.Memory
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.AI_TECH,
        title = "Iteración Socrática con IA",
        description = "En lugar de pedirle a la IA que haga todo el trabajo, pídele que critique tus ideas, detecte puntos ciegos y te haga preguntas desafiantes.",
        actionStep = "Pídele a la IA: «¿Qué objeciones o fallas encuentras en este plan que acabo de diseñar?».",
        icon = Icons.Default.TipsAndUpdates
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.AI_TECH,
        title = "Bloques de Enfoque Profundo (Deep Work)",
        description = "Cambiar de tarea cada 5 minutos reduce tu capacidad cognitiva hasta un 40%. La productividad real nace de bloques de 45 minutos sin distracciones.",
        actionStep = "Pon tu teléfono en modo enfoque y trabaja 45 minutos continuos en tu prioridad #1.",
        icon = Icons.Default.Timer
    ),

    // 3. MENTALIDAD, HÁBITOS, LIBROS Y FILOSOFÍA PRÁCTICA
    UniversalDailyTip(
        category = UniversalTipCategory.HABITS_BOOKS,
        title = "La Regla del 1% Diario (Hábitos Atómicos)",
        description = "Mejorar apenas un 1% cada día parece invisible en una semana, pero por efecto compuesto te vuelve 37 veces más capaz al final del año.",
        actionStep = "Reduce un hábito difícil a una versión de 2 minutos que no puedas postergar hoy.",
        icon = Icons.Default.Bolt
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.HABITS_BOOKS,
        title = "Dicotomía del Control Estoico",
        description = "La serenidad y la eficacia mental surgen de separar lo que depende de tus decisiones de aquello que está fuera de tu control directo.",
        actionStep = "Ante cualquier contratiempo hoy, pregúntate: «¿Qué parte de esto sí depende de mi acción?».",
        icon = Icons.Default.Balance
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.HABITS_BOOKS,
        title = "Leer para Aplicar, No para Acumular",
        description = "Un solo libro puesto en práctica transforma más tu vida que cincuenta libros leídos a toda prisa y olvidados en la estantería.",
        actionStep = "Elige una sola idea del último libro que leíste y aplícala en una decisión real hoy.",
        icon = Icons.Default.AutoStories
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.HABITS_BOOKS,
        title = "Identidad Antes que Metas",
        description = "Las metas definen un resultado temporal; la identidad define quién eres. No busques solo «leer un libro», conviértete en un pensador constante.",
        actionStep = "Completa la frase: «Hoy actuaré como el tipo de persona que siempre...».",
        icon = Icons.Default.SelfImprovement
    ),

    // 4. FINANZAS PERSONALES, LIDERAZGO E IDIOMAS
    UniversalDailyTip(
        category = UniversalTipCategory.FINANCE_LEADERSHIP,
        title = "Págate a Ti Mismo Primero",
        description = "La libertad financiera no depende solo de cuánto ganas, sino de separar tu porcentaje de ahorro e inversión antes de empezar a gastar.",
        actionStep = "Registra hoy tus ingresos y gastos en la sección de Finanzas y define tu meta mensual.",
        icon = Icons.Default.Savings
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.FINANCE_LEADERSHIP,
        title = "Inmersión Activa en Inglés (Shadowing)",
        description = "Para dominar un idioma no basta con traducir palabras; necesitas escuchar frases reales e imitar su ritmo, música y pronunciación en voz alta.",
        actionStep = "Practica 5 minutos en el Tutor de Inglés con IA repitiendo las oraciones en voz alta.",
        icon = Icons.Default.Language
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.FINANCE_LEADERSHIP,
        title = "Liderazgo por Empatía y Claridad",
        description = "Los grandes líderes no imponen autoridad; primero comprenden la necesidad genuina de su equipo o cliente y luego trazan una visión clara.",
        actionStep = "En tu próxima conversación importante, haz dos preguntas sinceras antes de dar tu opinión.",
        icon = Icons.Default.Groups
    ),
    UniversalDailyTip(
        category = UniversalTipCategory.FINANCE_LEADERSHIP,
        title = "El Valor del Interés Compuesto en tu Carrera",
        description = "Tanto el capital financiero como tu reputación y tus habilidades crecen exponencialmente cuando reinviertes en tu formación cada semana.",
        actionStep = "Invierte hoy 15 minutos en aprender una habilidad que aumente tu valor profesional.",
        icon = Icons.Default.TrendingUp
    )
)

data class FeatureItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
    val cardGradient: List<Color>,
    val iconBgColor: Color,
    val onClick: () -> Unit
)

data class HubCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val items: List<FeatureItem>,
    val doubleRowCarousel: Boolean = false,
    val customSplitIndex: Int? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: OratoriaViewModel,
    onNavigateToExercise: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    onNavigateToTechniques: () -> Unit,
    onNavigateToToxic: () -> Unit,
    onNavigateToAnecdotes: () -> Unit,
    onNavigateToLiveDebate: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToImpromptu: () -> Unit,
    onNavigateToPracticeList: () -> Unit,
    onNavigateToStageMovement: () -> Unit,
    onNavigateToFillerWords: () -> Unit,
    onNavigateToRhetoricalFigures: () -> Unit,
    onNavigateToOpeningClosing: () -> Unit,
    onNavigateToEsquivaMuletillas: () -> Unit,
    onNavigateToOratoryRunner: () -> Unit,
    onNavigateToLiveSpeechPractice: () -> Unit,
    onNavigateToCustomerServicePractice: () -> Unit,
    onNavigateToSalesPractice: () -> Unit,
    onNavigateToElGranImpostor: () -> Unit,
    onNavigateToQuotes: () -> Unit,
    onNavigateToCharades: () -> Unit,
    onNavigateToTongueTwisters: () -> Unit,
    onNavigateToTongueTwisterDuel: () -> Unit,
    onNavigateToBodyLanguage: () -> Unit,
    onNavigateToTongueTwisterOffline: () -> Unit,
    onNavigateToAudienceSimulator: () -> Unit,
    onNavigateToRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val isAmbientMusicEnabled by HypnoticAmbientMusicManager.isMusicEnabled.collectAsState()
    var selectedTab: Int? by remember { mutableStateOf(null) }
    var tipIndex by remember { mutableIntStateOf(0) }
    val currentTip = remember(tipIndex) {
        universalDailyTips[tipIndex % universalDailyTips.size]
    }

    // Vista previa combinada de frases, consejos y afirmaciones de Historias de Inspiración
    val inspirationPreviewList = remember {
        buildList {
            val topQuotes = QuotesCatalog.allQuotes.take(8)
            val topTips = recommendationsList.take(6)
            val topAffirmations = sampleAffirmations.take(4)
            val maxLen = maxOf(topQuotes.size, topTips.size, topAffirmations.size)
            for (i in 0 until maxLen) {
                if (i < topQuotes.size) {
                    val q = topQuotes[i]
                    add(
                        InspirationStoryPreviewItem(
                            typeBadge = "FRASE • ${q.category.uppercase()}",
                            quoteOrTipText = "«${q.text}»",
                            authorOrSubtitle = "${q.author} — ${q.usageTip}"
                        )
                    )
                }
                if (i < topTips.size) {
                    val t = topTips[i]
                    add(
                        InspirationStoryPreviewItem(
                            typeBadge = "CONSEJO • ${t.category.uppercase()}",
                            quoteOrTipText = "${t.title}: ${t.text}",
                            authorOrSubtitle = "${t.bookPrinciple} • Toca para abrir Historias de Inspiración"
                        )
                    )
                }
                if (i < topAffirmations.size) {
                    val a = topAffirmations[i]
                    add(
                        InspirationStoryPreviewItem(
                            typeBadge = "AFIRMACIÓN • ${a.category.uppercase()}",
                            quoteOrTipText = "«${a.text}»",
                            authorOrSubtitle = "Afirmación de Poder • Practícala en Historias de Inspiración"
                        )
                    )
                }
            }
        }
    }
    var storyPreviewIndex by remember { mutableIntStateOf(0) }
    val currentStoryPreview = remember(storyPreviewIndex, inspirationPreviewList) {
        inspirationPreviewList[storyPreviewIndex % inspirationPreviewList.size]
    }

    // Rotación automática cada 10 segundos
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(10_000L)
            tipIndex++
            storyPreviewIndex++
        }
    }

    BackHandler(enabled = selectedTab != null) {
        selectedTab = null
    }

    if (selectedTab != null) {
        when (selectedTab) {
            0 -> {
                TechniquesListScreen(
                    viewModel = viewModel,
                    onTechniqueClick = { technique ->
                        viewModel.startTechniquePractice(technique)
                    },
                    onToxicParticipantsClick = onNavigateToToxic,
                    onAnecdotesClick = onNavigateToAnecdotes,
                    onQuotesClick = onNavigateToQuotes,
                    onNavigateToQuiz = { onNavigateToRoute("lesson_content") },
                    onNavigateToRoute = onNavigateToRoute,
                    onBack = { selectedTab = null }
                )
            }
            1 -> {
                LiveSpeechesListScreen(
                    viewModel = viewModel,
                    onNavigateToLiveDebate = onNavigateToLiveDebate,
                    onNavigateToImpromptu = onNavigateToImpromptu,
                    onNavigateToPracticeList = onNavigateToPracticeList,
                    onNavigateToExercise = onNavigateToExercise,
                    onNavigateToToxicVideo = { onNavigateToRoute("toxic_video") },
                    onNavigateToLiveSpeechPractice = { onNavigateToRoute("live_speech_practice") },
                    onNavigateToCustomerServicePractice = { onNavigateToRoute("customer_service_practice") },
                    onNavigateToSalesPractice = { onNavigateToRoute("sales_practice") },
                    onNavigateToAisoLive = { onNavigateToRoute("aiso_live") },
                    onNavigateToBodyLanguage = { onNavigateToRoute("body_language") },
                    onNavigateToCoachAiso = { onNavigateToRoute("coach_aiso") }
                )
            }
            2 -> {
                GamesListScreen(
                    onStageMovementClick = onNavigateToStageMovement,
                    onFillerWordsClick = onNavigateToFillerWords,
                    onRhetoricalFiguresClick = onNavigateToRhetoricalFigures,
                    onOpeningClosingClick = onNavigateToOpeningClosing,
                    onEsquivaMuletillasClick = onNavigateToEsquivaMuletillas,
                    onElGranImpostorClick = onNavigateToElGranImpostor,
                    onCharadesClick = onNavigateToCharades,
                    onTongueTwistersClick = onNavigateToTongueTwisters,
                    onTongueTwisterDuelClick = onNavigateToTongueTwisterDuel,
                    onBodyLanguageClick = onNavigateToBodyLanguage,
                    onTongueTwisterOfflineClick = onNavigateToTongueTwisterOffline,
                    onAudienceSimulatorClick = onNavigateToAudienceSimulator,
                    onDictionPracticeClick = { onNavigateToRoute("diction_practice") },
                    onOratoryDefenseClick = { onNavigateToRoute("oratory_defense") },
                    onOratoryRunnerClick = onNavigateToOratoryRunner,
                    onOratoryMatchClick = { onNavigateToRoute("oratory_match") },
                    onCustomerServiceQuizClick = { onNavigateToRoute("customer_service_quiz") },
                    onBack = { selectedTab = null }
                )
            }
            3 -> QuotesScreen(onBack = { selectedTab = null }, showBackButton = true)
            4 -> com.example.ui.screens.english.EnglishLearningMainScreen(
                onNavigateToRoute = onNavigateToRoute,
                onBack = { selectedTab = null }
            )
            5 -> RecommendationsScreen(onBack = { selectedTab = null }, showBackButton = true)
            6 -> TimersListScreen(
                onNavigateToSpeechTimer = { onNavigateToRoute("speech_timer") },
                onNavigateToNormalTimer = { onNavigateToRoute("normal_timer") },
                onNavigateToDebateTimer = { onNavigateToRoute("debate_timer") },
                onBack = { selectedTab = null }
            )
            7 -> ToolsAndFinancesListScreen(
                onOpenTimers = { selectedTab = 6 },
                onNavigateToRoute = onNavigateToRoute,
                onBack = { selectedTab = null }
            )
            8 -> TongueTwistersHubScreen(
                onDynamicTongueTwistersClick = onNavigateToTongueTwisters,
                onTongueTwisterDuelClick = onNavigateToTongueTwisterDuel,
                onTongueTwisterOfflineClick = onNavigateToTongueTwisterOffline,
                onDictionPracticeClick = { onNavigateToRoute("diction_practice") },
                onBack = { selectedTab = null }
            )
        }
        return
    }

    // 6 Secciones principales organizadas a lo largo de la pantalla, con desplazamiento lateral en cada una (5-6 elementos por sección)
    val categories = remember {
        listOf(
            // 0. FUNCIONES DESTACADAS (CARRUSEL DOBLE)
            HubCategory(
                title = "Funciones Destacadas",
                subtitle = "Lo más potente de AISO IA a un toque",
                icon = Icons.Default.Star,
                accentColor = Color(0xFFD97706),
                doubleRowCarousel = true,
                customSplitIndex = 4,
                items = listOf(
                    // FILA SUPERIOR (4 tarjetas)
                    FeatureItem(
                        title = "Habla con AISO IA",
                        subtitle = "Habla en vivo manos libres: te sugiere y despliega lecciones con ejercicios sin cortar la llamada",
                        icon = Icons.Default.PhoneInTalk,
                        badge = "LLAMADA EN VIVO",
                        cardGradient = listOf(Color(0xFF0F172A), Color(0xFF4F46E5)),
                        iconBgColor = Color(0xFF10B981),
                        onClick = { onNavigateToRoute("aiso_copilot") }
                    ),
                    FeatureItem(
                        title = "Paso a Paso: Hazlo Posible",
                        subtitle = "Logra, repara o crea lo que quieras: AISO IA te guía en cada paso y revisa tu avance por foto",
                        icon = Icons.Default.Checklist,
                        badge = "PASO A PASO + FOTO IA",
                        cardGradient = listOf(Color(0xFF064E3B), Color(0xFF059669)),
                        iconBgColor = Color(0xFF34D399),
                        onClick = { onNavigateToRoute("step_by_step_guide") }
                    ),
                    FeatureItem(
                        title = "Creador de Diapositivas IA",
                        subtitle = "Diseña presentaciones profesionales 16:9 con imágenes y descárgalas en PDF",
                        icon = Icons.Default.Slideshow,
                        badge = "PDF + IMÁGENES IA",
                        cardGradient = listOf(Color(0xFF1E3A8A), Color(0xFF2563EB)),
                        iconBgColor = Color(0xFF60A5FA),
                        onClick = { onNavigateToRoute("slide_creator") }
                    ),
                    FeatureItem(
                        title = "Escanea y Aprende con AISO IA",
                        subtitle = "Convierte PDFs, fotos o apuntes en clases interactivas",
                        icon = Icons.Default.DocumentScanner,
                        badge = "FOTO / PDF + IA",
                        cardGradient = listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)),
                        iconBgColor = Color(0xFF38BDF8),
                        onClick = { onNavigateToRoute("scan_and_learn") }
                    ),
                    FeatureItem(
                        title = "De YouTube a Lección IA",
                        subtitle = "Pega cualquier enlace y conviértelo en una clase interactiva",
                        icon = Icons.Default.OndemandVideo,
                        badge = "YOUTUBE + IA",
                        cardGradient = listOf(Color(0xFF881337), Color(0xFFE11D48)),
                        iconBgColor = Color(0xFFFB7185),
                        onClick = { onNavigateToRoute("youtube_learn") }
                    ),
                    // FILA INFERIOR (5 tarjetas)
                    FeatureItem(
                        title = "Aprende Inglés con IA",
                        subtitle = "Dile qué quieres aprender hoy y practica con sonido, ejercicios y voz",
                        icon = Icons.Default.AutoAwesome,
                        badge = "IA + VOZ",
                        cardGradient = listOf(Color(0xFF065F46), Color(0xFF0D9488)),
                        iconBgColor = Color(0xFF34D399),
                        onClick = { onNavigateToRoute("ai_english_tutor") }
                    ),
                    FeatureItem(
                        title = "Historias de Inspiración",
                        subtitle = "Frases, afirmaciones y tips en formato Instagram",
                        icon = Icons.Default.FormatQuote,
                        badge = "STORY",
                        cardGradient = listOf(Color(0xFF831843), Color(0xFFBE185D)),
                        iconBgColor = Color(0xFFF472B6),
                        onClick = { onNavigateToQuotes() }
                    ),
                    FeatureItem(
                        title = "Aprende sobre IA",
                        subtitle = "Domina AI Studio para crear apps, sitios web y herramientas a tu medida",
                        icon = Icons.Default.RocketLaunch,
                        badge = "AI STUDIO",
                        cardGradient = listOf(Color(0xFF0F172A), Color(0xFF0284C7)),
                        iconBgColor = Color(0xFF38BDF8),
                        onClick = { onNavigateToRoute("ai_mastery") }
                    ),
                    FeatureItem(
                        title = "Aprende lo que sea",
                        subtitle = "La mejor herramienta educativa de la historia",
                        icon = Icons.Default.Psychology,
                        badge = "INDUCTIVO IA",
                        cardGradient = listOf(Color(0xFF3B0764), Color(0xFF6D28D9)),
                        iconBgColor = Color(0xFFC084FC),
                        onClick = { onNavigateToRoute("ai_learn_anything") }
                    ),
                    FeatureItem(
                        title = "AISO IA Tutor de Oratoria",
                        subtitle = "Crea discursos, corrige textos y resuelve dudas al instante",
                        icon = Icons.Default.AutoAwesome,
                        badge = "IA PRO",
                        cardGradient = listOf(Color(0xFF78350F), Color(0xFFB45309)),
                        iconBgColor = Color(0xFFFBBF24),
                        onClick = { onNavigateToRoute("aiso_chat") }
                    )
                )
            ),

            // 1. APRENDER & FORMACIÓN TEÓRICA
            HubCategory(
                title = "1. Academia & Formación",
                subtitle = "Metodología del libro 'Los secretos del orador exitoso'",
                icon = Icons.Default.School,
                accentColor = Color(0xFF4338CA),
                doubleRowCarousel = true,
                items = listOf(
                    FeatureItem(
                        title = "Los secretos del orador exitoso",
                        subtitle = "Guía práctica de oratoria y ejercicios interactivos (22 págs.)",
                        icon = Icons.Default.MenuBook,
                        badge = "GUÍA AISO",
                        cardGradient = listOf(Color(0xFF1B2B40), Color(0xFF2B5B6C)),
                        iconBgColor = Color(0xFF38BDF8),
                        onClick = { onNavigateToRoute("aiso_clarity_guide") }
                    ),
                    FeatureItem(
                        title = "Geopolítica en Primera Persona",
                        subtitle = "Ponte en los zapatos del poder y entiende los conflictos globales",
                        icon = Icons.Default.Public,
                        badge = "SIMULADOR IA",
                        cardGradient = listOf(Color(0xFF0F172A), Color(0xFF1E3A8A)),
                        iconBgColor = Color(0xFFF59E0B),
                        onClick = { onNavigateToRoute("geopolitics") }
                    ),
                    FeatureItem(
                        title = "Vive el Libro",
                        subtitle = "Convierte cualquier libro en práctica real con IA",
                        icon = Icons.Default.AutoStories,
                        badge = "LIBROS + IA",
                        cardGradient = listOf(Color(0xFF78350F), Color(0xFFB45309)),
                        iconBgColor = Color(0xFFFBBF24),
                        onClick = { onNavigateToRoute("live_the_book") }
                    ),
                    FeatureItem(
                        title = "Entrevista a la Historia",
                        subtitle = "Conversa con mentes maestras y resuelve sus dilemas",
                        icon = Icons.Default.AccountBalance,
                        badge = "HISTORIA VIVA",
                        cardGradient = listOf(Color(0xFF451A03), Color(0xFFB45309)),
                        iconBgColor = Color(0xFFFBBF24),
                        onClick = { onNavigateToRoute("history_interview") }
                    ),
                    FeatureItem(
                        title = "Taller de Oratoria",
                        subtitle = "Ruta de aprendizaje guiada paso a paso por módulos",
                        icon = Icons.Default.AutoFixHigh,
                        badge = "CURSO",
                        cardGradient = listOf(Color(0xFF312E81), Color(0xFF4338CA)),
                        iconBgColor = Color(0xFF818CF8),
                        onClick = { selectedTab = 0 }
                    ),
                    FeatureItem(
                        title = "Guía Paso a Paso (11 Fases)",
                        subtitle = "Desde la preparación psicológica hasta los aplausos",
                        icon = Icons.Default.MenuBook,
                        badge = null,
                        cardGradient = listOf(Color(0xFF065F46), Color(0xFF059669)),
                        iconBgColor = Color(0xFF34D399),
                        onClick = { onNavigateToRoute("public_speaking_guide") }
                    ),
                    FeatureItem(
                        title = "Cultura General",
                        subtitle = "Referencias de historia y ciencia para nutrir tus ideas",
                        icon = Icons.Default.LocalLibrary,
                        badge = null,
                        cardGradient = listOf(Color(0xFF1E3A8A), Color(0xFF2563EB)),
                        iconBgColor = Color(0xFF60A5FA),
                        onClick = { onNavigateToRoute("general_culture") }
                    ),
                    FeatureItem(
                        title = "Oratoria en Inglés",
                        subtitle = "Presentaciones internacionales y dicción en inglés",
                        icon = Icons.Default.Language,
                        badge = null,
                        cardGradient = listOf(Color(0xFF581C87), Color(0xFF7C3AED)),
                        iconBgColor = Color(0xFFA78BFA),
                        onClick = { selectedTab = 4 }
                    ),
                    FeatureItem(
                        title = "Simulador de Audiencias",
                        subtitle = "Preguntas difíciles con voz (Ernesto, Susana y Nicanor)",
                        icon = Icons.Default.Groups,
                        badge = "CON VOZ",
                        cardGradient = listOf(Color(0xFF0F766E), Color(0xFF0D9488)),
                        iconBgColor = Color(0xFF2DD4BF),
                        onClick = { onNavigateToAudienceSimulator() }
                    ),
                    FeatureItem(
                        title = "Participantes Tóxicos",
                        subtitle = "Identifica a Ernesto el Erudito y Susana la Sniper",
                        icon = Icons.Default.PersonOff,
                        badge = null,
                        cardGradient = listOf(Color(0xFF991B1B), Color(0xFFB91C1C)),
                        iconBgColor = Color(0xFFF87171),
                        onClick = { onNavigateToToxic() }
                    ),
                    FeatureItem(
                        title = "Respiración y Ritual Vocal",
                        subtitle = "Caja 4x4, diafragmática y calentamiento pre-escenario 2 min",
                        icon = Icons.Default.Air,
                        badge = "3 MODOS",
                        cardGradient = listOf(Color(0xFF075985), Color(0xFF0284C7)),
                        iconBgColor = Color(0xFF38BDF8),
                        onClick = { onNavigateToRoute("breathing_exercise") }
                    ),
                    FeatureItem(
                        title = "Gimnasia Vocal & Dicción",
                        subtitle = "Técnica del lápiz y proyección clara de sílabas",
                        icon = Icons.Default.VolumeUp,
                        badge = null,
                        cardGradient = listOf(Color(0xFF1E40AF), Color(0xFF1D4ED8)),
                        iconBgColor = Color(0xFF60A5FA),
                        onClick = { onNavigateToRoute("diction_practice") }
                    ),
                    FeatureItem(
                        title = "Trabalenguas",
                        subtitle = "Dinámicos, Duelo a Contrarreloj y Modo Offline en un solo lugar",
                        icon = Icons.Default.GraphicEq,
                        badge = "3 MODOS",
                        cardGradient = listOf(Color(0xFF6B21A8), Color(0xFF9333EA)),
                        iconBgColor = Color(0xFFC084FC),
                        onClick = { selectedTab = 8 }
                    ),
                    FeatureItem(
                        title = "Análisis de Discursos",
                        subtitle = "Escucha hasta 10 min y transcribe en versión editorial con correcciones",
                        icon = Icons.Default.Mic,
                        badge = "EDITORIAL",
                        cardGradient = listOf(Color(0xFF065F46), Color(0xFF047857)),
                        iconBgColor = Color(0xFF34D399),
                        onClick = { onNavigateToRoute("speech_analysis") }
                    )
                )
            ),

            // 2. ENTRENAMIENTO EN VIVO & IA
            HubCategory(
                title = "2. Práctica en Vivo & IA",
                subtitle = "Cámara frontal, visión artificial y coaching",
                icon = Icons.Default.Videocam,
                accentColor = Color(0xFFE11D48),
                items = listOf(
                    FeatureItem(
                        title = "Coach AISO",
                        subtitle = "Un guía, mentor y amigo",
                        icon = Icons.Default.SelfImprovement,
                        badge = "ESCUCHA & EMPATÍA",
                        cardGradient = listOf(Color(0xFF0F766E), Color(0xFF0D9488)),
                        iconBgColor = Color(0xFF2DD4BF),
                        onClick = { onNavigateToRoute("coach_aiso") }
                    ),
                    FeatureItem(
                        title = "AISO Live + Teleprompter",
                        subtitle = "Cámara, teleprompter bajo lente, PPM y detector de muletillas",
                        icon = Icons.Default.Videocam,
                        badge = "TELEPROMPTER",
                        cardGradient = listOf(Color(0xFF881337), Color(0xFFBE123C)),
                        iconBgColor = Color(0xFFFB7185),
                        onClick = { onNavigateToRoute("aiso_live") }
                    ),
                    FeatureItem(
                        title = "Espejo Corporal 180°",
                        subtitle = "Entrena postura de poder y columna de oro",
                        icon = Icons.Default.AccessibilityNew,
                        badge = null,
                        cardGradient = listOf(Color(0xFF0369A1), Color(0xFF0284C7)),
                        iconBgColor = Color(0xFF38BDF8),
                        onClick = { onNavigateToBodyLanguage() }
                    ),
                    FeatureItem(
                        title = "Debate en Vivo",
                        subtitle = "Defiende tu postura contra un público interactivo",
                        icon = Icons.Default.Forum,
                        badge = null,
                        cardGradient = listOf(Color(0xFF581C87), Color(0xFF7E22CE)),
                        iconBgColor = Color(0xFFA855F7),
                        onClick = { onNavigateToLiveDebate() }
                    ),
                    FeatureItem(
                        title = "Discurso Improvisado",
                        subtitle = "Temas al azar y medición de agilidad mental",
                        icon = Icons.Default.Campaign,
                        badge = null,
                        cardGradient = listOf(Color(0xFF9A3412), Color(0xFFC2410C)),
                        iconBgColor = Color(0xFFFB923C),
                        onClick = { onNavigateToImpromptu() }
                    ),
                    FeatureItem(
                        title = "Público Tóxico",
                        subtitle = "Simulador de interrupciones y objeciones difíciles",
                        icon = Icons.Default.Shield,
                        badge = null,
                        cardGradient = listOf(Color(0xFF991B1B), Color(0xFFDC2626)),
                        iconBgColor = Color(0xFFF87171),
                        onClick = { onNavigateToRoute("toxic_video") }
                    )
                )
            ),

            // 3. INSPIRACIÓN & HISTORIAS
            HubCategory(
                title = "3. Inspiración & Historias",
                subtitle = "Historias visuales, afirmaciones y discursos",
                icon = Icons.Default.FormatQuote,
                accentColor = Color(0xFFD97706),
                items = listOf(
                    FeatureItem(
                        title = "Historias de Inspiración",
                        subtitle = "Frases, afirmaciones y tips en formato Instagram",
                        icon = Icons.Default.FormatQuote,
                        badge = "STORY",
                        cardGradient = listOf(Color(0xFF831843), Color(0xFFBE185D)),
                        iconBgColor = Color(0xFFF472B6),
                        onClick = { onNavigateToQuotes() }
                    ),
                    FeatureItem(
                        title = "Afirmaciones con Voz",
                        subtitle = "Practica frente al micrófono para fortalecer convicción",
                        icon = Icons.Default.Mic,
                        badge = "MICRÓFONO",
                        cardGradient = listOf(Color(0xFF4C1D95), Color(0xFF6D28D9)),
                        iconBgColor = Color(0xFFA78BFA),
                        onClick = { onNavigateToRoute("affirmations_list") }
                    ),
                    FeatureItem(
                        title = "Discursos Históricos",
                        subtitle = "Aprende de Martin Luther King Jr., Steve Jobs y Churchill",
                        icon = Icons.Default.HistoryEdu,
                        badge = null,
                        cardGradient = listOf(Color(0xFF1E293B), Color(0xFF334155)),
                        iconBgColor = Color(0xFF94A3B8),
                        onClick = { onNavigateToRoute("historical_speeches_list") }
                    ),
                    FeatureItem(
                        title = "Poemas & Declamación",
                        subtitle = "Textos poéticos para modular ritmo y cadencia vocal",
                        icon = Icons.Default.LibraryBooks,
                        badge = null,
                        cardGradient = listOf(Color(0xFF1E1B4B), Color(0xFF4338CA)),
                        iconBgColor = Color(0xFF818CF8),
                        onClick = { onNavigateToRoute("poems_list") }
                    ),
                    FeatureItem(
                        title = "Anecdotario Escénico",
                        subtitle = "Casos reales y lecciones aprendidas de oradores",
                        icon = Icons.Default.MenuBook,
                        badge = null,
                        cardGradient = listOf(Color(0xFF134E4A), Color(0xFF0F766E)),
                        iconBgColor = Color(0xFF2DD4BF),
                        onClick = { onNavigateToAnecdotes() }
                    ),
                    FeatureItem(
                        title = "Tips de Oratoria",
                        subtitle = "Consejos rápidos para inicio, cuerpo y remate",
                        icon = Icons.Default.Lightbulb,
                        badge = null,
                        cardGradient = listOf(Color(0xFF713F12), Color(0xFFA16207)),
                        iconBgColor = Color(0xFFFACC15),
                        onClick = { selectedTab = 5 }
                    )
                )
            )
        )
    }

    val verticalListState = rememberLazyListState()

    // Solo se mueve la sección que se ubique en el centro de la pantalla al hacer scroll
    val activeCategoryIndex by remember {
        derivedStateOf {
            val layoutInfo = verticalListState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty() || categories.isEmpty()) return@derivedStateOf 0

            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2

            // Los items 0 y 1 corresponden al Banner y Consejo del Día. Los items >= 2 son las categorías
            val categoryItems = visibleItems.filter { it.index >= 2 }
            if (categoryItems.isEmpty()) return@derivedStateOf 0

            val closest = categoryItems.minByOrNull { item ->
                val itemCenter = item.offset + (item.size / 2)
                kotlin.math.abs(itemCenter - viewportCenter)
            }

            (closest?.index?.minus(2))?.coerceIn(0, (categories.size - 1).coerceAtLeast(0)) ?: 0
        }
    }

    Scaffold(
        containerColor = LightAppBackground,
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Título / Marca
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "AISO",
                            fontSize = 24.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                            color = DarkTextTitle,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFEEF2FF),
                            border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                        ) {
                            Text(
                                text = "IA",
                                color = Color(0xFF4338CA),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Acciones a la Derecha: Botón Destacado de AISO IA + Sonido Ambiental
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // BOTÓN DE ACCESO DIRECTO A LA IA - RESALTADO Y 100% VISIBLE
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF4338CA),
                            shadowElevation = 4.dp,
                            border = BorderStroke(1.5.dp, Color(0xFF818CF8)),
                            modifier = Modifier
                                .testTag("top_btn_aiso_ia")
                                .clickable { onNavigateToRoute("aiso_smart_launcher") }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AISO IA",
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "AISO IA",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Botón de Sonido Ambiental Hipnótico & Relajante (Activar / Desactivar)
                        Surface(
                            shape = CircleShape,
                            color = if (isAmbientMusicEnabled) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.2.dp,
                                if (isAmbientMusicEnabled) Color(0xFF10B981) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("top_btn_ambient_music_toggle")
                                .clickable {
                                    val enabled = HypnoticAmbientMusicManager.toggleMusic(context)
                                    val msg = if (enabled) {
                                        "🎵 Música hipnótica relajante activada"
                                    } else {
                                        "🔇 Música ambiental desactivada"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isAmbientMusicEnabled) {
                                        Icons.Default.VolumeUp
                                    } else {
                                        Icons.Default.VolumeOff
                                    },
                                    contentDescription = if (isAmbientMusicEnabled) {
                                        "Desactivar música ambiental"
                                    } else {
                                        "Activar música ambiental"
                                    },
                                    tint = if (isAmbientMusicEnabled) Color(0xFF059669) else Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = verticalListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. VISTA PREVIA DE HISTORIAS DE INSPIRACIÓN (TAMAÑO EQUILIBRADO + ACCESO DIRECTO)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, Color(0xFFF472B6).copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("inspiration_stories_preview_card")
                            .clickable { onNavigateToQuotes() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF500724), Color(0xFF831843), Color(0xFFBE185D))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color(0xFFF9A8D4)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FormatQuote,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE047),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            AnimatedContent(
                                targetState = currentStoryPreview,
                                transitionSpec = {
                                    (fadeIn() + slideInVertically { height -> height / 2 })
                                        .togetherWith(fadeOut() + slideOutVertically { height -> -height / 2 })
                                },
                                label = "InspirationStoryPreviewAnimation",
                                modifier = Modifier.weight(1f)
                            ) { storyItem ->
                                Text(
                                    text = storyItem.quoteOrTipText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    lineHeight = 17.5.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .clickable { storyPreviewIndex++ }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Siguiente frase o consejo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Abrir Historias de Inspiración",
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. BANNER PRINCIPAL DESTACADO: APRENDE LO QUE SEA + TUTOR AISO IA
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val infiniteTopics = remember {
                        listOf(
                            "🔬 Ciencia",
                            "💼 Negocios",
                            "⚖️ Leyes",
                            "🏛️ Historia",
                            "💻 Programación",
                            "🩺 Medicina",
                            "📈 Finanzas",
                            "🧠 Psicología",
                            "🤖 Inteligencia Artificial",
                            "🌎 Geopolítica",
                            "📚 Filosofía",
                            "🎨 Arte & Diseño",
                            "🗣️ Idiomas",
                            "📐 Matemáticas",
                            "🚀 Marketing",
                            "🎵 Música",
                            "⚡ Productividad",
                            "🎙️ Oratoria"
                        )
                    }
                    val topicsLoopState = rememberLazyListState()
                    LaunchedEffect(Unit) {
                        while (isActive) {
                            if (!topicsLoopState.isScrollInProgress) {
                                topicsLoopState.dispatchRawDelta(1.3f)
                            }
                            kotlinx.coroutines.delay(20L)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("top_banner_learn_anything")
                            .clickable { onNavigateToRoute("ai_learn_anything") }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFF4338CA))
                                    )
                                )
                                .padding(vertical = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                // 1. PARTE SUPERIOR: TEXTO CORTO SIMPLIFICADO
                                Text(
                                    text = "Escribe cualquier tema, crea lecciones interactivas, tutor de IA y práctica",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFDE047),
                                    lineHeight = 14.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )

                                // 2. PARTE MEDIA: APRENDE LO QUE SEA + SUBTÍTULO + BOTÓN APRENDER
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.18f))
                                                .border(1.dp, Color(0xFFFDE047), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Psychology,
                                                contentDescription = null,
                                                tint = Color(0xFFFDE047),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "Aprende lo que sea",
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = Color(0xFFFDE047)
                                                ) {
                                                    Text(
                                                        text = "IA",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color(0xFF1E1B4B),
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "La mejor herramienta educativa de la historia",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFDDD6FE),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White,
                                        shadowElevation = 1.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Aprender",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF5B21B6),
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = Color(0xFF5B21B6),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }

                                // 3. PARTE INFERIOR: BOTONES DE TEMAS EN LOOP INFINITO
                                LazyRow(
                                    state = topicsLoopState,
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(count = Int.MAX_VALUE) { index ->
                                        val topicBadge = infiniteTopics[index % infiniteTopics.size]
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.White.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                            modifier = Modifier.clickable { onNavigateToRoute("ai_learn_anything") }
                                        ) {
                                            Text(
                                                text = topicBadge,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // BANNER DE PASO A PASO: APRENDE A HACER CUALQUIER COSA (DEBAJO DE APRENDE LO QUE SEA)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("top_banner_step_by_step")
                            .clickable { onNavigateToRoute("step_by_step_guide") }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF059669))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(1.dp, Color(0xFF6EE7B7), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Checklist,
                                            contentDescription = null,
                                            tint = Color(0xFFA7F3D0),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Paso a Paso: Hazlo Posible",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Logra, repara o crea lo que sea con guía interactiva y revisión por foto",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFD1FAE5),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    shadowElevation = 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Iniciar",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF065F46),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = Color(0xFF065F46),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // BANNER DE CREADOR DE DIAPOSITIVAS IA (PDF + IMÁGENES)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("top_banner_slide_creator")
                            .clickable { onNavigateToRoute("slide_creator") }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF1E3A8A), Color(0xFF1D4ED8), Color(0xFF2563EB))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(1.dp, Color(0xFF93C5FD), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Slideshow,
                                            contentDescription = null,
                                            tint = Color(0xFFDBEAFE),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Creador de Diapositivas IA",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Presentaciones profesionales con imágenes listas para descargar en PDF",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFDBEAFE),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    shadowElevation = 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Crear PDF",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1D4ED8),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = Color(0xFF1D4ED8),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable { onNavigateToRoute("aiso_chat") }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF312E81), Color(0xFF4338CA), Color(0xFF4F46E5))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .border(1.dp, Color(0xFFFDE047), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE047),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "AISO IA Tutor de Oratoria",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFFDE047)
                                        ) {
                                            Text(
                                                text = "PRO",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF1E1B4B),
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Tu mentor de oratoria y discursos al instante",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Chatear",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4338CA),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF4338CA),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                    }

                    // BANNER DE APRENDE INGLÉS CON IA ABAJO DE TUTOR AISO IA
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("top_banner_english_ai")
                            .clickable { onNavigateToRoute("ai_english_tutor") }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF0D9488))
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(1.dp, Color(0xFF6EE7B7), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = null,
                                            tint = Color(0xFF6EE7B7),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Aprende Inglés con IA",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFF6EE7B7)
                                            ) {
                                                Text(
                                                    text = "IA + VOZ",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF064E3B),
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Ejercicios con respuesta, sonido interactivo y pronunciación",
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.9f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    shadowElevation = 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Practicar",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857),
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = Color(0xFF047857),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ACCESOS COMPACTOS CON ICONO: LLAMADA AISO & ESCANEA Y APRENDE (DEBAJO DE APRENDE INGLÉS)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Llamada AISO
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("compact_icon_btn_aiso_call")
                                .clickable { onNavigateToRoute("aiso_copilot") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0F172A), Color(0xFF312E81), Color(0xFF4F46E5))
                                        )
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.Black.copy(alpha = 0.25f),
                                        border = BorderStroke(0.8.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.PhoneInTalk,
                                                contentDescription = "Habla con AISO IA",
                                                tint = Color(0xFF34D399),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Habla con AISO IA",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f)
                                            .basicMarquee(iterations = Int.MAX_VALUE)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Ir a Habla con AISO IA",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // 2. Escanea y Aprende
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("compact_icon_btn_scan_learn")
                                .clickable { onNavigateToRoute("scan_and_learn") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0C4A6E), Color(0xFF0284C7))
                                        )
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.Black.copy(alpha = 0.25f),
                                        border = BorderStroke(0.8.dp, Color(0xFF7DD3FC).copy(alpha = 0.7f)),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.DocumentScanner,
                                                contentDescription = "Escanea y Aprende",
                                                tint = Color(0xFF7DD3FC),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Escanea y Aprende",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f)
                                            .basicMarquee(iterations = Int.MAX_VALUE)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Ir a Escanea y Aprende",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    // FILA INFERIOR DE ACCESOS RÁPIDOS: DE YOUTUBE A LECCIÓN + GUÍA DE ORATORIA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. YouTube a Lección
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("compact_icon_btn_youtube_learn")
                                .clickable { onNavigateToRoute("youtube_learn") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF881337), Color(0xFFE11D48))
                                        )
                                    )
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.Black.copy(alpha = 0.25f),
                                        border = BorderStroke(0.8.dp, Color(0xFFFB7185).copy(alpha = 0.7f)),
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.OndemandVideo,
                                                contentDescription = "YouTube a Lección",
                                                tint = Color(0xFFFB7185),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "YouTube a Lección",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Ir a YouTube a Lección",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        // 2. Guía de Oratoria
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            shadowElevation = 3.dp,
                            border = BorderStroke(1.dp, Color(0xFFC084FC).copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("compact_icon_btn_oratory_guide")
                                .clickable { onNavigateToRoute("aiso_clarity_guide") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF4C1D95), Color(0xFF7C3AED))
                                        )
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.Black.copy(alpha = 0.25f),
                                        border = BorderStroke(0.8.dp, Color(0xFFC084FC).copy(alpha = 0.7f)),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = "Guía de Oratoria",
                                                tint = Color(0xFFE9D5FF),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Guía de Oratoria",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f)
                                            .basicMarquee(iterations = Int.MAX_VALUE)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Ir a Guía de Oratoria",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    // SECCIÓN "HERRAMIENTAS" EN CUADRÍCULA 2x2 COMPACTA Y DELGADA (SOLO ICONO ILUMINADO Y TÍTULO)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Construction,
                                contentDescription = null,
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Herramientas",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = DarkTextTitle
                            )
                        }

                        data class QuickToolShortcut(
                            val title: String,
                            val icon: ImageVector,
                            val accentColor: Color,
                            val gradientColors: List<Color>,
                            val onClick: () -> Unit
                        )

                        val quickTools = listOf(
                            QuickToolShortcut(
                                title = "Finanzas",
                                icon = Icons.Default.AttachMoney,
                                accentColor = Color(0xFF34D399),
                                gradientColors = listOf(Color(0xFF064E3B), Color(0xFF059669)),
                                onClick = { onNavigateToRoute("finances") }
                            ),
                            QuickToolShortcut(
                                title = "Cronómetro",
                                icon = Icons.Default.Timer,
                                accentColor = Color(0xFFFDE047),
                                gradientColors = listOf(Color(0xFF78350F), Color(0xFFD97706)),
                                onClick = { selectedTab = 6 }
                            ),
                            QuickToolShortcut(
                                title = "Notas IA",
                                icon = Icons.Default.EditNote,
                                accentColor = Color(0xFFC4B5FD),
                                gradientColors = listOf(Color(0xFF1E1B4B), Color(0xFF4F46E5)),
                                onClick = { onNavigateToRoute("ai_notes") }
                            ),
                            QuickToolShortcut(
                                title = "Calculadora",
                                icon = Icons.Default.Calculate,
                                accentColor = Color(0xFF7DD3FC),
                                gradientColors = listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)),
                                onClick = { onNavigateToRoute("calculator") }
                            )
                        )

                        // Cuadrícula 2x2 compacta y delgada solo con icono iluminado y título
                        quickTools.chunked(2).forEach { rowTools ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTools.forEach { tool ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        shadowElevation = 3.dp,
                                        border = BorderStroke(1.dp, tool.accentColor.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clickable(onClick = tool.onClick)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.horizontalGradient(tool.gradientColors))
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = Color.Black.copy(alpha = 0.25f),
                                                    border = BorderStroke(0.8.dp, tool.accentColor.copy(alpha = 0.65f)),
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = tool.icon,
                                                            contentDescription = tool.title,
                                                            tint = tool.accentColor,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = tool.title,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                                )
                                            }

                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = "Ir a ${tool.title}",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. SECCIONES EN CARRUSEL - SOLO SE DESPLAZA LA QUE ESTÉ CENTRADA EN PANTALLA
            itemsIndexed(categories) { index, category ->
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    AutoScrollingCategorySection(
                        category = category,
                        isAutoScrolling = (activeCategoryIndex == index)
                    )

                    // BARRA CON CONSEJOS DEL DÍA JUSTO DESPUÉS DE FUNCIONES DESTACADAS (index == 0)
                    if (index == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("universal_daily_tip_card")
                                    .clickable { tipIndex++ }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF0A192F), Color(0xFF0C4A6E), Color(0xFF0284C7))
                                            )
                                        )
                                        .padding(horizontal = 16.dp, vertical = 16.dp)
                                ) {
                                    AnimatedContent(
                                        targetState = currentTip,
                                        transitionSpec = {
                                            (fadeIn() + slideInVertically { height -> height / 2 })
                                                .togetherWith(fadeOut() + slideOutVertically { height -> -height / 2 })
                                        },
                                        label = "UniversalDailyTipAnimation"
                                    ) { tip ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0xFF38BDF8).copy(alpha = 0.22f))
                                                    .border(1.dp, Color(0xFF7DD3FC), RoundedCornerShape(14.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = tip.icon,
                                                    contentDescription = null,
                                                    tint = Color(0xFF7DD3FC),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(14.dp))

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = "CONSEJO DEL DÍA • ${tip.title}",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF7DD3FC),
                                                    lineHeight = 18.sp
                                                )
                                                Text(
                                                    text = tip.description,
                                                    fontSize = 13.5.sp,
                                                    color = Color.White.copy(alpha = 0.96f),
                                                    lineHeight = 19.sp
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

            // 4. ACCESOS DIRECTOS INFERIORES A LAS SECCIONES COMPLETAS DE JUEGOS Y HERRAMIENTAS
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Botón para abrir la sección con todos los Juegos & Dinámicas
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.2.dp, Color(0xFFC084FC).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bottom_btn_all_games")
                            .clickable { selectedTab = 2 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFF7C3AED))
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .border(1.dp, Color(0xFFE9D5FF), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SportsEsports,
                                        contentDescription = "Juegos & Dinámicas",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "4. Juegos & Dinámicas",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Entrar a la sala con todos los juegos y retos escénicos",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Abrir",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF5B21B6)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF5B21B6),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Botón para abrir la sección con todas las Herramientas & Finanzas
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.2.dp, Color(0xFF5EEAD4).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bottom_btn_all_tools")
                            .clickable { selectedTab = 7 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF0D9488))
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.18f))
                                        .border(1.dp, Color(0xFF99F6E4), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Construction,
                                        contentDescription = "Herramientas & Finanzas",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "5. Herramientas & Finanzas",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Cronómetros, Mis Discursos, Notas IA y Diccionario",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Abrir",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0F766E)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF0F766E),
                                        modifier = Modifier.size(14.dp)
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

@Composable
fun AutoScrollingCategorySection(
    category: HubCategory,
    isAutoScrolling: Boolean
) {
    val listStateTop = rememberLazyListState()
    val listStateBottom = rememberLazyListState()

    val splitIndex = remember(category.items.size, category.doubleRowCarousel, category.customSplitIndex) {
        if (category.doubleRowCarousel && category.items.size > 1) {
            category.customSplitIndex ?: ((category.items.size + 1) / 2)
        } else {
            category.items.size
        }
    }
    val topItems = remember(category.items, splitIndex) {
        category.items.take(splitIndex)
    }
    val bottomItems = remember(category.items, splitIndex) {
        if (category.doubleRowCarousel) category.items.drop(splitIndex) else emptyList()
    }

    // Desplazamiento lateral suave y continuo SOLAMENTE cuando esta sección está centrada
    LaunchedEffect(isAutoScrolling, category.doubleRowCarousel) {
        if (!isAutoScrolling) return@LaunchedEffect

        // Pausa breve para estabilizar tras el desplazamiento vertical
        kotlinx.coroutines.delay(300L)
        var movingForwardTop = true
        var movingForwardBottom = true

        while (isActive && isAutoScrolling) {
            if (!listStateTop.isScrollInProgress) {
                if (movingForwardTop) {
                    if (listStateTop.canScrollForward) {
                        listStateTop.dispatchRawDelta(2.5f)
                    } else if (listStateTop.canScrollBackward) {
                        kotlinx.coroutines.delay(1400L)
                        movingForwardTop = false
                    }
                } else {
                    if (listStateTop.canScrollBackward) {
                        listStateTop.dispatchRawDelta(-2.5f)
                    } else if (listStateTop.canScrollForward) {
                        kotlinx.coroutines.delay(1400L)
                        movingForwardTop = true
                    }
                }
            }

            if (category.doubleRowCarousel && bottomItems.isNotEmpty() && !listStateBottom.isScrollInProgress) {
                if (movingForwardBottom) {
                    if (listStateBottom.canScrollForward) {
                        listStateBottom.dispatchRawDelta(2.2f)
                    } else if (listStateBottom.canScrollBackward) {
                        movingForwardBottom = false
                    }
                } else {
                    if (listStateBottom.canScrollBackward) {
                        listStateBottom.dispatchRawDelta(-2.2f)
                    } else if (listStateBottom.canScrollForward) {
                        movingForwardBottom = true
                    }
                }
            }

            kotlinx.coroutines.delay(20L)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Encabezado de la Sección
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(category.accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = category.accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextTitle
                )
                Text(
                    text = category.subtitle,
                    fontSize = 12.sp,
                    color = DarkTextSubtitle
                )
            }

            if (isAutoScrolling) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = category.accentColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, category.accentColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(category.accentColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "En foco",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = category.accentColor
                        )
                    }
                }
            } else {
                Text(
                    text = "Desliza →",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkTextSubtitle.copy(alpha = 0.7f)
                )
            }
        }

        // Carrusel 1 (Superior) con Desplazamiento Lateral Automático y Manual
        LazyRow(
            state = listStateTop,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(topItems) { item ->
                HorizontalScrollCard(item = item)
            }
        }

        // Carrusel 2 (Inferior) cuando la sección es de doble altura (Academia & Formación)
        if (category.doubleRowCarousel && bottomItems.isNotEmpty()) {
            LazyRow(
                state = listStateBottom,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(bottomItems) { item ->
                    HorizontalScrollCard(item = item)
                }
            }
        }
    }
}

@Composable
fun HorizontalScrollCard(
    item: FeatureItem
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
            .width(280.dp) // Ancho cómodo y espacioso que permite leer bien sin amontonar
            .height(140.dp)
            .clickable(onClick = item.onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(item.cardGradient))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Icono Grande y Destacado
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(item.iconBgColor.copy(alpha = 0.35f))
                            .border(1.2.dp, item.iconBgColor, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    if (item.badge != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = item.badge,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = "Abrir",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = item.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.subtitle,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsAndFinancesListScreen(
    onOpenTimers: () -> Unit,
    onNavigateToRoute: (String) -> Unit,
    onBack: () -> Unit
) {
    val allTools = remember {
        listOf(
            FeatureItem(
                title = "Cronómetros Oficiales",
                subtitle = "3 modos: cronómetro de discurso, debate y normal",
                icon = Icons.Default.Timer,
                badge = "3 MODOS",
                cardGradient = listOf(Color(0xFF9A3412), Color(0xFFC2410C)),
                iconBgColor = Color(0xFFFB923C),
                onClick = onOpenTimers
            ),
            FeatureItem(
                title = "Mis Discursos",
                subtitle = "Escribe y guarda tus manuscritos en la base de datos",
                icon = Icons.Default.NoteAlt,
                badge = "GUARDADOS",
                cardGradient = listOf(Color(0xFF1E1B4B), Color(0xFF3730A3)),
                iconBgColor = Color(0xFF818CF8),
                onClick = { onNavigateToRoute("speech_drafts_list") }
            ),
            FeatureItem(
                title = "Creador de Diapositivas IA",
                subtitle = "Diseña presentaciones profesionales con imágenes para descargar en PDF",
                icon = Icons.Default.Slideshow,
                badge = "PDF + IA",
                cardGradient = listOf(Color(0xFF1E3A8A), Color(0xFF2563EB)),
                iconBgColor = Color(0xFF60A5FA),
                onClick = { onNavigateToRoute("slide_creator") }
            ),
            FeatureItem(
                title = "Notas IA & Esquemas",
                subtitle = "Esquematiza puntos de impacto antes de subir al podio",
                icon = Icons.Default.EditNote,
                badge = "IA",
                cardGradient = listOf(Color(0xFF78350F), Color(0xFF92400E)),
                iconBgColor = Color(0xFFFBBF24),
                onClick = { onNavigateToRoute("ai_notes") }
            ),
            FeatureItem(
                title = "Corrector de Estilo",
                subtitle = "Revisa ortografía y claridad de tu discurso",
                icon = Icons.Default.FactCheck,
                badge = null,
                cardGradient = listOf(Color(0xFF065F46), Color(0xFF047857)),
                iconBgColor = Color(0xFF34D399),
                onClick = { onNavigateToRoute("spell_checker") }
            ),
            FeatureItem(
                title = "Diccionario Retórico",
                subtitle = "Glosario completo de términos de oratoria y retórica",
                icon = Icons.Default.Spellcheck,
                badge = null,
                cardGradient = listOf(Color(0xFF312E81), Color(0xFF4338CA)),
                iconBgColor = Color(0xFF818CF8),
                onClick = { onNavigateToRoute("dictionary") }
            ),
            FeatureItem(
                title = "AISO Finanzas",
                subtitle = "Panel BCV $/Bs/€, Calculadora, Cashea, Pago Móvil e IA",
                icon = Icons.Default.AttachMoney,
                badge = "SUITE BCV",
                cardGradient = listOf(Color(0xFF14532D), Color(0xFF166534)),
                iconBgColor = Color(0xFF4ADE80),
                onClick = { onNavigateToRoute("finances") }
            ),
            FeatureItem(
                title = "Calculadora",
                subtitle = "Calculadora rápida y elegante para tus operaciones diarias",
                icon = Icons.Default.Calculate,
                badge = null,
                cardGradient = listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)),
                iconBgColor = Color(0xFF38BDF8),
                onClick = { onNavigateToRoute("calculator") }
            )
        )
    }

    Scaffold(
        containerColor = Color(0xFF0B101E),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Herramientas & Finanzas",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Todas las utilidades escénicas, manuscritos y suite financiera",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(allTools) { item ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, item.iconBgColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = item.onClick)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(item.cardGradient))
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(item.iconBgColor.copy(alpha = 0.3f))
                                    .border(1.dp, item.iconBgColor, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.title,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (item.badge != null) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = item.badge,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.subtitle,
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TongueTwistersHubScreen(
    onDynamicTongueTwistersClick: () -> Unit,
    onTongueTwisterDuelClick: () -> Unit,
    onTongueTwisterOfflineClick: () -> Unit,
    onDictionPracticeClick: () -> Unit,
    onBack: () -> Unit
) {
    val options = remember {
        listOf(
            FeatureItem(
                title = "Trabalenguas Dinámicos",
                subtitle = "Agilidad lingual, destrabe vocal y niveles progresivos con micrófono",
                icon = Icons.Default.GraphicEq,
                badge = "CON VOZ",
                cardGradient = listOf(Color(0xFF6B21A8), Color(0xFF9333EA)),
                iconBgColor = Color(0xFFC084FC),
                onClick = onDynamicTongueTwistersClick
            ),
            FeatureItem(
                title = "Duelo de Trabalenguas",
                subtitle = "Desafía tu velocidad de pronunciación a contrarreloj sin tropezar",
                icon = Icons.Default.FlashOn,
                badge = "CONTRARRELOJ",
                cardGradient = listOf(Color(0xFFC2410C), Color(0xFFEA580C)),
                iconBgColor = Color(0xFFFB923C),
                onClick = onTongueTwisterDuelClick
            ),
            FeatureItem(
                title = "Trabalenguas Offline",
                subtitle = "Calentamiento bucal rápido y repertorio completo sin conexión",
                icon = Icons.Default.WifiOff,
                badge = "OFFLINE",
                cardGradient = listOf(Color(0xFF334155), Color(0xFF475569)),
                iconBgColor = Color(0xFF94A3B8),
                onClick = onTongueTwisterOfflineClick
            ),
            FeatureItem(
                title = "Gimnasia Vocal & Técnica del Lápiz",
                subtitle = "Articulación de sílabas y calentamiento muscular previo a los trabalenguas",
                icon = Icons.Default.VolumeUp,
                badge = "MÉTODO AISO",
                cardGradient = listOf(Color(0xFF1E40AF), Color(0xFF1D4ED8)),
                iconBgColor = Color(0xFF60A5FA),
                onClick = onDictionPracticeClick
            )
        )
    }

    Scaffold(
        containerColor = Color(0xFF0B101E),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Centro de Trabalenguas",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Elige tu modalidad de destrabe y agilidad vocal",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(options) { item ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, item.iconBgColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = item.onClick)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(item.cardGradient))
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(item.iconBgColor.copy(alpha = 0.3f))
                                    .border(1.dp, item.iconBgColor, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.title,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (item.badge != null) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = item.badge,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.subtitle,
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}


