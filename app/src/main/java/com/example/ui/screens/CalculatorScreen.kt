package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class IphoneCalcHistoryItem(
    val id: Long = System.currentTimeMillis(),
    val expression: String,
    val result: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(onBack: () -> Unit) {
    var display by remember { mutableStateOf("0") }
    var previousOperand by remember { mutableStateOf<Double?>(null) }
    var pendingOperation by remember { mutableStateOf<String?>(null) }
    var waitingForSecondOperand by remember { mutableStateOf(false) }
    var expressionPreview by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val history = remember { mutableStateListOf<IphoneCalcHistoryItem>() }

    fun formatRawNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e12) {
            value.toLong().toString()
        } else {
            val symbols = DecimalFormatSymbols(Locale.US)
            val df = DecimalFormat("0.########", symbols)
            df.format(value)
        }
    }

    fun formatDisplayWithSeparators(raw: String): String {
        if (raw == "Error") return raw
        val isNegative = raw.startsWith("-")
        val clean = if (isNegative) raw.substring(1) else raw
        val parts = clean.split(".")
        val intPart = parts[0].toLongOrNull()
        val formattedInt = if (intPart != null) {
            String.format(Locale.US, "%,d", intPart)
        } else {
            parts[0]
        }
        val sign = if (isNegative) "-" else ""
        return if (parts.size > 1) {
            "$sign$formattedInt.${parts[1]}"
        } else if (raw.endsWith(".")) {
            "$sign$formattedInt."
        } else {
            "$sign$formattedInt"
        }
    }

    fun currentValue(): Double = display.toDoubleOrNull() ?: 0.0

    fun performCalculation(first: Double, second: Double, op: String): Double {
        return when (op) {
            "+" -> first + second
            "−" -> first - second
            "×" -> first * second
            "÷" -> if (second != 0.0) first / second else Double.NaN
            else -> second
        }
    }

    fun onDigitClick(digit: String) {
        if (display == "Error") {
            display = digit
            waitingForSecondOperand = false
            return
        }
        if (waitingForSecondOperand) {
            display = digit
            waitingForSecondOperand = false
        } else {
            if (display == "0") {
                display = digit
            } else if (display == "-0") {
                display = "-$digit"
            } else if (display.replace("-", "").replace(".", "").length < 9) {
                display += digit
            }
        }
    }

    fun onDecimalClick() {
        if (display == "Error") {
            display = "0."
            waitingForSecondOperand = false
            return
        }
        if (waitingForSecondOperand) {
            display = "0."
            waitingForSecondOperand = false
            return
        }
        if (!display.contains(".")) {
            display += "."
        }
    }

    fun onClearClick() {
        if (display != "0" && !waitingForSecondOperand) {
            // "C" limpia el operando actual
            display = "0"
        } else {
            // "AC" reinicia toda la operación
            display = "0"
            previousOperand = null
            pendingOperation = null
            waitingForSecondOperand = false
            expressionPreview = ""
        }
    }

    fun onToggleSignClick() {
        if (display == "Error") return
        display = if (display.startsWith("-")) {
            display.substring(1)
        } else if (display != "0") {
            "-$display"
        } else {
            display
        }
    }

    fun onPercentClick() {
        if (display == "Error") return
        val value = currentValue() / 100.0
        display = formatRawNumber(value)
    }

    fun onBackspaceClick() {
        if (waitingForSecondOperand || display == "Error") return
        display = if (display.length > 1 && display != "-0") {
            val dropped = display.dropLast(1)
            if (dropped == "-" || dropped.isEmpty()) "0" else dropped
        } else {
            "0"
        }
    }

    fun onOperatorClick(op: String) {
        if (display == "Error") return
        val inputValue = currentValue()
        val prev = previousOperand
        val currentOp = pendingOperation

        if (prev == null) {
            previousOperand = inputValue
        } else if (currentOp != null && !waitingForSecondOperand) {
            val result = performCalculation(prev, inputValue, currentOp)
            val formatted = formatRawNumber(result)
            display = formatted
            previousOperand = if (formatted == "Error") null else result
        }

        pendingOperation = op
        waitingForSecondOperand = true
        expressionPreview = "${formatRawNumber(previousOperand ?: inputValue)} $op"
    }

    fun onEqualsClick() {
        val prev = previousOperand ?: return
        val op = pendingOperation ?: return
        val second = currentValue()
        val result = performCalculation(prev, second, op)
        val formatted = formatRawNumber(result)
        val exprText = "${formatRawNumber(prev)} $op ${formatRawNumber(second)}"

        if (formatted != "Error") {
            history.add(0, IphoneCalcHistoryItem(expression = exprText, result = formatted))
            if (history.size > 20) history.removeAt(history.lastIndex)
        }

        expressionPreview = "$exprText ="
        display = formatted
        previousOperand = null
        pendingOperation = null
        waitingForSecondOperand = true
    }

    val isAllClear = display == "0" && previousOperand == null && pendingOperation == null
    val formattedDisplay = remember(display) { formatDisplayWithSeparators(display) }

    // Colores clásicos de la calculadora de iOS
    val iosBlack = Color(0xFF000000)
    val iosDarkGray = Color(0xFF333333)
    val iosLightGray = Color(0xFFA5A5A5)
    val iosOrange = Color(0xFFFF9F0A)

    Scaffold(
        containerColor = iosBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Calculadora",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showHistory = !showHistory }) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Historial",
                            tint = if (showHistory) iosOrange else Color.White.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = { onBackspaceClick() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Borrar dígito",
                            tint = Color.White.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = iosBlack)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(iosBlack)
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            // Historial desplegable opcional arriba de la pantalla
            AnimatedVisibility(visible = showHistory && history.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1C1C1E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .padding(bottom = 12.dp)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        display = item.result
                                        waitingForSecondOperand = false
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.expression,
                                    color = Color(0xFF8E8E93),
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = formatDisplayWithSeparators(item.result),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Pantalla de visualización estilo iPhone (alineada abajo a la derecha)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                if (expressionPreview.isNotEmpty()) {
                    Text(
                        text = expressionPreview,
                        color = Color(0xFF8E8E93),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Text(
                    text = formattedDisplay,
                    color = Color.White,
                    fontSize = when {
                        formattedDisplay.length > 10 -> 44.sp
                        formattedDisplay.length > 8 -> 54.sp
                        formattedDisplay.length > 6 -> 64.sp
                        else -> 76.sp
                    },
                    fontWeight = FontWeight.Light,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calculator_display")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Teclado de 5 filas idéntico al del iPhone
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Fila 1: AC/C, +/-, %, ÷
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IphoneCalcCircleButton(
                        label = if (isAllClear) "AC" else "C",
                        backgroundColor = iosLightGray,
                        contentColor = iosBlack,
                        onClick = { onClearClick() },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "+/-",
                        backgroundColor = iosLightGray,
                        contentColor = iosBlack,
                        onClick = { onToggleSignClick() },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "%",
                        backgroundColor = iosLightGray,
                        contentColor = iosBlack,
                        onClick = { onPercentClick() },
                        modifier = Modifier.weight(1f)
                    )
                    val isDivideActive = pendingOperation == "÷" && waitingForSecondOperand
                    IphoneCalcCircleButton(
                        label = "÷",
                        backgroundColor = if (isDivideActive) Color.White else iosOrange,
                        contentColor = if (isDivideActive) iosOrange else Color.White,
                        fontSizeSp = 32,
                        onClick = { onOperatorClick("÷") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Fila 2: 7, 8, 9, ×
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IphoneCalcCircleButton(
                        label = "7",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("7") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "8",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("8") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "9",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("9") },
                        modifier = Modifier.weight(1f)
                    )
                    val isMultiplyActive = pendingOperation == "×" && waitingForSecondOperand
                    IphoneCalcCircleButton(
                        label = "×",
                        backgroundColor = if (isMultiplyActive) Color.White else iosOrange,
                        contentColor = if (isMultiplyActive) iosOrange else Color.White,
                        fontSizeSp = 32,
                        onClick = { onOperatorClick("×") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Fila 3: 4, 5, 6, −
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IphoneCalcCircleButton(
                        label = "4",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("4") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "5",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("5") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "6",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("6") },
                        modifier = Modifier.weight(1f)
                    )
                    val isMinusActive = pendingOperation == "−" && waitingForSecondOperand
                    IphoneCalcCircleButton(
                        label = "−",
                        backgroundColor = if (isMinusActive) Color.White else iosOrange,
                        contentColor = if (isMinusActive) iosOrange else Color.White,
                        fontSizeSp = 32,
                        onClick = { onOperatorClick("−") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Fila 4: 1, 2, 3, +
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IphoneCalcCircleButton(
                        label = "1",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("1") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "2",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("2") },
                        modifier = Modifier.weight(1f)
                    )
                    IphoneCalcCircleButton(
                        label = "3",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDigitClick("3") },
                        modifier = Modifier.weight(1f)
                    )
                    val isPlusActive = pendingOperation == "+" && waitingForSecondOperand
                    IphoneCalcCircleButton(
                        label = "+",
                        backgroundColor = if (isPlusActive) Color.White else iosOrange,
                        contentColor = if (isPlusActive) iosOrange else Color.White,
                        fontSizeSp = 32,
                        onClick = { onOperatorClick("+") },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Fila 5: Píldora ancha "0" (2 columnas), ".", "="
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Botón 0 ancho estilo iPhone
                    Box(
                        modifier = Modifier
                            .weight(2.12f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(50))
                            .background(iosDarkGray)
                            .clickable { onDigitClick("0") }
                            .padding(start = 28.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "0",
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    IphoneCalcCircleButton(
                        label = ".",
                        backgroundColor = iosDarkGray,
                        contentColor = Color.White,
                        onClick = { onDecimalClick() },
                        modifier = Modifier.weight(1f)
                    )

                    IphoneCalcCircleButton(
                        label = "=",
                        backgroundColor = iosOrange,
                        contentColor = Color.White,
                        fontSizeSp = 32,
                        onClick = { onEqualsClick() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun IphoneCalcCircleButton(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    fontSizeSp: Int = 28,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(74.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}
