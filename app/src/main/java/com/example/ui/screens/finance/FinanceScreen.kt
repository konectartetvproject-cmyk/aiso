package com.example.ui.screens.finance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FinanceTransaction
import com.example.model.FinanceCurrency
import com.example.viewmodel.FinanceViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    viewModel: FinanceViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allTransactions by viewModel.uiState.collectAsStateWithLifecycle()
    val bcvUsdRate by viewModel.bcvUsdRate.collectAsStateWithLifecycle()
    val bcvEurRate by viewModel.bcvEurRate.collectAsStateWithLifecycle()
    val bcvLastUpdated by viewModel.bcvLastUpdated.collectAsStateWithLifecycle()
    val isFetchingBcv by viewModel.isFetchingBcv.collectAsStateWithLifecycle()
    val isBusinessMode by viewModel.isBusinessMode.collectAsStateWithLifecycle()
    val selectedCurrency by viewModel.selectedCurrency.collectAsStateWithLifecycle()
    val hideBalances by viewModel.hideBalances.collectAsStateWithLifecycle()

    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val creditPlans by viewModel.creditPlans.collectAsStateWithLifecycle()
    val paymentAccounts by viewModel.paymentAccounts.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val categoryBudgets by viewModel.categoryBudgets.collectAsStateWithLifecycle()
    val inventoryItems by viewModel.inventoryItems.collectAsStateWithLifecycle()
    val businessContacts by viewModel.businessContacts.collectAsStateWithLifecycle()

    val isAnalyzingAi by viewModel.isAnalyzingAi.collectAsStateWithLifecycle()
    val aiStatusMessage by viewModel.aiStatusMessage.collectAsStateWithLifecycle()

    // 0 = Inicio, 1 = Calculadora, 2 = Deudas/Cuotas, 3 = Pago Móvil, 4 = Presupuestos/Metas, 5 = Reportes
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var defaultAddIsIncome by remember { mutableStateOf(false) }
    var showEditBcvDialog by remember { mutableStateOf(false) }
    var showVoicePromptDialog by remember { mutableStateOf(false) }
    var showAiAssistantDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val filteredTransactions = remember(allTransactions, isBusinessMode) {
        allTransactions.filter { it.isBusiness == isBusinessMode }
    }

    val totalIncomeUsd = remember(filteredTransactions) {
        filteredTransactions.filter { it.isIncome }.sumOf { it.amount }
    }
    val totalExpenseUsd = remember(filteredTransactions) {
        filteredTransactions.filter { !it.isIncome }.sumOf { it.amount }
    }
    val netBalanceUsd = totalIncomeUsd - totalExpenseUsd

    // Launchers de Cámara, Galería y Voz con IA
    val cameraBitmapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            viewModel.analyzeReceiptImageWithAi(bitmap)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraBitmapLauncher.launch(null)
        } else {
            Toast.makeText(context, "Permiso de cámara requerido para escanear recibos", Toast.LENGTH_SHORT).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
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
                viewModel.analyzeReceiptImageWithAi(bitmap)
            } catch (_: Exception) {
                Toast.makeText(context, "No se pudo cargar la imagen del recibo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.analyzeVoiceCommandWithAi(spokenText)
            }
        }
    }

    fun launchVoiceRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta tu movimiento (ej: Gasté 25 dólares en mercado)")
        }
        try {
            speechRecognizerLauncher.launch(intent)
        } catch (_: Exception) {
            showVoicePromptDialog = true
        }
    }

    fun launchCameraScanner() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            cameraBitmapLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGalleryScanner() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        bottomBar = {
            AisoFinanceBottomPillBar(
                selectedTab = selectedTab,
                onSelectInicio = { selectedTab = 0 },
                onSelectPresupuestos = { selectedTab = 4 },
                onSelectAgregar = {
                    defaultAddIsIncome = false
                    showAddDialog = true
                },
                onSelectReportes = { selectedTab = 5 }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(padding)
        ) {
            // ================================================================
            // 1. CABECERA BLANCA LIMPIA (AISO Finanzas + Calculadora + Personal/Empresa)
            // ================================================================
            AisoFinanzasLightHeader(
                isBusinessMode = isBusinessMode,
                selectedTab = selectedTab,
                onBack = {
                    if (selectedTab != 0) {
                        selectedTab = 0
                    } else {
                        onBack()
                    }
                },
                onOpenCalculator = { selectedTab = 1 },
                onToggleBusinessMode = { viewModel.toggleBusinessMode(!isBusinessMode) },
                onOpenBcvDialog = { showEditBcvDialog = true }
            )

            // Barra de retorno rápido cuando estamos en un submódulo
            if (selectedTab != 0) {
                AisoSubmoduleBreadcrumbBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
            }

            // ================================================================
            // 2. CONTENIDO DEL MÓDULO SELECCIONADO
            // ================================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (selectedTab) {
                    0 -> {
                        LightDashboardTab(
                            viewModel = viewModel,
                            transactions = filteredTransactions,
                            netBalanceUsd = netBalanceUsd,
                            totalIncomeUsd = totalIncomeUsd,
                            totalExpenseUsd = totalExpenseUsd,
                            selectedCurrency = selectedCurrency,
                            bcvUsdRate = bcvUsdRate,
                            bcvEurRate = bcvEurRate,
                            bcvLastUpdated = bcvLastUpdated,
                            isFetchingBcv = isFetchingBcv,
                            hideBalances = hideBalances,
                            isBusinessMode = isBusinessMode,
                            isAnalyzingAi = isAnalyzingAi,
                            aiStatusMessage = aiStatusMessage,
                            onToggleHideBalances = { viewModel.toggleHideBalances() },
                            onSelectCurrency = { viewModel.selectDisplayCurrency(it) },
                            onRefreshBcv = { viewModel.fetchRealTimeBcvRate() },
                            onOpenManualBcv = { showEditBcvDialog = true },
                            onOpenEntrada = {
                                defaultAddIsIncome = true
                                showAddDialog = true
                            },
                            onOpenGasto = {
                                defaultAddIsIncome = false
                                showAddDialog = true
                            },
                            onOpenAiAssistant = { showAiAssistantDialog = true },
                            onNavigateToTab = { selectedTab = it }
                        )
                    }

                    1 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF0B132B))
                        ) {
                            FinanceCalculatorTab(
                                viewModel = viewModel,
                                bcvUsdRate = bcvUsdRate,
                                bcvEurRate = bcvEurRate,
                                isBusinessMode = isBusinessMode,
                                onTransactionLogged = { selectedTab = 0 }
                            )
                        }
                    }

                    2 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF0B132B))
                        ) {
                            FinanceDebtsAndCreditsTab(
                                viewModel = viewModel,
                                debts = debts,
                                creditPlans = creditPlans,
                                bcvUsdRate = bcvUsdRate
                            )
                        }
                    }

                    3 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF0B132B))
                        ) {
                            FinancePaymentBookTab(
                                viewModel = viewModel,
                                accounts = paymentAccounts,
                                bcvUsdRate = bcvUsdRate
                            )
                        }
                    }

                    4 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF0B132B))
                        ) {
                            FinanceGoalsAndBusinessTab(
                                viewModel = viewModel,
                                goals = savingsGoals,
                                budgets = categoryBudgets,
                                inventory = inventoryItems,
                                contacts = businessContacts,
                                transactions = filteredTransactions,
                                bcvUsdRate = bcvUsdRate
                            )
                        }
                    }

                    5 -> {
                        LightReportsTab(
                            viewModel = viewModel,
                            transactions = filteredTransactions,
                            totalIncomeUsd = totalIncomeUsd,
                            totalExpenseUsd = totalExpenseUsd,
                            netBalanceUsd = netBalanceUsd,
                            selectedCurrency = selectedCurrency,
                            bcvUsdRate = bcvUsdRate,
                            hideBalances = hideBalances,
                            isBusinessMode = isBusinessMode,
                            onAddMovement = { isInc ->
                                defaultAddIsIncome = isInc
                                showAddDialog = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddBimonetaryTransactionDialog(
            bcvUsdRate = bcvUsdRate,
            bcvEurRate = bcvEurRate,
            isBusinessMode = isBusinessMode,
            defaultCurrency = selectedCurrency,
            defaultIsIncome = defaultAddIsIncome,
            onDismiss = { showAddDialog = false },
            onConfirm = { description, amount, isIncome, category, currency ->
                viewModel.addTransaction(
                    description = description,
                    amount = amount,
                    isIncome = isIncome,
                    category = category,
                    currency = currency,
                    isBusiness = isBusinessMode
                )
                showAddDialog = false
            }
        )
    }

    if (showEditBcvDialog) {
        EditBcvRateDialog(
            currentUsdRate = bcvUsdRate,
            currentEurRate = bcvEurRate,
            onDismiss = { showEditBcvDialog = false },
            onSave = { newUsd, newEur ->
                viewModel.updateBcvRatesManually(newUsd, newEur)
                showEditBcvDialog = false
            }
        )
    }

    if (showVoicePromptDialog) {
        VoiceCommandTextFallbackDialog(
            onDismiss = { showVoicePromptDialog = false },
            onSubmit = { command ->
                viewModel.analyzeVoiceCommandWithAi(command)
                showVoicePromptDialog = false
            }
        )
    }

    if (showAiAssistantDialog) {
        AiFinancialAssistantDialog(
            totalIncomeUsd = totalIncomeUsd,
            totalExpenseUsd = totalExpenseUsd,
            netBalanceUsd = netBalanceUsd,
            bcvUsdRate = bcvUsdRate,
            transactions = filteredTransactions,
            isAnalyzingAi = isAnalyzingAi,
            aiStatusMessage = aiStatusMessage,
            onDismiss = { showAiAssistantDialog = false },
            onScanCamera = {
                showAiAssistantDialog = false
                launchCameraScanner()
            },
            onPickGallery = {
                showAiAssistantDialog = false
                launchGalleryScanner()
            },
            onVoiceCommand = {
                showAiAssistantDialog = false
                launchVoiceRecognition()
            },
            onWriteCommand = {
                showAiAssistantDialog = false
                showVoicePromptDialog = true
            }
        )
    }
}

// ============================================================================
// CABECERA BLANCA LIMPIA (IDÉNTICA AL DISEÑO DE REFERENCIA)
// ============================================================================
@Composable
private fun AisoFinanzasLightHeader(
    isBusinessMode: Boolean,
    selectedTab: Int,
    onBack: () -> Unit,
    onOpenCalculator: () -> Unit,
    onToggleBusinessMode: () -> Unit,
    onOpenBcvDialog: () -> Unit
) {
    Surface(
        color = Color.White,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Izquierda: Botón Atrás + Icono circular azul + Título "AISO Finanzas"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier
                        .size(34.dp)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFDBEAFE),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = null,
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "AISO\nFinanzas",
                    fontSize = 16.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
            }

            // Derecha: Icono Tasa/Ajuste + Icono Calculadora + Píldora "⇄ 👤 Personal" / "⇄ 🏢 Empresa"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onOpenBcvDialog,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = "Ajustar Tasa BCV",
                        tint = Color(0xFF334155),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onOpenCalculator,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Calculate,
                        contentDescription = "Calculadora BCV",
                        tint = if (selectedTab == 1) Color(0xFF1D4ED8) else Color(0xFF1E293B),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Píldora Personal / Empresa
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.clickable { onToggleBusinessMode() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = if (isBusinessMode) Icons.Default.Business else Icons.Default.Person,
                            contentDescription = null,
                            tint = Color(0xFF1E293B),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isBusinessMode) "Empresa" else "Personal",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// BARRA RÁPIDA DE SUBMÓDULOS CUANDO EL USUARIO SALE DE "INICIO"
// ============================================================================
@Composable
private fun AisoSubmoduleBreadcrumbBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf(
        0 to "Inicio",
        2 to "Deudas / Cuotas",
        4 to "Metas Ahorro",
        3 to "Pago Móvil",
        1 to "Calculadora",
        5 to "Reportes"
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tabs) { (tabIndex, label) ->
            val isSelected = selectedTab == tabIndex
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFFF1F5F9),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) Color(0xFF1D4ED8) else Color(0xFFE2E8F0)
                ),
                modifier = Modifier.clickable { onSelectTab(tabIndex) }
            ) {
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.White else Color(0xFF475569),
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                )
            }
        }
    }
}

// ============================================================================
// PANTALLA PRINCIPAL "INICIO" CON FONDO BLANCO (IDÉNTICA A LA IMAGEN)
// ============================================================================
@Composable
private fun LightDashboardTab(
    viewModel: FinanceViewModel,
    transactions: List<FinanceTransaction>,
    netBalanceUsd: Double,
    totalIncomeUsd: Double,
    totalExpenseUsd: Double,
    selectedCurrency: FinanceCurrency,
    bcvUsdRate: Double,
    bcvEurRate: Double,
    bcvLastUpdated: String,
    isFetchingBcv: Boolean,
    hideBalances: Boolean,
    isBusinessMode: Boolean,
    isAnalyzingAi: Boolean,
    aiStatusMessage: String?,
    onToggleHideBalances: () -> Unit,
    onSelectCurrency: (FinanceCurrency) -> Unit,
    onRefreshBcv: () -> Unit,
    onOpenManualBcv: () -> Unit,
    onOpenEntrada: () -> Unit,
    onOpenGasto: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onNavigateToTab: (Int) -> Unit
) {
    var currencyMenuExpanded by remember { mutableStateOf(false) }

    val netVes = netBalanceUsd * bcvUsdRate
    val eurToUsdRatio = if (bcvUsdRate > 0) bcvEurRate / bcvUsdRate else 1.08
    val netEur = if (eurToUsdRatio > 0) netBalanceUsd / eurToUsdRatio else netBalanceUsd

    val primaryBalanceText = remember(netBalanceUsd, netVes, netEur, selectedCurrency, hideBalances) {
        if (hideBalances) {
            "${selectedCurrency.symbol} ••••••"
        } else {
            when (selectedCurrency) {
                FinanceCurrency.VES -> "Bs. ${String.format(Locale.US, "%,.2f", netVes)}"
                FinanceCurrency.USD -> "$${String.format(Locale.US, "%,.2f", netBalanceUsd)}"
                FinanceCurrency.EUR -> "€${String.format(Locale.US, "%,.2f", netEur)}"
            }
        }
    }

    val currentMonthYear = remember {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
        sdf.format(Date()).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "ES")) else it.toString() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
    ) {
        // ====================================================================
        // 1. TARJETA HERO AZUL A TEAL (TASAS BCV + BALANCE TOTAL)
        // ====================================================================
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 8.dp,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF1E3A8A),
                                    Color(0xFF1D4ED8),
                                    Color(0xFF0D9488)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(1000f, 900f)
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF2DD4BF).copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.9f, size.height * 0.85f),
                                    radius = size.width * 0.6f
                                ),
                                center = Offset(size.width * 0.9f, size.height * 0.85f),
                                radius = size.width * 0.6f
                            )
                        }
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Fila Superior: Píldoras USD y EUR + Botón Refrescar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.clickable { onOpenManualBcv() }
                                ) {
                                    Text(
                                        text = "USD: Bs. ${String.format(Locale.US, "%.4f", bcvUsdRate)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.clickable { onOpenManualBcv() }
                                ) {
                                    Text(
                                        text = "EUR: Bs. ${String.format(Locale.US, "%.4f", bcvEurRate)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onRefreshBcv,
                                enabled = !isFetchingBcv,
                                modifier = Modifier.size(30.dp)
                            ) {
                                if (isFetchingBcv) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Actualizar BCV",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Subtítulo Oficial BCV
                        Text(
                            text = "Oficial BCV • $bcvLastUpdated",
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Fila Balance Total + Ojo + Selector Moneda (VES ▾ / USD ▾ / EUR ▾)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Balance Total",
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = if (hideBalances) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar u ocultar saldo",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .size(17.dp)
                                        .clickable { onToggleHideBalances() }
                                )
                            }

                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.clickable { currencyMenuExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = selectedCurrency.code,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = currencyMenuExpanded,
                                    onDismissRequest = { currencyMenuExpanded = false }
                                ) {
                                    FinanceCurrency.entries.forEach { currency ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${currency.code} (${currency.symbol})",
                                                    fontWeight = if (currency == selectedCurrency) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                onSelectCurrency(currency)
                                                currencyMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Monto Principal Grande
                        Text(
                            text = primaryBalanceText,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = (-0.5).sp
                        )

                        // Fila Inferior: ~ $0.00 USD a la izquierda y ~ €0.00 EUR a la derecha
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hideBalances) "~ $•••• USD" else "~ $${String.format(Locale.US, "%,.2f", netBalanceUsd)} USD",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = if (hideBalances) "~ €•••• EUR" else "~ €${String.format(Locale.US, "%,.2f", netEur)} EUR",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 2. FILA DE 4 ICONOS CIRCULARES PASTEL (Deudas, Metas, Pago Móvil, Calculadora)
        // ====================================================================
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PastelCircleQuickAction(
                    title = "Deudas / Cuotas",
                    icon = Icons.Default.LocalOffer,
                    circleBg = Color(0xFFFCE7F3),
                    iconTint = Color(0xFFEC4899),
                    onClick = { onNavigateToTab(2) }
                )
                PastelCircleQuickAction(
                    title = "Metas Ahorro",
                    icon = Icons.Default.Savings,
                    circleBg = Color(0xFFDCFCE7),
                    iconTint = Color(0xFF10B981),
                    onClick = { onNavigateToTab(4) }
                )
                PastelCircleQuickAction(
                    title = "Pago Móvil",
                    icon = Icons.Default.QrCode2,
                    circleBg = Color(0xFFE0F2FE),
                    iconTint = Color(0xFF0284C7),
                    onClick = { onNavigateToTab(3) }
                )
                PastelCircleQuickAction(
                    title = "Calculadora",
                    icon = Icons.Default.Calculate,
                    circleBg = Color(0xFFFEF9C3),
                    iconTint = Color(0xFFD97706),
                    onClick = { onNavigateToTab(1) }
                )
            }
        }

        // ====================================================================
        // 3. TARJETA BLANCA "Asistente Financiero IA"
        // ====================================================================
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAiAssistant() }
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
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1D4ED8),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Asistente Financiero IA",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8)
                                )
                                Text(
                                    text = "¿Cuánto gasté este mes? Comparar con el anterior...",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF64748B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir Asistente Financiero IA",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = isAnalyzingAi || !aiStatusMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEFF6FF),
                            border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isAnalyzingAi) {
                                        CircularProgressIndicator(
                                            color = Color(0xFF1D4ED8),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = aiStatusMessage ?: "Analizando con AISO IA...",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E3A8A)
                                    )
                                }
                                if (!isAnalyzingAi) {
                                    IconButton(
                                        onClick = { viewModel.clearAiStatusMessage() },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar",
                                            tint = Color(0xFF64748B),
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

        // ====================================================================
        // 4. BOTONES GEMELOS: "↑ Entrada" (VERDE) Y "↓ Gasto" (ROJO)
        // ====================================================================
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onOpenEntrada,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Entrada",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Button(
                    onClick = onOpenGasto,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Gasto",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // ====================================================================
        // 5. TARJETA BLANCA "Resumen Mensual" (Ingresos, Gastos y Balance Neto)
        // ====================================================================
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Encabezado Resumen Mensual
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEFF6FF),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Resumen Mensual",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F172A)
                                )
                                Text(
                                    text = currentMonthYear,
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }

                        Text(
                            text = "1 USD = Bs. ${String.format(Locale.US, "%.2f", bcvUsdRate)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF64748B)
                        )
                    }

                    // Tarjetas Gemelas: Ingresos (Verde Pastel) y Gastos (Rojo Pastel)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Tarjeta Ingresos
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, Color(0xFFDCFCE7)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFDCFCE7),
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowUpward,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Ingresos",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF475569)
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = if (hideBalances) "$•••• USD" else "$${String.format(Locale.US, "%,.2f", totalIncomeUsd)} USD",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF10B981)
                                )
                                Text(
                                    text = if (hideBalances) "Bs. ••••" else "Bs. ${String.format(Locale.US, "%,.2f", totalIncomeUsd * bcvUsdRate)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }

                        // Tarjeta Gastos
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFEE2E2)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFFEE2E2),
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowDownward,
                                                contentDescription = null,
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Gastos",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF475569)
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = if (hideBalances) "$•••• USD" else "$${String.format(Locale.US, "%,.2f", totalExpenseUsd)} USD",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFEF4444)
                                )
                                Text(
                                    text = if (hideBalances) "Bs. ••••" else "Bs. ${String.format(Locale.US, "%,.2f", totalExpenseUsd * bcvUsdRate)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }

                    // Barra Inferior "Balance Neto"
                    val isPositiveNet = netBalanceUsd >= 0.0
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isPositiveNet) Color(0xFFF0FDF4) else Color(0xFFFEF2F2),
                        border = BorderStroke(
                            1.dp,
                            if (isPositiveNet) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isPositiveNet) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = if (isPositiveNet) Color(0xFF10B981) else Color(0xFFEF4444),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Balance Neto",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B)
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                val sign = if (isPositiveNet) "+" else ""
                                Text(
                                    text = if (hideBalances) "$•••• USD" else "$sign$${String.format(Locale.US, "%,.2f", netBalanceUsd)} USD",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isPositiveNet) Color(0xFF10B981) else Color(0xFFEF4444)
                                )
                                Text(
                                    text = if (hideBalances) "Bs. ••••" else "Bs. ${String.format(Locale.US, "%,.2f", netBalanceUsd * bcvUsdRate)}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ====================================================================
        // 6. MOVIMIENTOS RECIENTES EN TARJETAS BLANCAS
        // ====================================================================
        if (transactions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBusinessMode) "Movimientos de Empresa (${transactions.size})" else "Movimientos Recientes (${transactions.size})",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Ver todos",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2563EB),
                        modifier = Modifier.clickable { onNavigateToTab(5) }
                    )
                }
            }

            items(transactions.take(10), key = { it.id }) { transaction ->
                LightBimonetaryTransactionCard(
                    transaction = transaction,
                    selectedCurrency = selectedCurrency,
                    bcvUsdRate = bcvUsdRate,
                    hideBalances = hideBalances,
                    viewModel = viewModel,
                    onDelete = { viewModel.deleteTransaction(transaction) }
                )
            }
        }
    }
}

// ============================================================================
// BOTÓN CIRCULAR PASTEL DE ACCESO RÁPIDO (4 ICONOS EN FILA)
// ============================================================================
@Composable
private fun PastelCircleQuickAction(
    title: String,
    icon: ImageVector,
    circleBg: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = circleBg,
            modifier = Modifier.size(52.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF334155),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

// ============================================================================
// TARJETA DE TRANSACCIÓN CON DISEÑO BLANCO LIMPIO
// ============================================================================
@Composable
private fun LightBimonetaryTransactionCard(
    transaction: FinanceTransaction,
    selectedCurrency: FinanceCurrency,
    bcvUsdRate: Double,
    hideBalances: Boolean,
    viewModel: FinanceViewModel,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault()) }
    val dateString = formatter.format(Date(transaction.timestamp))
    val convertedAmount = viewModel.convertFromUsd(transaction.amount, selectedCurrency)
    val amountInVes = transaction.amount * bcvUsdRate
    val accentColor = if (transaction.isIncome) Color(0xFF10B981) else Color(0xFFEF4444)
    val badgeBg = if (transaction.isIncome) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (transaction.isIncome) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = transaction.description,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFEFF6FF)
                        ) {
                            Text(
                                text = transaction.category,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2563EB),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = dateString,
                            fontSize = 10.5.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                val sign = if (transaction.isIncome) "+" else "-"
                Text(
                    text = if (hideBalances) {
                        "$sign${selectedCurrency.symbol} ••••"
                    } else {
                        "$sign${selectedCurrency.symbol} ${String.format(Locale.US, "%,.2f", convertedAmount)}"
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = accentColor
                )
                Text(
                    text = if (hideBalances) {
                        "Bs. ••••"
                    } else {
                        "Bs. ${String.format(Locale.US, "%,.2f", amountInVes)} ($${String.format(Locale.US, "%.2f", transaction.amount)})"
                    },
                    fontSize = 10.5.sp,
                    color = Color(0xFF64748B)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Eliminar",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ============================================================================
// PESTAÑA "REPORTES" CON FONDO BLANCO
// ============================================================================
@Composable
private fun LightReportsTab(
    viewModel: FinanceViewModel,
    transactions: List<FinanceTransaction>,
    totalIncomeUsd: Double,
    totalExpenseUsd: Double,
    netBalanceUsd: Double,
    selectedCurrency: FinanceCurrency,
    bcvUsdRate: Double,
    hideBalances: Boolean,
    isBusinessMode: Boolean,
    onAddMovement: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBusinessMode) "Reporte General de Empresa" else "Reporte e Historial de Movimientos",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Ingresos", fontSize = 11.sp, color = Color(0xFF64748B))
                            Text(
                                text = "$${String.format(Locale.US, "%,.2f", totalIncomeUsd)} USD",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF10B981)
                            )
                        }
                        Column {
                            Text("Total Gastos", fontSize = 11.sp, color = Color(0xFF64748B))
                            Text(
                                text = "$${String.format(Locale.US, "%,.2f", totalExpenseUsd)} USD",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFEF4444)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Balance Neto", fontSize = 11.sp, color = Color(0xFF64748B))
                            Text(
                                text = "$${String.format(Locale.US, "%,.2f", netBalanceUsd)} USD",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (netBalanceUsd >= 0) Color(0xFF1D4ED8) else Color(0xFFEF4444)
                            )
                        }
                    }
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Aún no hay movimientos registrados",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Registra tu primera Entrada o Gasto para ver el reporte detallado aquí.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onAddMovement(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                            ) {
                                Text("↑ Entrada", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onAddMovement(false) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                            ) {
                                Text("↓ Gasto", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(transactions, key = { it.id }) { transaction ->
                LightBimonetaryTransactionCard(
                    transaction = transaction,
                    selectedCurrency = selectedCurrency,
                    bcvUsdRate = bcvUsdRate,
                    hideBalances = hideBalances,
                    viewModel = viewModel,
                    onDelete = { viewModel.deleteTransaction(transaction) }
                )
            }
        }
    }
}

// ============================================================================
// BARRA INFERIOR FLOTANTE BLANCA (Inicio • Presupuestos • Agregar • Reportes)
// ============================================================================
@Composable
private fun AisoFinanceBottomPillBar(
    selectedTab: Int,
    onSelectInicio: () -> Unit,
    onSelectPresupuestos: () -> Unit,
    onSelectAgregar: () -> Unit,
    onSelectReportes: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color.White,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomPillNavItem(
                    label = "Inicio",
                    icon = Icons.Default.Home,
                    isSelected = selectedTab == 0,
                    onClick = onSelectInicio
                )
                BottomPillNavItem(
                    label = "Presupuestos",
                    icon = Icons.Default.PieChart,
                    isSelected = selectedTab == 4,
                    onClick = onSelectPresupuestos
                )
                BottomPillNavItem(
                    label = "Agregar",
                    icon = Icons.Default.AddCircle,
                    isSelected = false,
                    onClick = onSelectAgregar
                )
                BottomPillNavItem(
                    label = "Reportes",
                    icon = Icons.Default.FormatListBulleted,
                    isSelected = selectedTab == 5,
                    onClick = onSelectReportes
                )
            }
        }
    }
}

@Composable
private fun BottomPillNavItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isSelected) Color(0xFFE0F2FE) else Color.Transparent,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isSelected) Color(0xFF0F172A) else Color(0xFF334155),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (isSelected) Color(0xFF0F172A) else Color(0xFF475569)
        )
    }
}

// ============================================================================
// MODAL DEL ASISTENTE FINANCIERO AISO IA (ANÁLISIS + CÁMARA + GALERÍA + VOZ)
// ============================================================================
@Composable
private fun AiFinancialAssistantDialog(
    totalIncomeUsd: Double,
    totalExpenseUsd: Double,
    netBalanceUsd: Double,
    bcvUsdRate: Double,
    transactions: List<FinanceTransaction>,
    isAnalyzingAi: Boolean,
    aiStatusMessage: String?,
    onDismiss: () -> Unit,
    onScanCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onVoiceCommand: () -> Unit,
    onWriteCommand: () -> Unit
) {
    val topCategory = remember(transactions) {
        transactions
            .filter { !it.isIncome }
            .groupBy { it.category }
            .maxByOrNull { entry -> entry.value.sumOf { it.amount } }
            ?.key ?: "Sin gastos aún"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1D4ED8),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Asistente Financiero AISO IA",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Análisis inteligente, escáner y voz",
                        fontSize = 11.5.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "📊 Diagnóstico del Mes",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8)
                        )
                        Text(
                            text = "• Gastos del mes: $${String.format(Locale.US, "%,.2f", totalExpenseUsd)} USD (Bs. ${String.format(Locale.US, "%,.2f", totalExpenseUsd * bcvUsdRate)})\n" +
                                "• Ingresos del mes: $${String.format(Locale.US, "%,.2f", totalIncomeUsd)} USD\n" +
                                "• Mayor categoría de gasto: $topCategory\n" +
                                "• Balance neto: $${String.format(Locale.US, "%,.2f", netBalanceUsd)} USD",
                            fontSize = 12.sp,
                            color = Color(0xFF1E293B)
                        )
                    }
                }

                Text(
                    text = "Registrar movimiento automático con AISO IA:",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onScanCamera,
                        enabled = !isAnalyzingAi,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cámara", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        enabled = !isAnalyzingAi,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galería", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onVoiceCommand,
                        enabled = !isAnalyzingAi,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Dictar Voz", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onWriteCommand,
                        enabled = !isAnalyzingAi,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Escribir IA", fontSize = 12.sp)
                    }
                }

                if (!aiStatusMessage.isNullOrBlank()) {
                    Text(
                        text = aiStatusMessage,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF10B981)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
            }
        }
    )
}

// ============================================================================
// DIÁLOGOS DE REGISTRO MANUAL BIMONETARIO, TASA BCV Y COMANDO DE VOZ IA
// ============================================================================
@Composable
private fun AddBimonetaryTransactionDialog(
    bcvUsdRate: Double,
    bcvEurRate: Double,
    isBusinessMode: Boolean,
    defaultCurrency: FinanceCurrency,
    defaultIsIncome: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Boolean, String, FinanceCurrency) -> Unit
) {
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isIncome by remember { mutableStateOf(defaultIsIncome) }
    var currency by remember { mutableStateOf(defaultCurrency) }
    val categories = remember(isBusinessMode) {
        if (isBusinessMode) {
            listOf("Ventas", "Inventario", "Operación", "Servicios", "Proveedores", "General")
        } else {
            listOf("Alimentación", "Transporte", "Servicios", "Salud", "Ingresos", "General")
        }
    }
    var category by remember {
        mutableStateOf(if (defaultIsIncome) categories.firstOrNull { it == "Ingresos" || it == "Ventas" } ?: categories.first() else categories.first())
    }

    val numericAmount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val previewVes = when (currency) {
        FinanceCurrency.USD -> numericAmount * bcvUsdRate
        FinanceCurrency.VES -> numericAmount
        FinanceCurrency.EUR -> numericAmount * bcvEurRate
    }
    val previewUsd = when (currency) {
        FinanceCurrency.USD -> numericAmount
        FinanceCurrency.VES -> if (bcvUsdRate > 0) numericAmount / bcvUsdRate else 0.0
        FinanceCurrency.EUR -> if (bcvUsdRate > 0) numericAmount * (bcvEurRate / bcvUsdRate) else numericAmount
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isIncome) "Registrar Entrada" else "Registrar Gasto",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isIncome,
                        onClick = { isIncome = true },
                        label = { Text("↑ Entrada") }
                    )
                    FilterChip(
                        selected = !isIncome,
                        onClick = { isIncome = false },
                        label = { Text("↓ Gasto") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceCurrency.entries.forEach { curr ->
                        FilterChip(
                            selected = currency == curr,
                            onClick = { currency = curr },
                            label = { Text("${curr.symbol} (${curr.code})", fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto en ${currency.code} (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (numericAmount > 0) {
                    Text(
                        text = "Equivale a: $${String.format(Locale.US, "%.2f", previewUsd)} USD  •  Bs. ${String.format(Locale.US, "%,.2f", previewVes)}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF059669)
                    )
                }

                Text("Categoría:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (description.isNotBlank() && numericAmount > 0) {
                        onConfirm(description.trim(), numericAmount, isIncome, category, currency)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isIncome) Color(0xFF10B981) else Color(0xFFEF4444)
                ),
                enabled = description.isNotBlank() && numericAmount > 0
            ) {
                Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun EditBcvRateDialog(
    currentUsdRate: Double,
    currentEurRate: Double,
    onDismiss: () -> Unit,
    onSave: (Double, Double) -> Unit
) {
    var usdText by remember { mutableStateOf(String.format(Locale.US, "%.4f", currentUsdRate)) }
    var eurText by remember { mutableStateOf(String.format(Locale.US, "%.4f", currentEurRate)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar Tasa Oficial BCV", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "AISO Finanzas sincroniza la tasa BCV en tiempo real automáticamente, o puedes definirla manualmente:",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )
                OutlinedTextField(
                    value = usdText,
                    onValueChange = { usdText = it },
                    label = { Text("Tasa USD ($ a Bs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = eurText,
                    onValueChange = { eurText = it },
                    label = { Text("Tasa EUR (€ a Bs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val u = usdText.replace(",", ".").toDoubleOrNull() ?: currentUsdRate
                    val e = eurText.replace(",", ".").toDoubleOrNull() ?: currentEurRate
                    onSave(u, e)
                }
            ) {
                Text("Actualizar Tasa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun VoiceCommandTextFallbackDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var commandText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registro Inteligente con IA", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Escribe o dicta con tu teclado un movimiento en lenguaje natural (en $, Bs o €):",
                    fontSize = 12.sp,
                    color = Color(0xFF475569)
                )
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    label = { Text("Ej: Cobré 45 dólares por asesoría / Gasté 1800 bolívares en almuerzo") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (commandText.isNotBlank()) {
                        onSubmit(commandText.trim())
                    }
                }
            ) {
                Text("Analizar y Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
