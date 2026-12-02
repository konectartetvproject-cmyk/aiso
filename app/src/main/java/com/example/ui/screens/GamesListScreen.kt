package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class GameCardData(
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val color: Color,
    val softBg: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesListScreen(
    onStageMovementClick: () -> Unit,
    onFillerWordsClick: () -> Unit,
    onRhetoricalFiguresClick: () -> Unit,
    onOpeningClosingClick: () -> Unit,
    onEsquivaMuletillasClick: () -> Unit,
    onElGranImpostorClick: () -> Unit,
    onCharadesClick: () -> Unit,
    onTongueTwistersClick: () -> Unit,
    onTongueTwisterDuelClick: () -> Unit,
    onBodyLanguageClick: () -> Unit,
    onTongueTwisterOfflineClick: () -> Unit,
    onAudienceSimulatorClick: () -> Unit,
    onDictionPracticeClick: () -> Unit,
    onOratoryDefenseClick: () -> Unit,
    onOratoryRunnerClick: () -> Unit,
    onOratoryMatchClick: () -> Unit,
    onCustomerServiceQuizClick: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    var selectedFilter by remember { mutableIntStateOf(0) } // 0 = Todos, 1 = Arcade y Voz, 2 = Retórica, 3 = Grupal
    var searchQuery by remember { mutableStateOf("") }

    val voiceAndActionGames = listOf(
        GameCardData(
            title = "Esquiva Muletillas",
            subtitle = "Arcade Pop + Reto de Voz con temas IA y rachas de combo",
            badge = "ARCADE + IA",
            icon = Icons.Default.Mic,
            color = Color(0xFFE11D48),
            softBg = Color(0xFFFFF1F2),
            onClick = onEsquivaMuletillasClick
        ),
        GameCardData(
            title = "Oratory Runner",
            subtitle = "Corre por los 3 sectores, activa escudos y multiplica tu racha",
            badge = "3 CARRILES",
            icon = Icons.AutoMirrored.Filled.DirectionsRun,
            color = Color(0xFFD97706),
            softBg = Color(0xFFFFFBEB),
            onClick = onOratoryRunnerClick
        ),
        GameCardData(
            title = "Defensa del Discurso",
            subtitle = "Estrategia 6x3: despliega respiración y voz contra los nervios",
            badge = "ESTRATEGIA",
            icon = Icons.Default.Shield,
            color = Color(0xFF4F46E5),
            softBg = Color(0xFFEEF2FF),
            onClick = onOratoryDefenseClick
        ),
        GameCardData(
            title = "Desplazamiento Escénico",
            subtitle = "Domina las 9 zonas del escenario con misiones IA en vivo",
            badge = "9 ZONAS + IA",
            icon = Icons.Default.OpenWith,
            color = Color(0xFF059669),
            softBg = Color(0xFFECFDF5),
            onClick = onStageMovementClick
        ),
        GameCardData(
            title = "Práctica de Dicción",
            subtitle = "Evalúa tu articulación fonética con retos generados por IA",
            badge = "DICCIÓN + IA",
            icon = Icons.Default.RecordVoiceOver,
            color = Color(0xFF2563EB),
            softBg = Color(0xFFEFF6FF),
            onClick = onDictionPracticeClick
        ),
        GameCardData(
            title = "Trabalenguas AISO",
            subtitle = "Agilidad lingual con consignas de ritmo y proyección",
            badge = "AGILIDAD",
            icon = Icons.Default.GraphicEq,
            color = Color(0xFF9333EA),
            softBg = Color(0xFFFAF5FF),
            onClick = onTongueTwistersClick
        )
    )

    val rhetoricAndStructureGames = listOf(
        GameCardData(
            title = "Caza Muletillas",
            subtitle = "Limpia discursos editoriales y genera párrafos nuevos con IA",
            badge = "EDITORIAL + IA",
            icon = Icons.Default.CleaningServices,
            color = Color(0xFFDB2777),
            softBg = Color(0xFFFDF2F8),
            onClick = onFillerWordsClick
        ),
        GameCardData(
            title = "Figuras Retóricas",
            subtitle = "Metáforas, anáforas, tricolon y retos infinitos con IA",
            badge = "RETÓRICA + IA",
            icon = Icons.Default.AutoFixHigh,
            color = Color(0xFF7C3AED),
            softBg = Color(0xFFF5F3FF),
            onClick = onRhetoricalFiguresClick
        ),
        GameCardData(
            title = "Inicios y Cierres",
            subtitle = "Aplica la regla 10-80-10 en aperturas y conclusiones con IA",
            badge = "10-80-10 + IA",
            icon = Icons.Default.Flag,
            color = Color(0xFF0284C7),
            softBg = Color(0xFFF0F9FF),
            onClick = onOpeningClosingClick
        ),
        GameCardData(
            title = "Oratory Match",
            subtitle = "Conecta símbolos en cascada con combos y principios del libro",
            badge = "PUZZLE 6x6",
            icon = Icons.Default.Extension,
            color = Color(0xFFEA580C),
            softBg = Color(0xFFFFF7ED),
            onClick = onOratoryMatchClick
        ),
        GameCardData(
            title = "Simulador de Audiencia",
            subtitle = "Enfrenta a Ernesto, Susana y Nicanor con el método E.R.R.G.",
            badge = "PÚBLICO IA",
            icon = Icons.Default.QuestionAnswer,
            color = Color(0xFFD97706),
            softBg = Color(0xFFFFFBEB),
            onClick = onAudienceSimulatorClick
        ),
        GameCardData(
            title = "Quiz Atención y Empatía",
            subtitle = "Resolución persuasiva de objeciones con casos dinámicos IA",
            badge = "EMPATÍA + IA",
            icon = Icons.Default.SupportAgent,
            color = Color(0xFF16A34A),
            softBg = Color(0xFFF0FDF4),
            onClick = onCustomerServiceQuizClick
        )
    )

    val groupAndPartyGames = listOf(
        GameCardData(
            title = "El Gran Impostor",
            subtitle = "Roles secretos, temas generados con IA y votación del jurado",
            badge = "3-10 JUGADORES",
            icon = Icons.Default.Groups,
            color = Color(0xFF0891B2),
            softBg = Color(0xFFECFEFF),
            onClick = onElGranImpostorClick
        ),
        GameCardData(
            title = "Charadas de Oratoria",
            subtitle = "Actúa emociones, arquetipos y tarjetas IA sin hablar",
            badge = "NO VERBAL + IA",
            icon = Icons.Default.Face,
            color = Color(0xFFD97706),
            softBg = Color(0xFFFFFBEB),
            onClick = onCharadesClick
        ),
        GameCardData(
            title = "Duelo de Trabalenguas",
            subtitle = "Compite 1 vs 1 por la dicción más clara y veloz",
            badge = "DUELO 1v1",
            icon = Icons.Default.EmojiEvents,
            color = Color(0xFFCA8A04),
            softBg = Color(0xFFFEFCE8),
            onClick = onTongueTwisterDuelClick
        ),
        GameCardData(
            title = "Lenguaje Corporal",
            subtitle = "Entrena postura, gestos de poder y presencia visual",
            badge = "CÁMARA IA",
            icon = Icons.Default.Videocam,
            color = Color(0xFFE11D48),
            softBg = Color(0xFFFFF1F2),
            onClick = onBodyLanguageClick
        )
    )

    fun filterGames(list: List<GameCardData>): List<GameCardData> {
        if (searchQuery.isBlank()) return list
        val q = searchQuery.trim().lowercase()
        return list.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.badge.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Arena de Juegos AISO",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            "16 Juegos Luminosos con Rachas y Retos IA",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = Color(0xFF1E293B)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFFFFBF5)
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFFBF5),
                            Color(0xFFF0F9FF),
                            Color(0xFFF5F3FF)
                        )
                    )
                )
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                // Banner Hero Vibrante y Luminoso
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.5.dp, Color(0xFFFDE68A)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFEF3C7),
                                            Color(0xFFE0F2FE),
                                            Color(0xFFEDE9FE)
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            color = Color(0xFFD97706),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "🔥 RACHAS COMBO",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(
                                            color = Color(0xFF7C3AED),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "✨ RETOS IA EN VIVO",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Domina el Escenario Jugando",
                                        color = Color(0xFF1E293B),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Elimina muletillas, memoriza aperturas 10-80-10 y desbloquea retos dinámicos generados con IA.",
                                        color = Color(0xFF475569),
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.size(60.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.SportsEsports,
                                            contentDescription = null,
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Buscador Rápido Claro
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar juego o habilidad (ej. muletillas, 9 zonas, IA)...", fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF6366F1))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color(0xFF6366F1),
                            unfocusedBorderColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Chips de Filtro por Categoría
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf(
                            "Todos (16)",
                            "⚡ Acción y Voz",
                            "🧠 Retórica y Mente",
                            "🎭 Grupal y Expresión"
                        )
                        filters.forEachIndexed { idx, label ->
                            val isSel = selectedFilter == idx
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedFilter = idx },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF4F46E5),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = Color(0xFF334155)
                                ),
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            )
                        }
                    }
                }

                val filteredVoice = filterGames(voiceAndActionGames)
                val filteredRhetoric = filterGames(rhetoricAndStructureGames)
                val filteredGroup = filterGames(groupAndPartyGames)

                if ((selectedFilter == 0 || selectedFilter == 1) && filteredVoice.isNotEmpty()) {
                    item {
                        GameCategorySection(
                            title = "1. Acción, Voz y Escenario",
                            subtitle = "Entrena fluidez, desplazamiento en 9 zonas y control de nervios",
                            games = filteredVoice
                        )
                    }
                }
                if ((selectedFilter == 0 || selectedFilter == 2) && filteredRhetoric.isNotEmpty()) {
                    item {
                        GameCategorySection(
                            title = "2. Retórica, Estructura y Público",
                            subtitle = "Domina las técnicas del libro «Los secretos del orador exitoso»",
                            games = filteredRhetoric
                        )
                    }
                }
                if ((selectedFilter == 0 || selectedFilter == 3) && filteredGroup.isNotEmpty()) {
                    item {
                        GameCategorySection(
                            title = "3. Dinámicas Grupales y Expresión",
                            subtitle = "Juegos interactivos para perder el miedo escénico en equipo",
                            games = filteredGroup
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameCategorySection(
    title: String,
    subtitle: String,
    games: List<GameCardData>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1E293B)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF64748B)
            )
        }

        val rows = games.chunked(2)
        rows.forEach { rowGames ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowGames.forEach { game ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = game.onClick),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        border = BorderStroke(1.5.dp, game.color.copy(alpha = 0.30f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White, game.softBg)
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(game.color.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = game.icon,
                                        contentDescription = game.title,
                                        tint = game.color,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Surface(
                                    color = game.color.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = game.badge,
                                        color = game.color,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = game.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color(0xFF1E293B)
                            )
                            Text(
                                text = game.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF475569),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
                if (rowGames.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
