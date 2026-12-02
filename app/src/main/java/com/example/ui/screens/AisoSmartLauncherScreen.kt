package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.navigation.Routes
import java.text.Normalizer
import java.util.Locale

data class AppFunctionShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val route: String,
    val icon: ImageVector,
    val accentColor: Color,
    val softBgColor: Color,
    val keywords: List<String>
)

data class SmartRouterChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val primaryMatch: AppFunctionShortcut? = null,
    val secondaryMatches: List<AppFunctionShortcut> = emptyList()
)

private val PureWhiteBg = Color(0xFFFFFFFF)
private val SoftSurfaceWhite = Color(0xFFF8FAFC)
private val NavyHeading = Color(0xFF0F172A)
private val SlateBody = Color(0xFF334155)
private val SlateSubtle = Color(0xFF64748B)
private val BorderLight = Color(0xFFE2E8F0)
private val PrimaryIndigo = Color(0xFF4F46E5)
private val PrimaryIndigoSoft = Color(0xFFEEF2FF)
private val PrimaryIndigoBorder = Color(0xFFC7D2FE)
private val EmeraldGreen = Color(0xFF059669)
private val EmeraldSoft = Color(0xFFECFDF5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AisoSmartLauncherScreen(
    onBack: () -> Unit,
    onNavigateToRoute: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    val allFunctions = remember { buildAllAppFunctionsCatalog() }
    val categories = remember {
        listOf(
            "Todas",
            "Destacadas & IA",
            "Práctica en Vivo",
            "Academia & Oratoria",
            "Herramientas & Finanzas",
            "Inspiración & Juegos"
        )
    }

    var selectedCategory by rememberSaveable { mutableStateOf("Todas") }
    var userInput by rememberSaveable { mutableStateOf("") }
    // Si está activo, al escribir una intención muy clara abre o destaca la función al instante
    var autoLaunchOnExactMatch by rememberSaveable { mutableStateOf(false) }
    var isListeningMic by remember { mutableStateOf(false) }

    val filteredFunctions = remember(selectedCategory, allFunctions) {
        if (selectedCategory == "Todas") {
            allFunctions
        } else {
            allFunctions.filter { it.category == selectedCategory }
        }
    }

    // Dividimos los botones en 2 filas que se deslizan lateralmente para ver todas las funciones cómodamente
    val topRowFunctions = remember(filteredFunctions) {
        filteredFunctions.filterIndexed { index, _ -> index % 2 == 0 }
    }
    val bottomRowFunctions = remember(filteredFunctions) {
        filteredFunctions.filterIndexed { index, _ -> index % 2 == 1 }
    }

    val chatMessages = remember {
        mutableStateListOf(
            SmartRouterChatMessage(
                id = "init_welcome",
                isUser = false,
                text = "¡Hola! Escribe abajo lo que te gustaría hacer hoy (por ejemplo: «aprender cualquier tema», «hacer diapositivas en PDF», «practicar inglés», «calcular gastos» o «superar nervios al hablar») y te llevaré directo a la función más adecuada.",
                primaryMatch = allFunctions.firstOrNull { it.route == Routes.AI_LEARN_ANYTHING },
                secondaryMatches = allFunctions.filter {
                    it.route == Routes.SLIDE_CREATOR ||
                        it.route == Routes.AISO_CLARITY_GUIDE ||
                        it.route == Routes.STEP_BY_STEP_GUIDE
                }
            )
        )
    }

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            try {
                listState.animateScrollToItem(chatMessages.size - 1)
            } catch (_: Exception) {
            }
        }
    }

    fun processUserRequest(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        userInput = ""

        chatMessages.add(
            SmartRouterChatMessage(
                id = "user_${System.currentTimeMillis()}",
                isUser = true,
                text = clean
            )
        )

        val rankedMatches = findBestAppFunctions(clean, allFunctions)
        val best = rankedMatches.firstOrNull() ?: allFunctions.first()
        val alternatives = rankedMatches.drop(1).take(3)

        val responseText = buildString {
            append("Para «$clean», la función más adecuada de la app es **${best.title}** (${best.subtitle}). ")
            if (autoLaunchOnExactMatch) {
                append("Abriendo **${best.title}** ahora mismo...")
            } else {
                append("Toca el botón de abajo para entrar al instante:")
            }
        }

        chatMessages.add(
            SmartRouterChatMessage(
                id = "ai_${System.currentTimeMillis()}",
                isUser = false,
                text = responseText.replace("**", ""),
                primaryMatch = best,
                secondaryMatches = alternatives
            )
        )

        if (autoLaunchOnExactMatch) {
            onNavigateToRoute(best.route)
        }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningMic = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningMic = false
            }

            override fun onError(error: Int) {
                isListeningMic = false
            }

            override fun onResults(results: Bundle?) {
                isListeningMic = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (spoken.isNotBlank()) {
                    processUserRequest(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
        speechRecognizer?.setRecognitionListener(listener)
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    fun startVoiceRecognition() {
        if (speechRecognizer == null) {
            Toast.makeText(context, "Micrófono de voz no disponible", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "¿Qué te gustaría hacer hoy?")
        }
        try {
            speechRecognizer.startListening(intent)
            isListeningMic = true
        } catch (_: Exception) {
            isListeningMic = false
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecognition()
    }

    fun toggleMic() {
        if (isListeningMic) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            isListeningMic = false
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startVoiceRecognition()
        } else {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        containerColor = PureWhiteBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PrimaryIndigoSoft,
                            border = BorderStroke(1.dp, PrimaryIndigoBorder),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = PrimaryIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Asistente Navegador AISO IA",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = NavyHeading
                            )
                            Text(
                                text = "Encuentra y abre cualquier función al instante",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldGreen
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("aiso_smart_launcher_back")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = NavyHeading
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PureWhiteBg,
                    titleContentColor = NavyHeading
                )
            )
        },
        bottomBar = {
            SmartRouterBottomChatInput(
                userInput = userInput,
                onUserInputChange = { userInput = it },
                isListeningMic = isListeningMic,
                autoLaunchOnExactMatch = autoLaunchOnExactMatch,
                onToggleAutoLaunch = { autoLaunchOnExactMatch = it },
                onToggleMic = { toggleMic() },
                onSend = {
                    focusManager.clearFocus()
                    processUserRequest(userInput)
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PureWhiteBg)
                .padding(innerPadding)
        ) {
            // SECCIÓN SUPERIOR CON FONDO BLANCO: "¿Qué te gustaría hacer hoy?" + Botones laterales con TODAS las funciones
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhiteBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "¿Qué te gustaría hacer hoy?",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyHeading
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Desliza lateralmente las ${allFunctions.size} funciones o escribe abajo lo que buscas:",
                    fontSize = 12.sp,
                    color = SlateSubtle,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Filtros rápidos por categoría
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { category ->
                        val isSelected = category == selectedCategory
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) PrimaryIndigo else SoftSurfaceWhite,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) PrimaryIndigo else BorderLight
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedCategory = category }
                        ) {
                            Text(
                                text = category,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) Color.White else NavyHeading,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Fila 1 de botones que se mueven lateralmente con las funciones de la app
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(topRowFunctions, key = { it.id }) { fn ->
                        HorizontalFunctionButtonCard(
                            shortcut = fn,
                            onClick = { onNavigateToRoute(fn.route) }
                        )
                    }
                }

                if (bottomRowFunctions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    // Fila 2 de botones que se mueven lateralmente con el resto de funciones
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(bottomRowFunctions, key = { it.id }) { fn ->
                            HorizontalFunctionButtonCard(
                                shortcut = fn,
                                onClick = { onNavigateToRoute(fn.route) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderLight)

            // SECCIÓN INFERIOR: Chat inteligente que lleva al usuario a la función más adecuada
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(SoftSurfaceWhite),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    SmartRouterChatBubble(
                        message = msg,
                        onOpenFunction = { shortcut ->
                            onNavigateToRoute(shortcut.route)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalFunctionButtonCard(
    shortcut: AppFunctionShortcut,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureWhiteBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier
            .width(215.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag("launcher_fn_${shortcut.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = shortcut.softBgColor,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = shortcut.icon,
                        contentDescription = shortcut.title,
                        tint = shortcut.accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shortcut.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = shortcut.subtitle,
                    fontSize = 11.sp,
                    color = SlateSubtle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Abrir",
                tint = shortcut.accentColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SmartRouterChatBubble(
    message: SmartRouterChatMessage,
    onOpenFunction: (AppFunctionShortcut) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = if (message.isUser) PrimaryIndigo else PureWhiteBg,
            border = if (message.isUser) null else BorderStroke(1.dp, BorderLight),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = message.text,
                    fontSize = 13.sp,
                    color = if (message.isUser) Color.White else NavyHeading,
                    lineHeight = 19.sp
                )

                if (!message.isUser && message.primaryMatch != null) {
                    val primary = message.primaryMatch
                    Spacer(modifier = Modifier.height(10.dp))

                    // Botón principal grande que lleva directo a la función recomendada
                    Button(
                        onClick = { onOpenFunction(primary) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primary.accentColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("smart_router_open_primary_${primary.id}")
                    ) {
                        Icon(primary.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ir a ${primary.title}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (message.secondaryMatches.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Otras funciones relacionadas:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateSubtle
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            message.secondaryMatches.forEach { alt ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SoftSurfaceWhite,
                                    border = BorderStroke(1.dp, BorderLight),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenFunction(alt) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                alt.icon,
                                                contentDescription = null,
                                                tint = alt.accentColor,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = alt.title,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = NavyHeading
                                                )
                                                Text(
                                                    text = alt.subtitle,
                                                    fontSize = 10.sp,
                                                    color = SlateSubtle,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Abrir",
                                            tint = alt.accentColor,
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
    }
}

@Composable
private fun SmartRouterBottomChatInput(
    userInput: String,
    onUserInputChange: (String) -> Unit,
    isListeningMic: Boolean,
    autoLaunchOnExactMatch: Boolean,
    onToggleAutoLaunch: (Boolean) -> Unit,
    onToggleMic: () -> Unit,
    onSend: () -> Unit
) {
    Surface(
        color = PureWhiteBg,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ir directo a la función automáticamente al enviar",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateBody
                )
                Switch(
                    checked = autoLaunchOnExactMatch,
                    onCheckedChange = onToggleAutoLaunch,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PrimaryIndigo
                    ),
                    modifier = Modifier.height(24.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleMic,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListeningMic) Color(0xFFDC2626) else PrimaryIndigoSoft,
                        contentColor = if (isListeningMic) Color.White else PrimaryIndigo
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        if (isListeningMic) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Dictar qué quieres hacer"
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = userInput,
                    onValueChange = onUserInputChange,
                    placeholder = {
                        Text(
                            "Escribe lo que quieres hacer y te llevo a la función...",
                            fontSize = 13.sp,
                            color = SlateSubtle
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NavyHeading,
                        unfocusedTextColor = NavyHeading,
                        focusedContainerColor = SoftSurfaceWhite,
                        unfocusedContainerColor = SoftSurfaceWhite,
                        focusedBorderColor = PrimaryIndigo,
                        unfocusedBorderColor = BorderLight
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("smart_launcher_chat_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = onSend,
                    enabled = userInput.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = PrimaryIndigo,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("smart_launcher_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Buscar función")
                }
            }
        }
    }
}

private fun normalizeText(input: String): String {
    val normalized = Normalizer.normalize(input.lowercase(Locale("es", "ES")), Normalizer.Form.NFD)
    return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
}

/**
 * Motor local instantáneo (0 ms y 0 créditos) que analiza lo que escribe el usuario
 * y encuentra las funciones más adecuadas de toda la app.
 */
private fun findBestAppFunctions(
    userQuery: String,
    catalog: List<AppFunctionShortcut>
): List<AppFunctionShortcut> {
    val cleanQuery = normalizeText(userQuery)
    val queryTokens = cleanQuery.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }

    val scored = catalog.map { fn ->
        var score = 0
        val titleNorm = normalizeText(fn.title)
        val subNorm = normalizeText(fn.subtitle)

        if (cleanQuery.contains(titleNorm)) score += 30
        fn.keywords.forEach { kw ->
            val kwNorm = normalizeText(kw)
            if (cleanQuery.contains(kwNorm)) {
                score += if (kwNorm.contains(" ")) 18 else 12
            }
        }
        queryTokens.forEach { token ->
            if (titleNorm.contains(token)) score += 10
            if (subNorm.contains(token)) score += 6
            if (fn.keywords.any { normalizeText(it).contains(token) }) score += 8
        }
        fn to score
    }.sortedByDescending { it.second }

    val positiveMatches = scored.filter { it.second > 0 }.map { it.first }
    return if (positiveMatches.isNotEmpty()) {
        positiveMatches
    } else {
        // Si escribe un tema libre cualquiera (ej. "física cuántica", "historia de Roma"), Aprende Lo Que Sea es ideal
        listOfNotNull(
            catalog.firstOrNull { it.route == Routes.AI_LEARN_ANYTHING },
            catalog.firstOrNull { it.route == Routes.COACH_AISO },
            catalog.firstOrNull { it.route == Routes.STEP_BY_STEP_GUIDE }
        )
    }
}

/**
 * Catálogo completo con todas las funciones de la aplicación para los botones laterales
 * y el enrutador inteligente por chat.
 */
private fun buildAllAppFunctionsCatalog(): List<AppFunctionShortcut> = listOf(
    AppFunctionShortcut(
        id = "learn_anything",
        title = "Aprende Lo Que Sea",
        subtitle = "Paquetes de ejercicios listos al instante + Reto AISO",
        category = "Destacadas & IA",
        route = Routes.AI_LEARN_ANYTHING,
        icon = Icons.Default.Psychology,
        accentColor = Color(0xFF4F46E5),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("aprender", "estudiar", "ejercicios", "reto aiso", "fisica", "cuantica", "ciencia", "tema", "explicar", "inductivo", "clase")
    ),
    AppFunctionShortcut(
        id = "coach_aiso",
        title = "Coach AISO",
        subtitle = "Un guía, mentor y amigo · Escucha activa y psicología",
        category = "Práctica en Vivo",
        route = Routes.COACH_AISO,
        icon = Icons.Default.SelfImprovement,
        accentColor = Color(0xFF0D9488),
        softBgColor = Color(0xFFF0FDFA),
        keywords = listOf("coach", "psicologo", "amigo", "escucha", "empatia", "triste", "ansiedad", "desahogarme", "consejo", "estres", "emociones", "sentimientos", "calma", "hablar con alguien")
    ),
    AppFunctionShortcut(
        id = "clarity_guide",
        title = "Los secretos del orador exitoso",
        subtitle = "Guía práctica de oratoria de 22 páginas con ejercicios",
        category = "Academia & Oratoria",
        route = Routes.AISO_CLARITY_GUIDE,
        icon = Icons.AutoMirrored.Filled.MenuBook,
        accentColor = Color(0xFF9333EA),
        softBgColor = Color(0xFFFAF5FF),
        keywords = listOf("guia", "secretos", "orador", "exitoso", "claridad", "cuaderno", "libro", "estructura", "11 pasos", "oratoria")
    ),
    AppFunctionShortcut(
        id = "slide_creator",
        title = "Creador de Diapositivas IA",
        subtitle = "Diseña presentaciones profesionales con imágenes en PDF",
        category = "Destacadas & IA",
        route = Routes.SLIDE_CREATOR,
        icon = Icons.Default.Slideshow,
        accentColor = Color(0xFF2563EB),
        softBgColor = Color(0xFFEFF6FF),
        keywords = listOf("diapositivas", "presentacion", "powerpoint", "slides", "pdf", "exposicion", "imagenes", "lamina")
    ),
    AppFunctionShortcut(
        id = "step_by_step",
        title = "Paso a Paso: Hazlo Posible",
        subtitle = "Logra, repara o crea cualquier proyecto paso a paso",
        category = "Destacadas & IA",
        route = Routes.STEP_BY_STEP_GUIDE,
        icon = Icons.Default.Checklist,
        accentColor = Color(0xFF059669),
        softBgColor = Color(0xFFECFDF5),
        keywords = listOf("paso a paso", "reparar", "hacer", "crear", "cocinar", "proyecto", "instrucciones", "tutorial", "como hacer")
    ),
    AppFunctionShortcut(
        id = "aiso_copilot",
        title = "Habla con AISO IA",
        subtitle = "Llamada manos libres con lecciones en vivo",
        category = "Destacadas & IA",
        route = Routes.AISO_COPILOT,
        icon = Icons.Default.PhoneInTalk,
        accentColor = Color(0xFF4338CA),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("llamada", "hablar", "voz", "manos libres", "telefono", "conversar")
    ),
    AppFunctionShortcut(
        id = "scan_and_learn",
        title = "Escanea y Aprende",
        subtitle = "Convierte PDFs, fotos o apuntes en clases interactivas",
        category = "Destacadas & IA",
        route = Routes.SCAN_AND_LEARN,
        icon = Icons.Default.DocumentScanner,
        accentColor = Color(0xFF0284C7),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("escanear", "pdf", "foto", "apuntes", "documento", "libro", "archivo", "resumir")
    ),
    AppFunctionShortcut(
        id = "youtube_learn",
        title = "De YouTube a Lección IA",
        subtitle = "Pega un enlace de video y conviértelo en clase",
        category = "Destacadas & IA",
        route = Routes.YOUTUBE_LEARN,
        icon = Icons.Default.OndemandVideo,
        accentColor = Color(0xFFE11D48),
        softBgColor = Color(0xFFFFF1F2),
        keywords = listOf("youtube", "video", "enlace", "link", "resumen de video")
    ),
    AppFunctionShortcut(
        id = "english_tutor",
        title = "Aprende Inglés con IA",
        subtitle = "Conversación, pronunciación y vocabulario en inglés",
        category = "Academia & Oratoria",
        route = Routes.AI_ENGLISH_TUTOR,
        icon = Icons.Default.Language,
        accentColor = Color(0xFF0D9488),
        softBgColor = Color(0xFFF0FDFA),
        keywords = listOf("ingles", "english", "idioma", "traducir", "pronunciacion", "vocabulario")
    ),
    AppFunctionShortcut(
        id = "aiso_live",
        title = "AISO Live + Teleprompter",
        subtitle = "Cámara en vivo, teleprompter, PPM y muletillas",
        category = "Práctica en Vivo",
        route = Routes.LIVE,
        icon = Icons.Default.Videocam,
        accentColor = Color(0xFFBE123C),
        softBgColor = Color(0xFFFFF1F2),
        keywords = listOf("teleprompter", "camara", "grabar", "ensayar discurso", "ppm", "velocidad", "video en vivo")
    ),
    AppFunctionShortcut(
        id = "oratoria_tutor_chat",
        title = "Tutor de Oratoria AISO",
        subtitle = "Consultas sobre técnicas del libro y estructura de discursos",
        category = "Academia & Oratoria",
        route = Routes.CHAT,
        icon = Icons.Default.School,
        accentColor = Color(0xFF4F46E5),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("tutor de oratoria", "discurso", "trinidad de la influencia", "tecnica de inicio", "miedo escenico", "secretos del orador")
    ),
    AppFunctionShortcut(
        id = "ai_notes",
        title = "Notas IA",
        subtitle = "Cuaderno inteligente con dictado por voz y organización",
        category = "Herramientas & Finanzas",
        route = Routes.AI_NOTES,
        icon = Icons.Default.EditNote,
        accentColor = Color(0xFF4F46E5),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("notas", "apuntar", "escribir", "bloc", "recordatorio", "ideas")
    ),
    AppFunctionShortcut(
        id = "finances",
        title = "Finanzas Personales",
        subtitle = "Control de ingresos, gastos, ahorro y calculadora cambiaria",
        category = "Herramientas & Finanzas",
        route = Routes.FINANCES,
        icon = Icons.Default.Savings,
        accentColor = Color(0xFF16A34A),
        softBgColor = Color(0xFFF0FDF4),
        keywords = listOf("finanzas", "dinero", "gastos", "ingresos", "presupuesto", "dolar", "bcv", "ahorro", "inversion")
    ),
    AppFunctionShortcut(
        id = "calculator",
        title = "Calculadora",
        subtitle = "Calculadora rápida estilo iPhone para tus cuentas",
        category = "Herramientas & Finanzas",
        route = Routes.CALCULATOR,
        icon = Icons.Default.Calculate,
        accentColor = Color(0xFFEA580C),
        softBgColor = Color(0xFFFFF7ED),
        keywords = listOf("calculadora", "calcular", "sumar", "restar", "multiplicar", "dividir", "porcentaje", "cuentas", "matematicas")
    ),
    AppFunctionShortcut(
        id = "body_language",
        title = "Espejo Corporal 180°",
        subtitle = "Entrena postura de poder, manos y Columna de Oro",
        category = "Práctica en Vivo",
        route = Routes.BODY_LANGUAGE,
        icon = Icons.Default.AccessibilityNew,
        accentColor = Color(0xFF0284C7),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("postura", "lenguaje corporal", "espejo", "manos", "gestos", "columna de oro", "cuerpo")
    ),
    AppFunctionShortcut(
        id = "breathing_exercise",
        title = "Respiración y Ritual Vocal",
        subtitle = "Caja 4x4, diafragmática y calma pre-escenario",
        category = "Academia & Oratoria",
        route = Routes.BREATHING_EXERCISE,
        icon = Icons.Default.Air,
        accentColor = Color(0xFF0284C7),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("respirar", "respiracion", "calmar nervios", "diafragma", "caja 4x4", "relajar")
    ),
    AppFunctionShortcut(
        id = "diction_practice",
        title = "Gimnasia Vocal & Dicción",
        subtitle = "Técnica del lápiz y articulación clara de sílabas",
        category = "Academia & Oratoria",
        route = Routes.DICTION_PRACTICE,
        icon = Icons.AutoMirrored.Filled.VolumeUp,
        accentColor = Color(0xFF1D4ED8),
        softBgColor = Color(0xFFEFF6FF),
        keywords = listOf("diccion", "lapiz", "vocalizar", "voz", "pronunciar mejor", "modular")
    ),
    AppFunctionShortcut(
        id = "tongue_twisters",
        title = "Trabalenguas Dinámicos",
        subtitle = "Agilidad lingual y destrabe vocal con micrófono",
        category = "Inspiración & Juegos",
        route = Routes.TONGUE_TWISTERS,
        icon = Icons.Default.GraphicEq,
        accentColor = Color(0xFF9333EA),
        softBgColor = Color(0xFFFAF5FF),
        keywords = listOf("trabalenguas", "lengua", "agilidad vocal", "destrabar")
    ),
    AppFunctionShortcut(
        id = "speech_analysis",
        title = "Análisis de Discursos",
        subtitle = "Escucha hasta 10 min y transcribe versión editorial",
        category = "Academia & Oratoria",
        route = Routes.SPEECH_ANALYSIS,
        icon = Icons.Default.Mic,
        accentColor = Color(0xFF047857),
        softBgColor = Color(0xFFECFDF5),
        keywords = listOf("analizar discurso", "transcribir", "grabar discurso", "evaluar mi discurso", "editorial")
    ),
    AppFunctionShortcut(
        id = "live_debate",
        title = "Debate en Vivo",
        subtitle = "Defiende tus argumentos frente a objeciones reales",
        category = "Práctica en Vivo",
        route = Routes.LIVE_DEBATE,
        icon = Icons.Default.Forum,
        accentColor = Color(0xFF7E22CE),
        softBgColor = Color(0xFFFAF5FF),
        keywords = listOf("debate", "debatir", "argumentar", "polemica", "defender postura")
    ),
    AppFunctionShortcut(
        id = "impromptu",
        title = "Discurso Improvisado",
        subtitle = "Temas al azar para entrenar agilidad mental",
        category = "Práctica en Vivo",
        route = Routes.IMPROMPTU,
        icon = Icons.Default.Campaign,
        accentColor = Color(0xFFC2410C),
        softBgColor = Color(0xFFFFF7ED),
        keywords = listOf("improvisar", "improvisacion", "tema al azar", "rapidez mental")
    ),
    AppFunctionShortcut(
        id = "audience_simulator",
        title = "Simulador de Audiencias",
        subtitle = "Responde preguntas difíciles de Ernesto, Susana y Nicanor",
        category = "Academia & Oratoria",
        route = Routes.AUDIENCE_SIMULATOR,
        icon = Icons.Default.Groups,
        accentColor = Color(0xFF0D9488),
        softBgColor = Color(0xFFF0FDFA),
        keywords = listOf("audiencia", "preguntas dificiles", "publico", "simulador", "ernesto", "susana", "nicanor")
    ),
    AppFunctionShortcut(
        id = "toxic_participants",
        title = "Participantes Tóxicos",
        subtitle = "Estrategias para manejar interrupciones y críticos",
        category = "Academia & Oratoria",
        route = Routes.TOXIC,
        icon = Icons.Default.PersonOff,
        accentColor = Color(0xFFB91C1C),
        softBgColor = Color(0xFFFEF2F2),
        keywords = listOf("toxicos", "interrupciones", "saboteador", "criticas", "publico dificil")
    ),
    AppFunctionShortcut(
        id = "toxic_video",
        title = "Público Tóxico en Video",
        subtitle = "Simulador en cámara con objeciones en tiempo real",
        category = "Práctica en Vivo",
        route = Routes.TOXIC_VIDEO,
        icon = Icons.Default.Shield,
        accentColor = Color(0xFFDC2626),
        softBgColor = Color(0xFFFEF2F2),
        keywords = listOf("video toxico", "objeciones en camara", "presion escenica")
    ),
    AppFunctionShortcut(
        id = "sales_practice",
        title = "Simulador de Ventas",
        subtitle = "Entrena cierres comerciales y manejo de objeciones",
        category = "Práctica en Vivo",
        route = Routes.SALES_PRACTICE,
        icon = Icons.Default.Storefront,
        accentColor = Color(0xFF059669),
        softBgColor = Color(0xFFECFDF5),
        keywords = listOf("ventas", "vender", "cliente", "negociar", "cerrar venta", "comercial")
    ),
    AppFunctionShortcut(
        id = "customer_service",
        title = "Atención al Cliente",
        subtitle = "Resolución empática de reclamos y servicio",
        category = "Práctica en Vivo",
        route = Routes.CUSTOMER_SERVICE_PRACTICE,
        icon = Icons.Default.SupportAgent,
        accentColor = Color(0xFF2563EB),
        softBgColor = Color(0xFFEFF6FF),
        keywords = listOf("atencion al cliente", "reclamo", "soporte", "queja", "servicio al cliente")
    ),
    AppFunctionShortcut(
        id = "live_the_book",
        title = "Vive el Libro",
        subtitle = "Sumérgete en cualquier libro y conversa con sus ideas",
        category = "Academia & Oratoria",
        route = Routes.LIVE_THE_BOOK,
        icon = Icons.Default.AutoStories,
        accentColor = Color(0xFFD97706),
        softBgColor = Color(0xFFFFFBEB),
        keywords = listOf("libros", "lectura", "resumen de libro", "autor", "literatura")
    ),
    AppFunctionShortcut(
        id = "geopolitics",
        title = "Geopolítica & Mundo",
        subtitle = "Análisis de historia, economía global y actualidad",
        category = "Academia & Oratoria",
        route = Routes.GEOPOLITICS,
        icon = Icons.Default.Public,
        accentColor = Color(0xFF0284C7),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("geopolitica", "mundo", "paises", "internacional", "economia mundial")
    ),
    AppFunctionShortcut(
        id = "history_interview",
        title = "Entrevista a la Historia",
        subtitle = "Conversa en vivo con grandes personajes históricos",
        category = "Academia & Oratoria",
        route = Routes.HISTORY_INTERVIEW,
        icon = Icons.Default.HistoryEdu,
        accentColor = Color(0xFF92400E),
        softBgColor = Color(0xFFFFFBEB),
        keywords = listOf("historia", "personajes", "entrevista", "socrates", "lincoln", "bolivar", "einstein")
    ),
    AppFunctionShortcut(
        id = "ai_mastery",
        title = "Domina la IA",
        subtitle = "Ingeniería de prompts y productividad con IA",
        category = "Academia & Oratoria",
        route = Routes.AI_MASTERY,
        icon = Icons.Default.Memory,
        accentColor = Color(0xFF4F46E5),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("prompts", "inteligencia artificial", "dominar ia", "tecnologia")
    ),
    AppFunctionShortcut(
        id = "quotes_stories",
        title = "Historias de Inspiración",
        subtitle = "Frases, reflexiones y afirmaciones en formato visual",
        category = "Inspiración & Juegos",
        route = Routes.QUOTES,
        icon = Icons.Default.FormatQuote,
        accentColor = Color(0xFFBE185D),
        softBgColor = Color(0xFFFDF2F8),
        keywords = listOf("frases", "inspiracion", "motivacion", "citas", "historias")
    ),
    AppFunctionShortcut(
        id = "affirmations",
        title = "Afirmaciones con Voz",
        subtitle = "Fortalece tu seguridad y mentalidad frente al micrófono",
        category = "Inspiración & Juegos",
        route = Routes.AFFIRMATIONS_LIST,
        icon = Icons.Default.Bolt,
        accentColor = Color(0xFF6D28D9),
        softBgColor = Color(0xFFF5F3FF),
        keywords = listOf("afirmaciones", "autoestima", "confianza", "seguridad", "mentalidad")
    ),
    AppFunctionShortcut(
        id = "historical_speeches",
        title = "Discursos Históricos",
        subtitle = "Estudia a Martin Luther King Jr., Steve Jobs y Churchill",
        category = "Inspiración & Juegos",
        route = Routes.HISTORICAL_SPEECHES_LIST,
        icon = Icons.Default.LocalLibrary,
        accentColor = Color(0xFF334155),
        softBgColor = Color(0xFFF1F5F9),
        keywords = listOf("discursos historicos", "martin luther king", "steve jobs", "churchill")
    ),
    AppFunctionShortcut(
        id = "poems_declamation",
        title = "Poemas & Declamación",
        subtitle = "Entrena entonación, pausas y emoción poética",
        category = "Inspiración & Juegos",
        route = Routes.POEMS_LIST,
        icon = Icons.AutoMirrored.Filled.MenuBook,
        accentColor = Color(0xFF4338CA),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("poemas", "poesia", "declamar", "declamacion", "entonacion")
    ),
    AppFunctionShortcut(
        id = "speech_drafts",
        title = "Manuscritos de Discurso",
        subtitle = "Redacta y estructura tus borradores paso a paso",
        category = "Herramientas & Finanzas",
        route = Routes.SPEECH_DRAFTS_LIST,
        icon = Icons.Default.Description,
        accentColor = Color(0xFF0369A1),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("borrador", "manuscrito", "redactar discurso", "guion")
    ),
    AppFunctionShortcut(
        id = "spell_checker",
        title = "Corrector & Estilo",
        subtitle = "Perfecciona ortografía, gramática y claridad",
        category = "Herramientas & Finanzas",
        route = Routes.SPELL_CHECKER,
        icon = Icons.Default.Spellcheck,
        accentColor = Color(0xFF059669),
        softBgColor = Color(0xFFECFDF5),
        keywords = listOf("ortografia", "corregir texto", "gramatica", "redaccion")
    ),
    AppFunctionShortcut(
        id = "dictionary",
        title = "Diccionario de Oratoria",
        subtitle = "Glosario de retórica, léxico y términos clave",
        category = "Herramientas & Finanzas",
        route = Routes.DICTIONARY,
        icon = Icons.Default.LocalLibrary,
        accentColor = Color(0xFF7C3AED),
        softBgColor = Color(0xFFF5F3FF),
        keywords = listOf("diccionario", "significado", "palabras", "sinonimos", "glosario")
    ),
    AppFunctionShortcut(
        id = "speech_timer",
        title = "Cronómetro de Discurso",
        subtitle = "Semáforo visual de tiempo para presentaciones",
        category = "Herramientas & Finanzas",
        route = Routes.SPEECH_TIMER,
        icon = Icons.Default.Timer,
        accentColor = Color(0xFFD97706),
        softBgColor = Color(0xFFFFFBEB),
        keywords = listOf("cronometro", "temporizador", "tiempo", "reloj")
    ),
    AppFunctionShortcut(
        id = "techniques_workshop",
        title = "Taller de Técnicas AISO",
        subtitle = "Domina inicios, cierres y figuras retóricas",
        category = "Academia & Oratoria",
        route = Routes.TECHNIQUES,
        icon = Icons.Default.AutoFixHigh,
        accentColor = Color(0xFF4338CA),
        softBgColor = Color(0xFFEEF2FF),
        keywords = listOf("taller", "tecnicas", "curso", "figuras retoricas", "apertura", "cierre")
    ),
    AppFunctionShortcut(
        id = "public_speaking_guide_11",
        title = "Guía Paso a Paso (11 Fases)",
        subtitle = "Desde la preparación mental hasta los aplausos",
        category = "Academia & Oratoria",
        route = Routes.PUBLIC_SPEAKING_GUIDE,
        icon = Icons.Default.Checklist,
        accentColor = Color(0xFF059669),
        softBgColor = Color(0xFFECFDF5),
        keywords = listOf("11 fases", "preparar presentacion", "aplausos", "fases")
    ),
    AppFunctionShortcut(
        id = "el_gran_impostor",
        title = "El Gran Impostor",
        subtitle = "Juego social de persuasión y argumentos en grupo",
        category = "Inspiración & Juegos",
        route = Routes.EL_GRAN_IMPOSTOR,
        icon = Icons.Default.SportsEsports,
        accentColor = Color(0xFFE11D48),
        softBgColor = Color(0xFFFFF1F2),
        keywords = listOf("juego", "jugar", "impostor", "amigos", "divertido")
    ),
    AppFunctionShortcut(
        id = "charades",
        title = "Charadas Escénicas",
        subtitle = "Expresión corporal y mímica en equipo",
        category = "Inspiración & Juegos",
        route = Routes.CHARADES,
        icon = Icons.Default.SportsEsports,
        accentColor = Color(0xFF7C3AED),
        softBgColor = Color(0xFFF5F3FF),
        keywords = listOf("charadas", "mimica", "actuar", "adivinar")
    ),
    AppFunctionShortcut(
        id = "esquiva_muletillas",
        title = "Esquiva Muletillas",
        subtitle = "Juego interactivo para eliminar el «eh...» y «este...»",
        category = "Inspiración & Juegos",
        route = Routes.ESQUIVA_MULETILLAS,
        icon = Icons.Default.Quiz,
        accentColor = Color(0xFF0284C7),
        softBgColor = Color(0xFFE0F2FE),
        keywords = listOf("muletillas", "esquiva", "fluidez", "vicios del lenguaje")
    )
)
