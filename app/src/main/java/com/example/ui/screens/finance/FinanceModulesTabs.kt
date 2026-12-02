package com.example.ui.screens.finance

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FinanceTransaction
import com.example.model.*
import com.example.viewmodel.FinanceViewModel
import java.util.Locale

// ============================================================================
// 2. CALCULADORA FINANCIERA BCV CON CONVERSIÓN INMEDIATA Y REGISTRO DIRECTO
// ============================================================================
@Composable
fun FinanceCalculatorTab(
    viewModel: FinanceViewModel,
    bcvUsdRate: Double,
    bcvEurRate: Double,
    isBusinessMode: Boolean,
    onTransactionLogged: () -> Unit
) {
    val context = LocalContext.current
    var direction by remember { mutableStateOf(ConversionDirection.USD_TO_VES) }
    var expression by remember { mutableStateOf("0") }
    var conceptText by remember { mutableStateOf("") }
    var selectedCategory by remember {
        mutableStateOf(if (isBusinessMode) "Ventas" else "Alimentación")
    }

    val categories = remember(isBusinessMode) {
        if (isBusinessMode) {
            listOf("Ventas", "Inventario", "Operación", "Servicios", "Marketing", "Proveedores", "General")
        } else {
            listOf("Alimentación", "Transporte", "Servicios", "Salud", "Hogar", "Ingresos", "General")
        }
    }

    val evaluatedInput = remember(expression) {
        evaluateSimpleMathExpression(expression)
    }

    val convertedValue = remember(evaluatedInput, direction, bcvUsdRate, bcvEurRate) {
        when (direction) {
            ConversionDirection.USD_TO_VES -> evaluatedInput * bcvUsdRate
            ConversionDirection.VES_TO_USD -> if (bcvUsdRate > 0) evaluatedInput / bcvUsdRate else 0.0
            ConversionDirection.EUR_TO_VES -> evaluatedInput * bcvEurRate
            ConversionDirection.VES_TO_EUR -> if (bcvEurRate > 0) evaluatedInput / bcvEurRate else 0.0
        }
    }

    val sourceCurrency = remember(direction) {
        when (direction) {
            ConversionDirection.USD_TO_VES -> FinanceCurrency.USD
            ConversionDirection.VES_TO_USD -> FinanceCurrency.VES
            ConversionDirection.EUR_TO_VES -> FinanceCurrency.EUR
            ConversionDirection.VES_TO_EUR -> FinanceCurrency.VES
        }
    }

    fun appendToken(token: String) {
        if (expression == "0" && token in listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")) {
            expression = token
        } else {
            expression += token
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Interruptor de conversión inmediata ($ ↔ Bs y € ↔ Bs a tasa BCV)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ConversionDirection.entries) { dir ->
                val isSelected = direction == dir
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFF111C35),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) Color(0xFF34D399) else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier.clickable { direction = dir }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CurrencyExchange,
                            contentDescription = null,
                            tint = if (isSelected) Color(0xFF34D399) else Color(0xFF94A3B8),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = dir.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isSelected) Color.White else Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }

        // Pantalla Dual Holográfica de la Calculadora BCV
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0F172A),
            shadowElevation = 10.dp,
            border = BorderStroke(
                1.4.dp,
                Brush.horizontalGradient(
                    listOf(Color(0xFF38BDF8), Color(0xFF10B981))
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0F172A), Color(0xFF111C35))
                        )
                    )
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.08f)
                    ) {
                        Text(
                            text = "BCV: 1$ = Bs.${String.format(Locale.US, "%.2f", bcvUsdRate)} • 1€ = Bs.${String.format(Locale.US, "%.2f", bcvEurRate)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF7DD3FC),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, Color(0xFFFDE047)),
                        modifier = Modifier.clickable {
                            direction = when (direction) {
                                ConversionDirection.USD_TO_VES -> ConversionDirection.VES_TO_USD
                                ConversionDirection.VES_TO_USD -> ConversionDirection.USD_TO_VES
                                ConversionDirection.EUR_TO_VES -> ConversionDirection.VES_TO_EUR
                                ConversionDirection.VES_TO_EUR -> ConversionDirection.EUR_TO_VES
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SyncAlt,
                                contentDescription = "Invertir",
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(14.dp)
                            )
                            Text("Invertir", fontSize = 10.5.sp, color = Color(0xFFFDE047), fontWeight = FontWeight.Black)
                        }
                    }
                }

                Text(
                    text = "${direction.fromSymbol} $expression",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONVERSIÓN INMEDIATA BCV",
                        fontSize = 10.5.sp,
                        color = Color(0xFF94A3B8),
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${direction.toSymbol} ${String.format(Locale.US, "%,.2f", convertedValue)}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF34D399)
                    )
                }

                // Desglose Fiscal Rápido en Vivo (IVA 16%)
                if (evaluatedInput > 0.0) {
                    val ivaAmount = evaluatedInput * 0.16
                    val totalWithIva = evaluatedInput + ivaAmount
                    val baseIfIncluded = evaluatedInput / 1.16
                    val ivaIfIncluded = evaluatedInput - baseIfIncluded
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "IVA 16%: ${direction.fromSymbol}${String.format(Locale.US, "%,.2f", ivaAmount)} → Total: ${direction.fromSymbol}${String.format(Locale.US, "%,.2f", totalWithIva)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE047)
                        )
                        Text(
                            text = "Base(÷1.16): ${direction.fromSymbol}${String.format(Locale.US, "%,.2f", baseIfIncluded)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF7DD3FC)
                        )
                    }
                }
            }
        }

        // Barra Rápida de IVA 16%, Base Imponible, Retención 75% e IGTF 3%
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "⚡ CÁLCULO RÁPIDO DE IVA 16% & FACTURACIÓN",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFDE047),
                letterSpacing = 0.4.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF064E3B).copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (evaluatedInput > 0) {
                                expression = formatCleanNumber(evaluatedInput * 1.16)
                                Toast.makeText(context, "✅ +16% IVA sumado al monto", Toast.LENGTH_SHORT).show()
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("+ IVA 16%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF34D399))
                        Text("Sumar (×1.16)", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.85f))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0C4A6E).copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (evaluatedInput > 0) {
                                expression = formatCleanNumber(evaluatedInput / 1.16)
                                Toast.makeText(context, "🧾 Base Imponible sin IVA (÷1.16)", Toast.LENGTH_SHORT).show()
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Base s/IVA", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF38BDF8))
                        Text("Quitar (÷1.16)", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.85f))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF78350F).copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, Color(0xFFFDE047)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (evaluatedInput > 0) {
                                expression = formatCleanNumber(evaluatedInput * 0.16)
                                Toast.makeText(context, "💡 Monto exacto del 16% de IVA", Toast.LENGTH_SHORT).show()
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Solo IVA 16%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFFFDE047))
                        Text("Impuesto (×0.16)", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickTaxChips = listOf(
                    Triple("🛡️ Neto c/Ret. 75% IVA", Color(0xFFC084FC)) {
                        if (evaluatedInput > 0) {
                            // Base + 25% del IVA (ya que 75% del 16% = 12% se retiene, queda +4%)
                            expression = formatCleanNumber(evaluatedInput * 1.04)
                            Toast.makeText(context, "🛡️ Neto a pagar con Retención 75% IVA", Toast.LENGTH_SHORT).show()
                        }
                    },
                    Triple("💳 +IVA 16% +IGTF 3%", Color(0xFFFB7185)) {
                        if (evaluatedInput > 0) {
                            expression = formatCleanNumber(evaluatedInput * 1.16 * 1.03)
                            Toast.makeText(context, "💳 Sumado IVA 16% + IGTF 3%", Toast.LENGTH_SHORT).show()
                        }
                    },
                    Triple("🏷️ -10% Descuento", Color(0xFF38BDF8)) {
                        if (evaluatedInput > 0) {
                            expression = formatCleanNumber(evaluatedInput * 0.90)
                        }
                    },
                    Triple("🏷️ -15% Descuento", Color(0xFF38BDF8)) {
                        if (evaluatedInput > 0) {
                            expression = formatCleanNumber(evaluatedInput * 0.85)
                        }
                    },
                    Triple("📈 +30% Margen", Color(0xFF34D399)) {
                        if (evaluatedInput > 0) {
                            expression = formatCleanNumber(evaluatedInput * 1.30)
                        }
                    }
                )
                items(quickTaxChips) { (label, accent, action) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF111C35),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { action() }
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Concepto y Categoría para registro directo
        OutlinedTextField(
            value = conceptText,
            onValueChange = { conceptText = it },
            label = { Text("Concepto opcional (ej. Almuerzo, Venta, Servicio)", color = Color(0xFF94A3B8)) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF38BDF8),
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                focusedContainerColor = Color(0xFF111C35),
                unfocusedContainerColor = Color(0xFF111C35)
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
                val isSelected = selectedCategory == cat
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF111C35),
                    border = BorderStroke(1.dp, if (isSelected) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.clickable { selectedCategory = cat }
                ) {
                    Text(
                        text = cat,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) Color(0xFF060B19) else Color(0xFFCBD5E1),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Botones de Registro Directo como Entrada o Gasto
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    if (evaluatedInput > 0) {
                        val desc = conceptText.ifBlank { "Entrada desde Calculadora ($selectedCategory)" }
                        viewModel.addTransaction(
                            description = desc,
                            amount = evaluatedInput,
                            isIncome = true,
                            category = selectedCategory,
                            currency = sourceCurrency,
                            isBusiness = isBusinessMode
                        )
                        Toast.makeText(context, "✅ Registrado como Entrada", Toast.LENGTH_SHORT).show()
                        expression = "0"
                        conceptText = ""
                        onTransactionLogged()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.NorthEast, contentDescription = null, tint = Color(0xFF042F2E), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("+ Registrar Entrada", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
            }

            Button(
                onClick = {
                    if (evaluatedInput > 0) {
                        val desc = conceptText.ifBlank { "Gasto desde Calculadora ($selectedCategory)" }
                        viewModel.addTransaction(
                            description = desc,
                            amount = evaluatedInput,
                            isIncome = false,
                            category = selectedCategory,
                            currency = sourceCurrency,
                            isBusiness = isBusinessMode
                        )
                        Toast.makeText(context, "🔻 Registrado como Gasto", Toast.LENGTH_SHORT).show()
                        expression = "0"
                        conceptText = ""
                        onTransactionLogged()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Default.SouthWest, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("- Registrar Gasto", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White)
            }
        }

        // Teclado numérico táctil estilo Glassmorphism Oscuro
        val padRows = listOf(
            listOf("C", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", "00", ".", "=")
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            padRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { key ->
                        val isOperator = key in listOf("÷", "×", "-", "+", "=")
                        val isAction = key in listOf("C", "⌫", "%")
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                key == "=" -> Color(0xFF38BDF8)
                                isOperator -> Color(0xFF1E293B)
                                isAction -> Color(0xFF172554)
                                else -> Color(0xFF111C35)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    key == "=" -> Color(0xFF7DD3FC)
                                    isOperator -> Color(0xFF38BDF8).copy(alpha = 0.4f)
                                    else -> Color.White.copy(alpha = 0.1f)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clickable {
                                    when (key) {
                                        "C" -> expression = "0"
                                        "⌫" -> {
                                            expression = if (expression.length > 1) {
                                                expression.dropLast(1)
                                            } else {
                                                "0"
                                            }
                                        }
                                        "=" -> {
                                            expression = formatCleanNumber(evaluatedInput)
                                        }
                                        "%" -> {
                                            expression = formatCleanNumber(evaluatedInput / 100.0)
                                        }
                                        else -> appendToken(key)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        key == "=" -> Color(0xFF060B19)
                                        isOperator -> Color(0xFF38BDF8)
                                        isAction -> Color(0xFFFDE047)
                                        else -> Color.White
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun evaluateSimpleMathExpression(expr: String): Double {
    val sanitized = expr.replace("×", "*").replace("÷", "/").replace(",", ".").trim()
    if (sanitized.isBlank()) return 0.0
    return try {
        val tokens = Regex("""(\d+\.?\d*)|([+\-*/])""").findAll(sanitized).map { it.value }.toList()
        if (tokens.isEmpty()) return 0.0
        var total = tokens.first().toDoubleOrNull() ?: 0.0
        var i = 1
        while (i < tokens.size - 1) {
            val op = tokens[i]
            val nextVal = tokens[i + 1].toDoubleOrNull() ?: 0.0
            when (op) {
                "+" -> total += nextVal
                "-" -> total -= nextVal
                "*" -> total *= nextVal
                "/" -> if (nextVal != 0.0) total /= nextVal
            }
            i += 2
        }
        total
    } catch (_: Exception) {
        0.0
    }
}

private fun formatCleanNumber(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

// ============================================================================
// 3. CONTROL DE DEUDAS Y APPS DE CRÉDITO POR CUOTAS (CASHEA, KRECE, WEPA, CHOLLO)
// ============================================================================
@Composable
fun FinanceDebtsAndCreditsTab(
    viewModel: FinanceViewModel,
    debts: List<DebtRecord>,
    creditPlans: List<CreditInstallmentPlan>,
    bcvUsdRate: Double
) {
    var activeSection by remember { mutableIntStateOf(0) }
    var showAddDebtDialog by remember { mutableStateOf(false) }
    var showAddCreditDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Selector superior Glassmorphic: Apps por Cuotas vs Control de Deudas
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (activeSection == 0) Color(0xFFFACC15).copy(alpha = 0.18f) else Color(0xFF111C35),
                border = BorderStroke(
                    width = if (activeSection == 0) 1.4.dp else 1.dp,
                    color = if (activeSection == 0) Color(0xFFFACC15) else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clickable { activeSection = 0 }
            ) {
                Text(
                    text = "🛍️ Cashea • Krece • WEPA • Chollo",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    color = if (activeSection == 0) Color(0xFFFDE047) else Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (activeSection == 1) Color(0xFF38BDF8).copy(alpha = 0.18f) else Color(0xFF111C35),
                border = BorderStroke(
                    width = if (activeSection == 1) 1.4.dp else 1.dp,
                    color = if (activeSection == 1) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clickable { activeSection = 1 }
            ) {
                Text(
                    text = "🤝 Deudas (Por Pagar / Cobrar)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    color = if (activeSection == 1) Color(0xFF7DD3FC) else Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                )
            }
        }

        if (activeSection == 0) {
            CreditAppsInstallmentSection(
                viewModel = viewModel,
                creditPlans = creditPlans,
                bcvUsdRate = bcvUsdRate,
                onOpenNewPlanDialog = { showAddCreditDialog = true }
            )
        } else {
            DebtsManagerSection(
                viewModel = viewModel,
                debts = debts,
                bcvUsdRate = bcvUsdRate,
                onOpenNewDebtDialog = { showAddDebtDialog = true }
            )
        }
    }

    if (showAddCreditDialog) {
        AddCreditPlanDialog(
            bcvUsdRate = bcvUsdRate,
            onDismiss = { showAddCreditDialog = false },
            onConfirm = { platform, item, totalUsd, initialPct, installments, logInitial ->
                viewModel.addCreditInstallmentPlan(platform, item, totalUsd, initialPct, installments, logInitial)
                showAddCreditDialog = false
            }
        )
    }

    if (showAddDebtDialog) {
        AddDebtDialog(
            onDismiss = { showAddDebtDialog = false },
            onConfirm = { person, concept, amountUsd, dueDate, type ->
                viewModel.addDebt(person, concept, amountUsd, dueDate, type)
                showAddDebtDialog = false
            }
        )
    }
}

@Composable
private fun CreditAppsInstallmentSection(
    viewModel: FinanceViewModel,
    creditPlans: List<CreditInstallmentPlan>,
    bcvUsdRate: Double,
    onOpenNewPlanDialog: () -> Unit
) {
    var selectedPlatform by remember { mutableStateOf(CreditAppPlatform.CASHEA) }
    var quickAmountText by remember { mutableStateOf("120") }
    var quickInitialPct by remember { mutableIntStateOf(selectedPlatform.defaultInitialPercent) }
    var quickInstallments by remember { mutableIntStateOf(selectedPlatform.defaultInstallments) }

    val quickTotal = quickAmountText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val quickInitialUsd = quickTotal * (quickInitialPct / 100.0)
    val quickRemainingUsd = (quickTotal - quickInitialUsd).coerceAtLeast(0.0)
    val quickQuotaUsd = if (quickInstallments > 0) quickRemainingUsd / quickInstallments else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF111C35),
                border = BorderStroke(1.3.dp, Color(selectedPlatform.badgeColorHex).copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "⚡ Simulador de Inicial y Cuotas",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = selectedPlatform.description,
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Button(
                            onClick = onOpenNewPlanDialog,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF042F2E), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                        }
                    }

                    // Selector de Plataforma: Cashea, Krece, WEPA, Chollo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreditAppPlatform.entries.forEach { app ->
                            val isSelected = selectedPlatform == app
                            val brandColor = Color(app.badgeColorHex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) brandColor else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, if (isSelected) brandColor else Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedPlatform = app
                                        quickInitialPct = app.defaultInitialPercent
                                        quickInstallments = app.defaultInstallments
                                    }
                            ) {
                                Text(
                                    text = app.displayName,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isSelected && app == CreditAppPlatform.CASHEA) Color(0xFF0F172A) else Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = quickAmountText,
                            onValueChange = { quickAmountText = it },
                            label = { Text("Precio Total ($)", color = Color(0xFF94A3B8), fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(selectedPlatform.badgeColorHex),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Column(
                            modifier = Modifier.weight(1.25f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Inicial: $quickInitialPct% • $quickInstallments cuotas",
                                fontSize = 11.sp,
                                color = Color(0xFFFDE047),
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(25, 35, 40, 50, 60).forEach { pct ->
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (quickInitialPct == pct) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.1f),
                                        modifier = Modifier.clickable { quickInitialPct = pct }
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (quickInitialPct == pct) Color(0xFF060B19) else Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(3, 4, 6).forEach { num ->
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (quickInstallments == num) Color(0xFF34D399) else Color.White.copy(alpha = 0.1f),
                                        modifier = Modifier.clickable { quickInstallments = num }
                                    ) {
                                        Text(
                                            text = "$num cuotas",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (quickInstallments == num) Color(0xFF060B19) else Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tarjetas gemelas de resultado: Inicial vs Cuota Quincenal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.35f),
                            border = BorderStroke(0.8.dp, Color(0xFFFDE047).copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("Pago Inicial ($quickInitialPct%)", fontSize = 10.5.sp, color = Color(0xFF94A3B8))
                                Text(
                                    text = "$${String.format(Locale.US, "%.2f", quickInitialUsd)}",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE047)
                                )
                                Text(
                                    text = "Bs. ${String.format(Locale.US, "%,.2f", quickInitialUsd * bcvUsdRate)}",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.35f),
                            border = BorderStroke(0.8.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("$quickInstallments Cuotas Quincenales", fontSize = 10.5.sp, color = Color(0xFF94A3B8))
                                Text(
                                    text = "$${String.format(Locale.US, "%.2f", quickQuotaUsd)} c/u",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF34D399)
                                )
                                Text(
                                    text = "Bs. ${String.format(Locale.US, "%,.2f", quickQuotaUsd * bcvUsdRate)}",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (creditPlans.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF111C35).copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Sin planes de cuotas activos",
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Toca «Guardar» en el simulador superior para llevar el seguimiento de tus compras en Cashea, Krece, WEPA o Chollo.",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(creditPlans, key = { it.id }) { plan ->
                val brandColor = Color(plan.platform.badgeColorHex)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(1.2.dp, brandColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = brandColor
                                ) {
                                    Text(
                                        text = plan.platform.displayName.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (plan.platform == CreditAppPlatform.CASHEA) Color(0xFF0F172A) else Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = plan.storeOrItem,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
                                    color = Color.White
                                )
                            }
                            IconButton(
                                onClick = { viewModel.deleteCreditPlan(plan.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Eliminar",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Inicial (${plan.initialPercent}%): $${String.format(Locale.US, "%.2f", plan.initialAmountUsd)}",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                            Text(
                                text = "Cuota: $${String.format(Locale.US, "%.2f", plan.installmentAmountUsd)} (Bs. ${String.format(Locale.US, "%,.2f", plan.installmentAmountUsd * bcvUsdRate)})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF34D399)
                            )
                        }

                        // Indicador visual por pasos de cuotas
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (step in 1..plan.totalInstallments.coerceAtLeast(1)) {
                                val isPaid = step <= plan.paidInstallments
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isPaid) Color(0xFF10B981) else Color.White.copy(alpha = 0.14f)
                                        )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cuotas: ${plan.paidInstallments}/${plan.totalInstallments} • Resta: $${String.format(Locale.US, "%.2f", plan.remainingBalanceUsd)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFCBD5E1)
                            )

                            if (plan.remainingInstallments > 0) {
                                Button(
                                    onClick = { viewModel.payNextCreditInstallment(plan.id, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = brandColor),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Pagar Cuota ${plan.paidInstallments + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (plan.platform == CreditAppPlatform.CASHEA) Color(0xFF0F172A) else Color.White
                                    )
                                }
                            } else {
                                Text(
                                    text = "✅ Completado",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF34D399)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsManagerSection(
    viewModel: FinanceViewModel,
    debts: List<DebtRecord>,
    bcvUsdRate: Double,
    onOpenNewDebtDialog: () -> Unit
) {
    val totalPorPagar = debts.filter { it.type == DebtType.POR_PAGAR }.sumOf { it.remainingUsd }
    val totalMeDeben = debts.filter { it.type == DebtType.ME_DEBEN }.sumOf { it.remainingUsd }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF111C35),
                border = BorderStroke(1.2.dp, Color(0xFFF87171).copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("🔻 Por Pagar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5))
                    Text("$${String.format(Locale.US, "%.2f", totalPorPagar)}", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFFF87171))
                    Text("Bs. ${String.format(Locale.US, "%,.2f", totalPorPagar * bcvUsdRate)}", fontSize = 10.5.sp, color = Color(0xFF94A3B8))
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF111C35),
                border = BorderStroke(1.2.dp, Color(0xFF34D399).copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("✅ Me Deben", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA7F3D0))
                    Text("$${String.format(Locale.US, "%.2f", totalMeDeben)}", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFF34D399))
                    Text("Bs. ${String.format(Locale.US, "%,.2f", totalMeDeben * bcvUsdRate)}", fontSize = 10.5.sp, color = Color(0xFF94A3B8))
                }
            }
        }

        Button(
            onClick = onOpenNewDebtDialog,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF060B19))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Registrar Compromiso o Cuenta por Cobrar", fontWeight = FontWeight.Black, color = Color(0xFF060B19))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(debts, key = { it.id }) { debt ->
                val accent = if (debt.type == DebtType.POR_PAGAR) Color(0xFFF87171) else Color(0xFF34D399)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF111C35),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (debt.type == DebtType.POR_PAGAR) "🔻 Por Pagar a:" else "✅ Me Debe:"} ${debt.personOrEntity}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "${debt.concept} • Vence: ${debt.dueDate}",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            IconButton(onClick = { viewModel.deleteDebt(debt.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = Color(0xFF94A3B8))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pendiente: $${String.format(Locale.US, "%.2f", debt.remainingUsd)} (Bs. ${String.format(Locale.US, "%,.2f", debt.remainingUsd * bcvUsdRate)})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )

                            if (!debt.isSettled) {
                                Button(
                                    onClick = { viewModel.registerDebtPayment(debt.id, debt.remainingUsd, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.2f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Saldar Total", fontWeight = FontWeight.Black, fontSize = 11.sp, color = accent)
                                }
                            } else {
                                Text("✅ Saldada", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF34D399))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. LIBRETA DE PAGO MÓVIL Y ZELLE EDITABLE + CALCULADORA DE COBRO Y WHATSAPP
// ============================================================================
@Composable
fun FinancePaymentBookTab(
    viewModel: FinanceViewModel,
    accounts: List<PaymentBookAccount>,
    bcvUsdRate: Double
) {
    val context = LocalContext.current
    var selectedAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull()?.id ?: "")
    }
    var chargeUsdText by remember { mutableStateOf("") }
    var chargeConcept by remember { mutableStateOf("") }
    var editingAccount by remember { mutableStateOf<PaymentBookAccount?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }

    val selectedAccount = accounts.find { it.id == selectedAccountId } ?: accounts.firstOrNull()
    val chargeUsd = chargeUsdText.replace(",", ".").toDoubleOrNull()
    val chargeVes = (chargeUsd ?: 0.0) * bcvUsdRate

    val sharePreview = remember(selectedAccount, chargeUsd, chargeConcept, bcvUsdRate) {
        if (selectedAccount != null) {
            viewModel.buildPaymentShareText(selectedAccount, chargeUsd, chargeConcept)
        } else {
            ""
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Calculadora de Cobro en Bs + Copiar / Enviar por WhatsApp
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF111C35),
                border = BorderStroke(
                    1.3.dp,
                    Brush.horizontalGradient(listOf(Color(0xFFA78BFA), Color(0xFF34D399)))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📲 Generador de Cobro Exacto en Bs. BCV",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chargeUsdText,
                            onValueChange = { chargeUsdText = it },
                            label = { Text("Monto a cobrar ($)", color = Color(0xFF94A3B8), fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF34D399),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = chargeConcept,
                            onValueChange = { chargeConcept = it },
                            label = { Text("Concepto (opcional)", color = Color(0xFF94A3B8), fontSize = 11.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFFA78BFA),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.35f),
                        border = BorderStroke(0.8.dp, Color(0xFF34D399).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Exacto a Cobrar (BCV):", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                            Text(
                                text = "Bs. ${String.format(Locale.US, "%,.2f", chargeVes)}",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF34D399)
                            )
                        }
                    }

                    if (sharePreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.4f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = sharePreview,
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(11.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Datos de Pago", sharePreview))
                                Toast.makeText(context, "📋 Datos copiados al portapapeles", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color(0xFF060B19), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Copiar Datos", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF060B19))
                        }

                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, sharePreview)
                                    setPackage("com.whatsapp")
                                }
                                try {
                                    context.startActivity(sendIntent)
                                } catch (_: Exception) {
                                    val chooser = Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, sharePreview)
                                        },
                                        "Enviar datos de pago por..."
                                    )
                                    context.startActivity(chooser)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF042F2E), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                        }
                    }
                }
            }
        }

        // Encabezado Libreta de Cuentas
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mis Tarjetas de Cobro (Pago Móvil / Zelle)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Button(
                    onClick = {
                        editingAccount = null
                        showAccountDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA78BFA)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF1E1B4B), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva Cuenta", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFF1E1B4B))
                }
            }
        }

        items(accounts, key = { it.id }) { account ->
            val isSelected = selectedAccount?.id == account.id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) Color(0xFF1E1B4B) else Color(0xFF111C35),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Color(0xFFA78BFA) else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedAccountId = account.id }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFA78BFA).copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = account.type.label.uppercase(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFDDD6FE),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = account.alias,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (account.bankName.isNotBlank()) {
                            Text("🏦 ${account.bankName}", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                        }
                        if (account.phoneOrEmail.isNotBlank()) {
                            Text("📱/✉️ ${account.phoneOrEmail} • 🪪 ${account.documentId}", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        }
                        if (account.holderName.isNotBlank()) {
                            Text("👤 Titular: ${account.holderName}", fontSize = 11.5.sp, color = Color(0xFF64748B))
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                editingAccount = account
                                showAccountDialog = true
                            }
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Color(0xFF38BDF8))
                        }
                        IconButton(onClick = { viewModel.deletePaymentAccount(account.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar", tint = Color(0xFF94A3B8))
                        }
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        EditPaymentAccountDialog(
            initial = editingAccount,
            onDismiss = { showAccountDialog = false },
            onSave = { id, alias, type, bank, phoneOrEmail, docId, holder ->
                viewModel.savePaymentAccount(id, alias, type, bank, phoneOrEmail, docId, holder)
                showAccountDialog = false
            }
        )
    }
}

// ============================================================================
// 5. METAS DE AHORRO, PRESUPUESTOS, INVENTARIO, CLIENTES Y PROVEEDORES + IA
// ============================================================================
@Composable
fun FinanceGoalsAndBusinessTab(
    viewModel: FinanceViewModel,
    goals: List<SavingsGoalItem>,
    budgets: List<CategoryBudgetItem>,
    inventory: List<InventoryProductItem>,
    contacts: List<BusinessContactItem>,
    transactions: List<FinanceTransaction>,
    bcvUsdRate: Double
) {
    val context = LocalContext.current
    val isGeneratingAiPlan by viewModel.isGeneratingAiPlan.collectAsState()
    val aiSavingsPlan by viewModel.aiSavingsPlan.collectAsState()
    var aiCustomFocus by remember { mutableStateOf("") }
    var subTab by remember { mutableIntStateOf(0) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showAddBudgetDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("🎯 Metas & IA", "📦 Inventario POS", "👥 Clientes/Prov.").forEachIndexed { idx, title ->
                val isSelected = subTab == idx
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) Color(0xFF10B981).copy(alpha = 0.2f) else Color(0xFF111C35),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) Color(0xFF34D399) else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { subTab = idx }
                ) {
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isSelected) Color(0xFF6EE7B7) else Color(0xFF94A3B8),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // TARJETA AVANZADA: ESTRATEGA IA DE AHORRO Y PRESUPUESTOS BCV
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFF111C35),
                            border = BorderStroke(
                                1.3.dp,
                                Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFF38BDF8)))
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(15.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE047),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Estratega IA de Ahorro y Presupuesto",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF065F46)
                                    ) {
                                        Text(
                                            text = "AISO IA BCV",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF6EE7B7),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = aiCustomFocus,
                                    onValueChange = { aiCustomFocus = it },
                                    label = {
                                        Text(
                                            "Objetivo opcional (ej: Ahorrar para laptop, fondo de emergencia)",
                                            fontSize = 11.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                    },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color(0xFF34D399),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = { viewModel.generateAiSavingsAndBudgetPlan(aiCustomFocus) },
                                    enabled = !isGeneratingAiPlan,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isGeneratingAiPlan) {
                                        CircularProgressIndicator(
                                            color = Color(0xFF042F2E),
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Analizando ingresos, deudas y tasa BCV...", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                                    } else {
                                        Icon(Icons.Default.Psychology, contentDescription = null, tint = Color(0xFF042F2E), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("✨ Generar Plan IA de Ahorro y Presupuesto", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                                    }
                                }

                                aiSavingsPlan?.let { plan ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.Black.copy(alpha = 0.35f),
                                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(13.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "📊 Diagnóstico Ejecutivo",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF7DD3FC)
                                            )
                                            Text(
                                                text = plan.executiveDiagnosis,
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.92f),
                                                lineHeight = 16.sp
                                            )

                                            Text(
                                                text = "💡 Estrategia de Ahorro Mensual",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFFFDE047)
                                            )
                                            Text(
                                                text = plan.savingsRecommendation,
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.92f),
                                                lineHeight = 16.sp
                                            )

                                            Text(
                                                text = "🛡️ Cobertura Bimonetaria BCV: ${plan.currencyProtectionTip}",
                                                fontSize = 11.5.sp,
                                                color = Color(0xFF6EE7B7),
                                                lineHeight = 15.sp
                                            )

                                            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                                            Text(
                                                text = "🎯 Meta Sugerida: ${plan.suggestedGoalTitle} ($${String.format(Locale.US, "%.0f", plan.suggestedGoalUsd)} USD • Ahorro mensual: $${String.format(Locale.US, "%.0f", plan.suggestedMonthlySavingUsd)} / Bs. ${String.format(Locale.US, "%,.0f", plan.suggestedMonthlySavingUsd * bcvUsdRate)})",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )

                                            Button(
                                                onClick = {
                                                    viewModel.applyAiSavingsAndBudgetPlan(plan)
                                                    Toast.makeText(
                                                        context,
                                                        "✅ Meta y presupuestos sugeridos por IA aplicados",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF060B19), modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Aplicar Meta y ${plan.recommendedBudgets.size} Presupuestos IA",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF060B19)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🎯 Metas de Ahorro", fontWeight = FontWeight.Black, fontSize = 14.5.sp, color = Color.White)
                            TextButton(onClick = { showAddGoalDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                                Text("Nueva Meta", fontWeight = FontWeight.ExtraBold, color = Color(0xFF34D399))
                            }
                        }
                    }

                    items(goals, key = { it.id }) { goal ->
                        val progress = if (goal.targetUsd > 0) (goal.savedUsd / goal.targetUsd).toFloat().coerceIn(0f, 1f) else 0f
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF111C35),
                            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.4f)),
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
                                    Text(goal.title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color.White)
                                    Text(
                                        text = "$${String.format(Locale.US, "%.0f", goal.savedUsd)} / $${String.format(Locale.US, "%.0f", goal.targetUsd)}",
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF34D399)
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = Color(0xFF10B981),
                                    trackColor = Color.White.copy(alpha = 0.12f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "En Bs BCV: Bs. ${String.format(Locale.US, "%,.2f", goal.savedUsd * bcvUsdRate)}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { viewModel.contributeToSavingsGoal(goal.id, 20.0) }) {
                                            Text("+ Abonar $20", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFFFDE047))
                                        }
                                        IconButton(onClick = { viewModel.deleteSavingsGoal(goal.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📊 Presupuestos por Categoría", fontWeight = FontWeight.Black, fontSize = 14.5.sp, color = Color.White)
                            TextButton(onClick = { showAddBudgetDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                Text("Definir Límite", fontWeight = FontWeight.ExtraBold, color = Color(0xFF38BDF8))
                            }
                        }
                    }

                    items(budgets, key = { it.category }) { budget ->
                        val spentUsd = transactions
                            .filter { !it.isIncome && it.category.equals(budget.category, ignoreCase = true) }
                            .sumOf { it.amount }
                        val ratio = if (budget.monthlyLimitUsd > 0) (spentUsd / budget.monthlyLimitUsd).toFloat() else 0f
                        val barColor = when {
                            ratio > 1f -> Color(0xFFF43F5E)
                            ratio > 0.8f -> Color(0xFFFACC15)
                            else -> Color(0xFF38BDF8)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF111C35),
                            border = BorderStroke(1.dp, barColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(budget.category, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = Color.White)
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", spentUsd)} / $${String.format(Locale.US, "%.2f", budget.monthlyLimitUsd)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = barColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = barColor,
                                    trackColor = Color.White.copy(alpha = 0.12f)
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                Button(
                    onClick = { showAddProductDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF042F2E))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Agregar Producto o Servicio al Stock", fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (inventory.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF111C35),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Aún no hay productos en el inventario. Añade tus productos para controlar stock y registrar ventas POS en 1 toque.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(inventory, key = { it.id }) { prod ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF111C35),
                                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(13.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${prod.name} (${prod.sku})", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color.White)
                                            Text(
                                                text = "Precio: $${String.format(Locale.US, "%.2f", prod.priceUsd)} • Bs. ${String.format(Locale.US, "%,.2f", prod.priceUsd * bcvUsdRate)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF34D399)
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteInventoryProduct(prod.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFF94A3B8))
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Stock: ${prod.stock} uds",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (prod.stock <= 3) Color(0xFFF87171) else Color(0xFFCBD5E1)
                                            )
                                            IconButton(onClick = { viewModel.adjustInventoryStock(prod.id, -1) }) {
                                                Icon(Icons.Default.RemoveCircleOutline, contentDescription = "-1", tint = Color(0xFF94A3B8))
                                            }
                                            IconButton(onClick = { viewModel.adjustInventoryStock(prod.id, 1) }) {
                                                Icon(Icons.Default.AddCircleOutline, contentDescription = "+1", tint = Color(0xFF38BDF8))
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                viewModel.registerInventorySale(prod)
                                                Toast.makeText(context, "✅ Venta registrada: ${prod.name}", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Vender 1 ud", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFF042F2E))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                Button(
                    onClick = { showAddContactDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF060B19))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Añadir Cliente o Proveedor", fontWeight = FontWeight.Black, color = Color(0xFF060B19))
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (contacts.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF111C35),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Aún no tienes clientes o proveedores registrados.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(contacts, key = { it.id }) { contact ->
                            val roleAccent = if (contact.role == ContactRole.CLIENTE) Color(0xFF34D399) else Color(0xFFA78BFA)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF111C35),
                                border = BorderStroke(1.dp, roleAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = roleAccent.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = contact.role.label.uppercase(),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = roleAccent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(contact.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = Color.White)
                                        }
                                        Text("📱 ${contact.phone} • 🪪 ${contact.documentOrRif}", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                                        if (contact.notes.isNotBlank()) {
                                            Text(contact.notes, fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        }
                                    }
                                    Row {
                                        if (contact.phone.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    val cleanPhone = contact.phone.filter { it.isDigit() }
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone"))
                                                    try { context.startActivity(intent) } catch (_: Exception) {}
                                                }
                                            ) {
                                                Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = Color(0xFF34D399))
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteBusinessContact(contact.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFF94A3B8))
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

    if (showAddGoalDialog) {
        SimpleTwoFieldDialog(
            title = "Nueva Meta de Ahorro",
            label1 = "Nombre de la Meta",
            label2 = "Monto Objetivo ($ USD)",
            onDismiss = { showAddGoalDialog = false },
            onConfirm = { name, target ->
                val amount = target.replace(",", ".").toDoubleOrNull() ?: 100.0
                viewModel.addSavingsGoal(name, amount)
                showAddGoalDialog = false
            }
        )
    }

    if (showAddBudgetDialog) {
        SimpleTwoFieldDialog(
            title = "Presupuesto Mensual por Categoría",
            label1 = "Categoría (ej. Alimentación, Servicios)",
            label2 = "Límite Mensual ($ USD)",
            onDismiss = { showAddBudgetDialog = false },
            onConfirm = { category, limit ->
                val amount = limit.replace(",", ".").toDoubleOrNull() ?: 100.0
                viewModel.setCategoryBudget(category, amount)
                showAddBudgetDialog = false
            }
        )
    }

    if (showAddProductDialog) {
        AddInventoryProductDialog(
            onDismiss = { showAddProductDialog = false },
            onConfirm = { name, sku, stock, cost, price ->
                viewModel.addInventoryProduct(name, sku, stock, cost, price)
                showAddProductDialog = false
            }
        )
    }

    if (showAddContactDialog) {
        AddBusinessContactDialog(
            onDismiss = { showAddContactDialog = false },
            onConfirm = { name, role, phone, rif, notes ->
                viewModel.addBusinessContact(name, role, phone, rif, notes)
                showAddContactDialog = false
            }
        )
    }
}

// ============================================================================
// DIÁLOGOS AUXILIARES DE AISO FINANZAS
// ============================================================================
@Composable
private fun AddCreditPlanDialog(
    bcvUsdRate: Double,
    onDismiss: () -> Unit,
    onConfirm: (CreditAppPlatform, String, Double, Int, Int, Boolean) -> Unit
) {
    var platform by remember { mutableStateOf(CreditAppPlatform.CASHEA) }
    var storeOrItem by remember { mutableStateOf("") }
    var totalPriceText by remember { mutableStateOf("") }
    var initialPercent by remember { mutableIntStateOf(40) }
    var installments by remember { mutableIntStateOf(3) }
    var logInitial by remember { mutableStateOf(true) }

    val totalUsd = totalPriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val initialUsd = totalUsd * (initialPercent / 100.0)
    val quotaUsd = if (installments > 0) (totalUsd - initialUsd) / installments else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva Compra por Cuotas", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CreditAppPlatform.entries.forEach { app ->
                        FilterChip(
                            selected = platform == app,
                            onClick = {
                                platform = app
                                initialPercent = app.defaultInitialPercent
                                installments = app.defaultInstallments
                            },
                            label = { Text(app.displayName, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = storeOrItem,
                    onValueChange = { storeOrItem = it },
                    label = { Text("Tienda o Producto") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = totalPriceText,
                    onValueChange = { totalPriceText = it },
                    label = { Text("Precio Total ($ USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Text(
                    text = "Inicial ($initialPercent%): $${String.format(Locale.US, "%.2f", initialUsd)} (Bs. ${String.format(Locale.US, "%,.2f", initialUsd * bcvUsdRate)})\n$installments cuotas de: $${String.format(Locale.US, "%.2f", quotaUsd)} c/u",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF065F46)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = logInitial, onCheckedChange = { logInitial = it })
                    Text("Registrar pago inicial como Gasto", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (storeOrItem.isNotBlank() && totalUsd > 0) {
                        onConfirm(platform, storeOrItem, totalUsd, initialPercent, installments, logInitial)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddDebtDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, String, DebtType) -> Unit
) {
    var type by remember { mutableStateOf(DebtType.POR_PAGAR) }
    var person by remember { mutableStateOf("") }
    var concept by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("Fin de mes") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Deuda", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("Persona o Empresa") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = concept,
                    onValueChange = { concept = it },
                    label = { Text("Concepto") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto ($ USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Fecha límite") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    if (person.isNotBlank() && amt > 0) {
                        onConfirm(person, concept.ifBlank { "Compromiso" }, amt, dueDate, type)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun EditPaymentAccountDialog(
    initial: PaymentBookAccount?,
    onDismiss: () -> Unit,
    onSave: (String?, String, PaymentAccountType, String, String, String, String) -> Unit
) {
    var alias by remember { mutableStateOf(initial?.alias ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: PaymentAccountType.PAGO_MOVIL) }
    var bank by remember { mutableStateOf(initial?.bankName ?: "") }
    var phoneOrEmail by remember { mutableStateOf(initial?.phoneOrEmail ?: "") }
    var docId by remember { mutableStateOf(initial?.documentId ?: "") }
    var holder by remember { mutableStateOf(initial?.holderName ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva Cuenta de Cobro" else "Editar Cuenta", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentAccountType.entries) { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(value = alias, onValueChange = { alias = it }, label = { Text("Alias (ej. Pago Móvil Banesco)") }, singleLine = true)
                OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Código y Banco (ej. 0134 - Banesco)") }, singleLine = true)
                OutlinedTextField(value = phoneOrEmail, onValueChange = { phoneOrEmail = it }, label = { Text("Teléfono o Correo Zelle") }, singleLine = true)
                OutlinedTextField(value = docId, onValueChange = { docId = it }, label = { Text("Cédula o RIF (ej. V-12345678)") }, singleLine = true)
                OutlinedTextField(value = holder, onValueChange = { holder = it }, label = { Text("Nombre del Titular") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (alias.isNotBlank()) {
                        onSave(initial?.id, alias, type, bank, phoneOrEmail, docId, holder)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun SimpleTwoFieldDialog(
    title: String,
    label1: String,
    label2: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var val1 by remember { mutableStateOf("") }
    var val2 by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = val1, onValueChange = { val1 = it }, label = { Text(label1) }, singleLine = true)
                OutlinedTextField(
                    value = val2,
                    onValueChange = { val2 = it },
                    label = { Text(label2) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (val1.isNotBlank() && val2.isNotBlank()) onConfirm(val1, val2) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddInventoryProductDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("10") }
    var costText by remember { mutableStateOf("5") }
    var priceText by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Producto / Servicio", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del Producto") }, singleLine = true)
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("Código / SKU") }, singleLine = true)
                OutlinedTextField(value = stockText, onValueChange = { stockText = it }, label = { Text("Cantidad en Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Costo Unitario ($ USD)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Precio de Venta ($ USD)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val cost = costText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val stock = stockText.toIntOrNull() ?: 0
                    if (name.isNotBlank() && price > 0) {
                        onConfirm(name, sku, stock, cost, price)
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddBusinessContactDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, ContactRole, String, String, String) -> Unit
) {
    var role by remember { mutableStateOf(ContactRole.CLIENTE) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var rif by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Contacto Comercial", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContactRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre o Razón Social") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Teléfono / WhatsApp") }, singleLine = true)
                OutlinedTextField(value = rif, onValueChange = { rif = it }, label = { Text("RIF o Cédula") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notas / Rubro") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onConfirm(name, role, phone, rif, notes) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
