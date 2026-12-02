package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceDatabase
import com.example.data.FinanceTransaction
import com.example.model.*
import com.example.repository.FinanceRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FinanceRepository
    private val prefs = application.getSharedPreferences("aiso_finanzas_prefs", Context.MODE_PRIVATE)

    val uiState: StateFlow<List<FinanceTransaction>>

    // 1. Panel Bimonetario & BCV en tiempo real
    private val _bcvUsdRate = MutableStateFlow(prefs.getFloat("bcv_usd_rate", 68.50f).toDouble())
    val bcvUsdRate: StateFlow<Double> = _bcvUsdRate.asStateFlow()

    private val _bcvEurRate = MutableStateFlow(prefs.getFloat("bcv_eur_rate", 74.20f).toDouble())
    val bcvEurRate: StateFlow<Double> = _bcvEurRate.asStateFlow()

    private val _bcvLastUpdated = MutableStateFlow(
        prefs.getString("bcv_last_updated", "Tasa Oficial BCV") ?: "Tasa Oficial BCV"
    )
    val bcvLastUpdated: StateFlow<String> = _bcvLastUpdated.asStateFlow()

    private val _isFetchingBcv = MutableStateFlow(false)
    val isFetchingBcv: StateFlow<Boolean> = _isFetchingBcv.asStateFlow()

    private val _isBusinessMode = MutableStateFlow(prefs.getBoolean("is_business_mode", false))
    val isBusinessMode: StateFlow<Boolean> = _isBusinessMode.asStateFlow()

    private val _selectedCurrency = MutableStateFlow(FinanceCurrency.VES)
    val selectedCurrency: StateFlow<FinanceCurrency> = _selectedCurrency.asStateFlow()

    private val _hideBalances = MutableStateFlow(prefs.getBoolean("hide_balances", false))
    val hideBalances: StateFlow<Boolean> = _hideBalances.asStateFlow()

    // 3. Deudas y Apps de Crédito (Cashea, Krece, WEPA, Chollo)
    private val _debts = MutableStateFlow<List<DebtRecord>>(emptyList())
    val debts: StateFlow<List<DebtRecord>> = _debts.asStateFlow()

    private val _creditPlans = MutableStateFlow<List<CreditInstallmentPlan>>(emptyList())
    val creditPlans: StateFlow<List<CreditInstallmentPlan>> = _creditPlans.asStateFlow()

    // 4. Libreta de Pago Móvil y Zelle
    private val _paymentAccounts = MutableStateFlow<List<PaymentBookAccount>>(emptyList())
    val paymentAccounts: StateFlow<List<PaymentBookAccount>> = _paymentAccounts.asStateFlow()

    // 5. Metas, Presupuestos, Inventario, Clientes/Proveedores e IA
    private val _savingsGoals = MutableStateFlow<List<SavingsGoalItem>>(emptyList())
    val savingsGoals: StateFlow<List<SavingsGoalItem>> = _savingsGoals.asStateFlow()

    private val _categoryBudgets = MutableStateFlow<List<CategoryBudgetItem>>(emptyList())
    val categoryBudgets: StateFlow<List<CategoryBudgetItem>> = _categoryBudgets.asStateFlow()

    private val _inventoryItems = MutableStateFlow<List<InventoryProductItem>>(emptyList())
    val inventoryItems: StateFlow<List<InventoryProductItem>> = _inventoryItems.asStateFlow()

    private val _businessContacts = MutableStateFlow<List<BusinessContactItem>>(emptyList())
    val businessContacts: StateFlow<List<BusinessContactItem>> = _businessContacts.asStateFlow()

    private val _isAnalyzingAi = MutableStateFlow(false)
    val isAnalyzingAi: StateFlow<Boolean> = _isAnalyzingAi.asStateFlow()

    private val _aiStatusMessage = MutableStateFlow<String?>(null)
    val aiStatusMessage: StateFlow<String?> = _aiStatusMessage.asStateFlow()

    private val _lastAiExtraction = MutableStateFlow<AiReceiptExtraction?>(null)
    val lastAiExtraction: StateFlow<AiReceiptExtraction?> = _lastAiExtraction.asStateFlow()

    private val _isGeneratingAiPlan = MutableStateFlow(false)
    val isGeneratingAiPlan: StateFlow<Boolean> = _isGeneratingAiPlan.asStateFlow()

    private val _aiSavingsPlan = MutableStateFlow<AiSavingsBudgetAdvisorPlan?>(null)
    val aiSavingsPlan: StateFlow<AiSavingsBudgetAdvisorPlan?> = _aiSavingsPlan.asStateFlow()

    private val candidateModels = listOf(
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite"
    )

    private val receiptExtractionSchema = Schema.obj(
        mapOf(
            "description" to Schema.string("Descripción clara del gasto, compra o ingreso"),
            "amount" to Schema.double("Monto numérico detectado"),
            "currency" to Schema.string("Moneda detectada: USD, VES o EUR"),
            "isIncome" to Schema.boolean("true si es ingreso/venta/cobro, false si es gasto/compra/factura"),
            "category" to Schema.string("Categoría: Alimentación, Transporte, Servicios, Operación, Ventas, Inventario, Salud o General"),
            "summaryNote" to Schema.string("Resumen breve de lo detectado en el recibo o comando de voz")
        )
    )

    private val savingsBudgetAdvisorSchema = Schema.obj(
        mapOf(
            "executiveDiagnosis" to Schema.string("Diagnóstico financiero claro de la relación ingresos vs gastos, deudas y cuotas Cashea/Krece"),
            "savingsRecommendation" to Schema.string("Plan táctico paso a paso para optimizar el ahorro mensual en USD y proteger liquidez en Bs. BCV"),
            "currencyProtectionTip" to Schema.string("Consejo bimonetario sobre manejo de divisas (USD/EUR) y bolívares a tasa BCV"),
            "suggestedGoalTitle" to Schema.string("Título sugerido para la meta de ahorro prioritaria"),
            "suggestedGoalUsd" to Schema.double("Monto total objetivo sugerido en USD para la meta"),
            "suggestedMonthlySavingUsd" to Schema.double("Cuota de ahorro mensual recomendada en USD"),
            "recommendedBudgets" to Schema.array(
                items = Schema.obj(
                    mapOf(
                        "category" to Schema.string("Nombre de la categoría (ej. Alimentación, Transporte, Servicios, Operación, Inventario)"),
                        "monthlyLimitUsd" to Schema.double("Límite mensual sugerido en USD")
                    )
                ),
                description = "Lista de 3 a 4 presupuestos mensuales óptimos por categoría"
            )
        )
    )

    init {
        val database = FinanceDatabase.getDatabase(application)
        repository = FinanceRepository(database.financeDao())
        uiState = repository.allTransactions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
        loadPersistedSuites()
        fetchRealTimeBcvRate()
    }

    fun toggleBusinessMode(isBusiness: Boolean) {
        _isBusinessMode.value = isBusiness
        prefs.edit().putBoolean("is_business_mode", isBusiness).apply()
    }

    fun selectDisplayCurrency(currency: FinanceCurrency) {
        _selectedCurrency.value = currency
    }

    fun toggleHideBalances() {
        val next = !_hideBalances.value
        _hideBalances.value = next
        prefs.edit().putBoolean("hide_balances", next).apply()
    }

    fun updateBcvRatesManually(usdToVes: Double, eurToVes: Double) {
        val validUsd = usdToVes.coerceAtLeast(0.01)
        val validEur = eurToVes.coerceAtLeast(0.01)
        _bcvUsdRate.value = validUsd
        _bcvEurRate.value = validEur
        val timeStr = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        val label = "BCV Manual ($timeStr)"
        _bcvLastUpdated.value = label
        prefs.edit()
            .putFloat("bcv_usd_rate", validUsd.toFloat())
            .putFloat("bcv_eur_rate", validEur.toFloat())
            .putString("bcv_last_updated", label)
            .apply()
    }

    fun fetchRealTimeBcvRate() {
        if (_isFetchingBcv.value) return
        viewModelScope.launch {
            _isFetchingBcv.value = true
            try {
                val fetched = withContext(Dispatchers.IO) {
                    var usdRate: Double? = null
                    var eurUsdRatio = 1.085

                    // 1. Consulta oficial BCV USD/VES desde DolarApi Venezuela
                    try {
                        val url = URL("https://ve.dolarapi.com/v1/dolares/oficial")
                        val conn = (url.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 6500
                            readTimeout = 6500
                            requestMethod = "GET"
                        }
                        if (conn.responseCode in 200..299) {
                            val response = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                            val json = JSONObject(response)
                            val promedio = json.optDouble("promedio", 0.0)
                            if (promedio > 1.0) {
                                usdRate = promedio
                            }
                        }
                    } catch (_: Exception) {}

                    // 2. Consulta ratio EUR/USD en tiempo real para calcular BCV EUR oficial
                    try {
                        val urlEur = URL("https://open.er-api.com/v6/latest/USD")
                        val connEur = (urlEur.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 5000
                            readTimeout = 5000
                            requestMethod = "GET"
                        }
                        if (connEur.responseCode in 200..299) {
                            val response = BufferedReader(InputStreamReader(connEur.inputStream)).use { it.readText() }
                            val json = JSONObject(response)
                            val rates = json.optJSONObject("rates")
                            val eurPerUsd = rates?.optDouble("EUR", 0.0) ?: 0.0
                            if (eurPerUsd > 0.1) {
                                eurUsdRatio = 1.0 / eurPerUsd
                            }
                            if (usdRate == null) {
                                val vesPerUsd = rates?.optDouble("VES", 0.0) ?: 0.0
                                if (vesPerUsd > 1.0) {
                                    usdRate = vesPerUsd
                                }
                            }
                        }
                    } catch (_: Exception) {}

                    if (usdRate != null && usdRate > 1.0) {
                        Pair(usdRate, usdRate * eurUsdRatio)
                    } else {
                        null
                    }
                }

                if (fetched != null) {
                    val (newUsd, newEur) = fetched
                    _bcvUsdRate.value = newUsd
                    _bcvEurRate.value = newEur
                    val timeStr = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                    val label = "Oficial BCV en vivo ($timeStr)"
                    _bcvLastUpdated.value = label
                    prefs.edit()
                        .putFloat("bcv_usd_rate", newUsd.toFloat())
                        .putFloat("bcv_eur_rate", newEur.toFloat())
                        .putString("bcv_last_updated", label)
                        .apply()
                }
            } finally {
                _isFetchingBcv.value = false
            }
        }
    }

    fun convertFromUsd(amountUsd: Double, target: FinanceCurrency): Double {
        return when (target) {
            FinanceCurrency.USD -> amountUsd
            FinanceCurrency.VES -> amountUsd * _bcvUsdRate.value
            FinanceCurrency.EUR -> {
                val eurToUsd = if (_bcvUsdRate.value > 0) _bcvEurRate.value / _bcvUsdRate.value else 1.08
                if (eurToUsd > 0) amountUsd / eurToUsd else amountUsd
            }
        }
    }

    fun convertToUsd(amount: Double, source: FinanceCurrency): Double {
        return when (source) {
            FinanceCurrency.USD -> amount
            FinanceCurrency.VES -> if (_bcvUsdRate.value > 0) amount / _bcvUsdRate.value else amount
            FinanceCurrency.EUR -> {
                val eurToUsd = if (_bcvUsdRate.value > 0) _bcvEurRate.value / _bcvUsdRate.value else 1.08
                amount * eurToUsd
            }
        }
    }

    fun addTransaction(
        description: String,
        amount: Double,
        isIncome: Boolean,
        category: String = "General",
        currency: FinanceCurrency = FinanceCurrency.USD,
        isBusiness: Boolean = _isBusinessMode.value
    ) {
        val amountInUsd = convertToUsd(amount, currency)
        val rateUsed = when (currency) {
            FinanceCurrency.USD -> 1.0
            FinanceCurrency.VES -> _bcvUsdRate.value
            FinanceCurrency.EUR -> _bcvEurRate.value
        }
        viewModelScope.launch {
            repository.insert(
                FinanceTransaction(
                    description = description,
                    amount = amountInUsd,
                    isIncome = isIncome,
                    category = category,
                    isBusiness = isBusiness,
                    originalCurrency = currency.code,
                    originalAmount = amount,
                    exchangeRateUsed = rateUsed
                )
            )
        }
    }

    fun deleteTransaction(transaction: FinanceTransaction) {
        viewModelScope.launch {
            repository.delete(transaction)
        }
    }

    // 3A. GESTIÓN DE DEUDAS (POR PAGAR / ME DEBEN)
    fun addDebt(
        personOrEntity: String,
        concept: String,
        totalAmountUsd: Double,
        dueDate: String,
        type: DebtType
    ) {
        val newRecord = DebtRecord(
            id = UUID.randomUUID().toString(),
            personOrEntity = personOrEntity.trim(),
            concept = concept.trim(),
            totalAmountUsd = totalAmountUsd,
            paidAmountUsd = 0.0,
            dueDate = dueDate.ifBlank { "Próximo corte" },
            type = type,
            isBusiness = _isBusinessMode.value
        )
        _debts.value = listOf(newRecord) + _debts.value
        saveDebts()
    }

    fun registerDebtPayment(debtId: String, paymentUsd: Double, alsoLogTransaction: Boolean = true) {
        var settledConcept: Pair<String, DebtType>? = null
        _debts.value = _debts.value.map { debt ->
            if (debt.id == debtId) {
                val updatedPaid = (debt.paidAmountUsd + paymentUsd).coerceAtMost(debt.totalAmountUsd)
                settledConcept = Pair("${debt.personOrEntity} (${debt.concept})", debt.type)
                debt.copy(paidAmountUsd = updatedPaid)
            } else {
                debt
            }
        }
        saveDebts()
        if (alsoLogTransaction && settledConcept != null && paymentUsd > 0) {
            val isIncome = settledConcept!!.second == DebtType.ME_DEBEN
            val prefix = if (isIncome) "Cobro deuda: " else "Pago deuda: "
            addTransaction(
                description = prefix + settledConcept!!.first,
                amount = paymentUsd,
                isIncome = isIncome,
                category = "Deudas"
            )
        }
    }

    fun deleteDebt(debtId: String) {
        _debts.value = _debts.value.filterNot { it.id == debtId }
        saveDebts()
    }

    // 3B. APPS DE CRÉDITO POR CUOTAS (CASHEA, KRECE, WEPA, CHOLLO)
    fun addCreditInstallmentPlan(
        platform: CreditAppPlatform,
        storeOrItem: String,
        totalPriceUsd: Double,
        initialPercent: Int,
        totalInstallments: Int,
        logInitialAsExpense: Boolean
    ) {
        val plan = CreditInstallmentPlan(
            id = UUID.randomUUID().toString(),
            platform = platform,
            storeOrItem = storeOrItem.trim(),
            totalPriceUsd = totalPriceUsd,
            initialPercent = initialPercent,
            totalInstallments = totalInstallments,
            paidInstallments = 0,
            nextPaymentDate = "En 14 días"
        )
        _creditPlans.value = listOf(plan) + _creditPlans.value
        saveCreditPlans()

        if (logInitialAsExpense && plan.initialAmountUsd > 0) {
            addTransaction(
                description = "Inicial ${platform.displayName}: ${plan.storeOrItem}",
                amount = plan.initialAmountUsd,
                isIncome = false,
                category = "Cuotas ${platform.displayName}"
            )
        }
    }

    fun payNextCreditInstallment(planId: String, logAsExpense: Boolean = true) {
        var paidPlan: CreditInstallmentPlan? = null
        _creditPlans.value = _creditPlans.value.map { plan ->
            if (plan.id == planId && plan.paidInstallments < plan.totalInstallments) {
                val updated = plan.copy(paidInstallments = plan.paidInstallments + 1)
                paidPlan = updated
                updated
            } else {
                plan
            }
        }
        saveCreditPlans()

        paidPlan?.let { plan ->
            if (logAsExpense && plan.installmentAmountUsd > 0) {
                addTransaction(
                    description = "Cuota ${plan.paidInstallments}/${plan.totalInstallments} ${plan.platform.displayName}: ${plan.storeOrItem}",
                    amount = plan.installmentAmountUsd,
                    isIncome = false,
                    category = "Cuotas ${plan.platform.displayName}"
                )
            }
        }
    }

    fun deleteCreditPlan(planId: String) {
        _creditPlans.value = _creditPlans.value.filterNot { it.id == planId }
        saveCreditPlans()
    }

    // 4. LIBRETA DE PAGO MÓVIL Y ZELLE
    fun savePaymentAccount(
        id: String?,
        alias: String,
        type: PaymentAccountType,
        bankName: String,
        phoneOrEmail: String,
        documentId: String,
        holderName: String
    ) {
        val account = PaymentBookAccount(
            id = id ?: UUID.randomUUID().toString(),
            alias = alias.trim(),
            type = type,
            bankName = bankName.trim(),
            phoneOrEmail = phoneOrEmail.trim(),
            documentId = documentId.trim(),
            holderName = holderName.trim()
        )
        val existingIndex = _paymentAccounts.value.indexOfFirst { it.id == account.id }
        _paymentAccounts.value = if (existingIndex >= 0) {
            _paymentAccounts.value.toMutableList().apply { set(existingIndex, account) }
        } else {
            listOf(account) + _paymentAccounts.value
        }
        savePaymentAccountsToPrefs()
    }

    fun deletePaymentAccount(accountId: String) {
        _paymentAccounts.value = _paymentAccounts.value.filterNot { it.id == accountId }
        savePaymentAccountsToPrefs()
    }

    fun buildPaymentShareText(
        account: PaymentBookAccount,
        amountUsd: Double?,
        concept: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("💳 *Datos de Pago - ${account.alias} (${account.type.label})*")
        if (account.bankName.isNotBlank()) sb.appendLine("🏦 Banco: ${account.bankName}")
        if (account.phoneOrEmail.isNotBlank()) {
            val label = if (account.type == PaymentAccountType.PAGO_MOVIL) "📱 Teléfono" else "✉️ Cuenta / Correo"
            sb.appendLine("$label: ${account.phoneOrEmail}")
        }
        if (account.documentId.isNotBlank()) sb.appendLine("🪪 Cédula / RIF: ${account.documentId}")
        if (account.holderName.isNotBlank()) sb.appendLine("👤 Titular: ${account.holderName}")

        if (amountUsd != null && amountUsd > 0) {
            val amountVes = amountUsd * _bcvUsdRate.value
            sb.appendLine()
            sb.appendLine("💵 *Monto en Divisas:* $${String.format(Locale.US, "%.2f", amountUsd)}")
            sb.appendLine("🇻🇪 *Monto a Pagar en Bs (Tasa BCV ${String.format(Locale.US, "%.2f", _bcvUsdRate.value)}):* Bs. ${String.format(Locale.US, "%.2f", amountVes)}")
        }
        if (concept.isNotBlank()) {
            sb.appendLine("📝 Concepto: $concept")
        }
        return sb.toString().trim()
    }

    // 5A. METAS DE AHORRO Y PRESUPUESTOS
    fun addSavingsGoal(title: String, targetUsd: Double) {
        val goal = SavingsGoalItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            targetUsd = targetUsd,
            savedUsd = 0.0,
            isBusiness = _isBusinessMode.value
        )
        _savingsGoals.value = listOf(goal) + _savingsGoals.value
        saveSavingsGoals()
    }

    fun contributeToSavingsGoal(goalId: String, amountUsd: Double) {
        _savingsGoals.value = _savingsGoals.value.map { goal ->
            if (goal.id == goalId) {
                goal.copy(savedUsd = (goal.savedUsd + amountUsd).coerceAtMost(goal.targetUsd))
            } else {
                goal
            }
        }
        saveSavingsGoals()
    }

    fun deleteSavingsGoal(goalId: String) {
        _savingsGoals.value = _savingsGoals.value.filterNot { it.id == goalId }
        saveSavingsGoals()
    }

    fun setCategoryBudget(category: String, monthlyLimitUsd: Double) {
        val updated = CategoryBudgetItem(
            category = category.trim(),
            monthlyLimitUsd = monthlyLimitUsd,
            isBusiness = _isBusinessMode.value
        )
        val list = _categoryBudgets.value.toMutableList()
        val idx = list.indexOfFirst { it.category.equals(updated.category, ignoreCase = true) }
        if (idx >= 0) list[idx] = updated else list.add(0, updated)
        _categoryBudgets.value = list
        saveBudgets()
    }

    fun deleteCategoryBudget(category: String) {
        _categoryBudgets.value = _categoryBudgets.value.filterNot { it.category.equals(category, ignoreCase = true) }
        saveBudgets()
    }

    // 5B. INVENTARIO, CLIENTES Y PROVEEDORES
    fun addInventoryProduct(name: String, sku: String, stock: Int, costUsd: Double, priceUsd: Double) {
        val item = InventoryProductItem(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            sku = sku.trim().ifBlank { "SKU-${(100..999).random()}" },
            stock = stock.coerceAtLeast(0),
            costUsd = costUsd,
            priceUsd = priceUsd
        )
        _inventoryItems.value = listOf(item) + _inventoryItems.value
        saveInventory()
    }

    fun adjustInventoryStock(productId: String, delta: Int) {
        _inventoryItems.value = _inventoryItems.value.map { item ->
            if (item.id == productId) {
                item.copy(stock = (item.stock + delta).coerceAtLeast(0))
            } else {
                item
            }
        }
        saveInventory()
    }

    fun registerInventorySale(product: InventoryProductItem) {
        if (product.stock > 0) {
            adjustInventoryStock(product.id, -1)
        }
        addTransaction(
            description = "Venta Inventario: ${product.name}",
            amount = product.priceUsd,
            isIncome = true,
            category = "Ventas",
            currency = FinanceCurrency.USD,
            isBusiness = true
        )
    }

    fun deleteInventoryProduct(productId: String) {
        _inventoryItems.value = _inventoryItems.value.filterNot { it.id == productId }
        saveInventory()
    }

    fun addBusinessContact(name: String, role: ContactRole, phone: String, documentOrRif: String, notes: String) {
        val contact = BusinessContactItem(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            role = role,
            phone = phone.trim(),
            documentOrRif = documentOrRif.trim(),
            notes = notes.trim()
        )
        _businessContacts.value = listOf(contact) + _businessContacts.value
        saveContacts()
    }

    fun deleteBusinessContact(contactId: String) {
        _businessContacts.value = _businessContacts.value.filterNot { it.id == contactId }
        saveContacts()
    }

    // 5C. ESCANEO DE RECIBOS (CÁMARA / GALERÍA) Y VOZ CON IA (FIREBASE AI LOGIC)
    fun analyzeReceiptImageWithAi(bitmap: Bitmap) {
        if (_isAnalyzingAi.value) return
        viewModelScope.launch {
            _isAnalyzingAi.value = true
            _aiStatusMessage.value = "Analizando factura/recibo con AISO IA..."
            try {
                val prompt = """
                    Analiza esta imagen de un recibo, factura, comprobante de Pago Móvil o nota de compra.
                    Extrae el concepto principal, el monto total numérico, la moneda (USD si está en dólares o $, VES si está en Bs o bolívares, EUR si está en euros),
                    si corresponde a un gasto (false) o ingreso (true), y clasifícalo en una categoría (Alimentación, Transporte, Servicios, Operación, Ventas, Inventario, Salud o General).
                    Responde estrictamente con el JSON solicitado.
                """.trimIndent()

                var extracted: AiReceiptExtraction? = null
                for (modelName in candidateModels) {
                    try {
                        val model = Firebase.ai.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                responseMimeType = "application/json"
                                responseSchema = receiptExtractionSchema
                                temperature = 0.2f
                            }
                        )
                        val response = withTimeout(45_000L) {
                            model.generateContent(
                                content {
                                    image(bitmap)
                                    text(prompt)
                                }
                            )
                        }
                        val jsonText = response.text?.trim()
                        if (!jsonText.isNullOrBlank()) {
                            extracted = parseAiExtractionJson(jsonText)
                            if (extracted != null) break
                        }
                    } catch (_: Exception) {}
                }

                if (extracted != null) {
                    _lastAiExtraction.value = extracted
                    registerAiExtraction(extracted)
                    _aiStatusMessage.value = "✅ Recibo registrado: ${extracted.description} (${extracted.currency} ${String.format(Locale.US, "%.2f", extracted.amount)})"
                } else {
                    _aiStatusMessage.value = "No se pudo leer el monto del recibo. Intenta con una foto más nítida."
                }
            } finally {
                _isAnalyzingAi.value = false
            }
        }
    }

    fun analyzeVoiceCommandWithAi(spokenText: String) {
        if (spokenText.isBlank() || _isAnalyzingAi.value) return
        viewModelScope.launch {
            _isAnalyzingAi.value = true
            _aiStatusMessage.value = "Interpretando comando de voz financiero con IA..."
            try {
                val prompt = """
                    El usuario dictó por voz este movimiento financiero: "$spokenText".
                    Tasa oficial BCV actual: 1 USD = ${_bcvUsdRate.value} VES.
                    Extrae la descripción limpia, el monto numérico exacto, la moneda mencionada (USD si dijo dólares/verdes, VES si dijo bolívares/bs, EUR si dijo euros; por defecto USD),
                    si es un ingreso/cobro/venta (isIncome = true) o un gasto/pago/compra (isIncome = false),
                    y su categoría (Alimentación, Transporte, Servicios, Operación, Ventas, Inventario, Salud o General).
                """.trimIndent()

                var extracted: AiReceiptExtraction? = null
                for (modelName in candidateModels) {
                    try {
                        val model = Firebase.ai.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                responseMimeType = "application/json"
                                responseSchema = receiptExtractionSchema
                                temperature = 0.2f
                            }
                        )
                        val response = withTimeout(35_000L) {
                            model.generateContent(prompt)
                        }
                        val jsonText = response.text?.trim()
                        if (!jsonText.isNullOrBlank()) {
                            extracted = parseAiExtractionJson(jsonText)
                            if (extracted != null) break
                        }
                    } catch (_: Exception) {}
                }

                val finalExtraction = extracted ?: fallbackParseSpokenFinance(spokenText)
                _lastAiExtraction.value = finalExtraction
                registerAiExtraction(finalExtraction)
                _aiStatusMessage.value = "✅ Registrado por voz: ${finalExtraction.description} (${finalExtraction.currency} ${String.format(Locale.US, "%.2f", finalExtraction.amount)})"
            } finally {
                _isAnalyzingAi.value = false
            }
        }
    }

    fun clearAiStatusMessage() {
        _aiStatusMessage.value = null
    }

    // 5D. ESTRATEGA IA DE AHORRO Y PRESUPUESTOS BIMONETARIOS
    fun generateAiSavingsAndBudgetPlan(customFocus: String = "") {
        if (_isGeneratingAiPlan.value) return
        viewModelScope.launch {
            _isGeneratingAiPlan.value = true
            try {
                val isBiz = _isBusinessMode.value
                val modeTransactions = uiState.value.filter { it.isBusiness == isBiz }
                val totalIncomeUsd = modeTransactions.filter { it.isIncome }.sumOf { it.amount }
                val totalExpenseUsd = modeTransactions.filter { !it.isIncome }.sumOf { it.amount }
                val pendingDebtsUsd = _debts.value.filter { it.type == DebtType.POR_PAGAR }.sumOf { it.remainingUsd }
                val receivableUsd = _debts.value.filter { it.type == DebtType.ME_DEBEN }.sumOf { it.remainingUsd }
                val activeInstallmentsUsd = _creditPlans.value.sumOf { it.remainingBalanceUsd }
                val bcvUsd = _bcvUsdRate.value
                val bcvEur = _bcvEurRate.value

                val byCategory = modeTransactions
                    .filter { !it.isIncome }
                    .groupBy { it.category }
                    .mapValues { (_, list) -> list.sumOf { it.amount } }
                    .entries
                    .joinToString(", ") { "${it.key}: $${String.format(Locale.US, "%.2f", it.value)}" }
                    .ifBlank { "Sin gastos categorizados aún" }

                val prompt = """
                    Actúa como el Estratega Financiero de AISO Finanzas (${if (isBiz) "Modo Empresa" else "Modo Personal"}).
                    Tasa Oficial BCV actual: 1 USD = Bs. ${String.format(Locale.US, "%.2f", bcvUsd)} | 1 EUR = Bs. ${String.format(Locale.US, "%.2f", bcvEur)}.
                    Datos reales del usuario:
                    - Ingresos acumulados: $${String.format(Locale.US, "%.2f", totalIncomeUsd)} USD
                    - Gastos acumulados: $${String.format(Locale.US, "%.2f", totalExpenseUsd)} USD ($byCategory)
                    - Deudas por pagar: $${String.format(Locale.US, "%.2f", pendingDebtsUsd)} USD | Cuentas por cobrar: $${String.format(Locale.US, "%.2f", receivableUsd)} USD
                    - Saldo pendiente en apps de cuotas (Cashea/Krece/WEPA/Chollo): $${String.format(Locale.US, "%.2f", activeInstallmentsUsd)} USD
                    - Prioridad o consulta del usuario: "${customFocus.ifBlank { "Optimizar capacidad de ahorro mensual y fijar topes de presupuesto realistas" }}"
                    
                    Genera un plan financiero estructurado en JSON con diagnóstico ejecutivo, estrategia de ahorro mensual, consejo de cobertura cambiaria BCV, una meta de ahorro sugerida y 4 presupuestos mensuales óptimos por categoría.
                """.trimIndent()

                var parsedPlan: AiSavingsBudgetAdvisorPlan? = null
                for (modelName in candidateModels) {
                    try {
                        val model = Firebase.ai.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                responseMimeType = "application/json"
                                responseSchema = savingsBudgetAdvisorSchema
                                temperature = 0.35f
                            }
                        )
                        val response = withTimeout(40_000L) {
                            model.generateContent(prompt)
                        }
                        val rawJson = response.text?.trim()
                        if (!rawJson.isNullOrBlank()) {
                            parsedPlan = parseAiSavingsAdvisorJson(rawJson, isBiz)
                            if (parsedPlan != null) break
                        }
                    } catch (_: Exception) {}
                }

                _aiSavingsPlan.value = parsedPlan ?: buildFallbackAiSavingsPlan(
                    isBusiness = isBiz,
                    totalIncomeUsd = totalIncomeUsd,
                    totalExpenseUsd = totalExpenseUsd,
                    pendingDebtsUsd = pendingDebtsUsd,
                    activeInstallmentsUsd = activeInstallmentsUsd,
                    bcvUsdRate = bcvUsd,
                    customFocus = customFocus
                )
            } finally {
                _isGeneratingAiPlan.value = false
            }
        }
    }

    fun applyAiSavingsAndBudgetPlan(plan: AiSavingsBudgetAdvisorPlan) {
        addSavingsGoal(plan.suggestedGoalTitle, plan.suggestedGoalUsd)
        plan.recommendedBudgets.forEach { budget ->
            setCategoryBudget(budget.category, budget.monthlyLimitUsd)
        }
        _aiStatusMessage.value = "✅ Meta «${plan.suggestedGoalTitle}» y ${plan.recommendedBudgets.size} presupuestos aplicados con IA"
    }

    private fun parseAiSavingsAdvisorJson(rawJson: String, isBusiness: Boolean): AiSavingsBudgetAdvisorPlan? {
        return try {
            val cleaned = rawJson.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = JSONObject(cleaned)
            val budgetsArr = obj.optJSONArray("recommendedBudgets")
            val recommended = mutableListOf<CategoryBudgetItem>()
            if (budgetsArr != null) {
                for (i in 0 until budgetsArr.length()) {
                    val b = budgetsArr.getJSONObject(i)
                    val cat = b.optString("category", "").trim()
                    val limit = b.optDouble("monthlyLimitUsd", 0.0)
                    if (cat.isNotBlank() && limit > 0) {
                        recommended.add(CategoryBudgetItem(cat, limit, isBusiness))
                    }
                }
            }
            AiSavingsBudgetAdvisorPlan(
                executiveDiagnosis = obj.optString("executiveDiagnosis", "Flujo de caja analizado con tasa oficial BCV."),
                savingsRecommendation = obj.optString("savingsRecommendation", "Separa el 20% de cada entrada antes de cubrir gastos variables."),
                currencyProtectionTip = obj.optString("currencyProtectionTip", "Mantén tu fondo de ahorro en divisas y convierte a Bs. BCV únicamente para pagos inmediatos."),
                suggestedGoalTitle = obj.optString("suggestedGoalTitle", if (isBusiness) "Reserva de Capital de Trabajo" else "Fondo Blindado de Liquidez"),
                suggestedGoalUsd = obj.optDouble("suggestedGoalUsd", 400.0).coerceAtLeast(50.0),
                suggestedMonthlySavingUsd = obj.optDouble("suggestedMonthlySavingUsd", 80.0).coerceAtLeast(10.0),
                recommendedBudgets = recommended.ifEmpty {
                    listOf(
                        CategoryBudgetItem(if (isBusiness) "Operación" else "Alimentación", 180.0, isBusiness),
                        CategoryBudgetItem(if (isBusiness) "Inventario" else "Transporte", 90.0, isBusiness),
                        CategoryBudgetItem("Servicios", 60.0, isBusiness)
                    )
                }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun buildFallbackAiSavingsPlan(
        isBusiness: Boolean,
        totalIncomeUsd: Double,
        totalExpenseUsd: Double,
        pendingDebtsUsd: Double,
        activeInstallmentsUsd: Double,
        bcvUsdRate: Double,
        customFocus: String
    ): AiSavingsBudgetAdvisorPlan {
        val baseIncome = if (totalIncomeUsd > 50.0) totalIncomeUsd else 500.0
        val monthlySaving = (baseIncome * 0.20).coerceAtLeast(40.0)
        val goalTarget = (monthlySaving * 6).coerceAtLeast(300.0)
        val totalCommitments = pendingDebtsUsd + activeInstallmentsUsd
        val focusNote = if (customFocus.isNotBlank()) " Enfoque priorizado: $customFocus." else ""

        val budgets = if (isBusiness) {
            listOf(
                CategoryBudgetItem("Inventario", (baseIncome * 0.35).coerceAtLeast(150.0), true),
                CategoryBudgetItem("Operación", (baseIncome * 0.25).coerceAtLeast(100.0), true),
                CategoryBudgetItem("Servicios", (baseIncome * 0.10).coerceAtLeast(50.0), true),
                CategoryBudgetItem("Proveedores", (baseIncome * 0.15).coerceAtLeast(80.0), true)
            )
        } else {
            listOf(
                CategoryBudgetItem("Alimentación", (baseIncome * 0.35).coerceAtLeast(160.0), false),
                CategoryBudgetItem("Transporte", (baseIncome * 0.12).coerceAtLeast(60.0), false),
                CategoryBudgetItem("Servicios", (baseIncome * 0.10).coerceAtLeast(45.0), false),
                CategoryBudgetItem("Salud", (baseIncome * 0.08).coerceAtLeast(40.0), false)
            )
        }

        return AiSavingsBudgetAdvisorPlan(
            executiveDiagnosis = "Ingresos analizados: $${String.format(Locale.US, "%.2f", totalIncomeUsd)} vs Gastos: $${String.format(Locale.US, "%.2f", totalExpenseUsd)}. Compromisos activos en deudas y cuotas (Cashea/Krece): $${String.format(Locale.US, "%.2f", totalCommitments)}.$focusNote",
            savingsRecommendation = "Aplica la regla 50/30/20 bimonetaria: separa $${String.format(Locale.US, "%.2f", monthlySaving)}/mes (Bs. ${String.format(Locale.US, "%,.2f", monthlySaving * bcvUsdRate)} a tasa BCV) apenas recibas cada ingreso y reserva el monto de tu próxima cuota quincenal.",
            currencyProtectionTip = "Con la tasa BCV en Bs. ${String.format(Locale.US, "%.2f", bcvUsdRate)}/$, conserva tu reserva de ahorro en USD/EUR y liquida en Bs. los pagos de servicios y cuotas al día del corte.",
            suggestedGoalTitle = if (customFocus.isNotBlank()) customFocus.take(36) else if (isBusiness) "Fondo de Reposición e Inventario" else "Fondo de Liquidez y Ahorro BCV",
            suggestedGoalUsd = goalTarget,
            suggestedMonthlySavingUsd = monthlySaving,
            recommendedBudgets = budgets
        )
    }

    private fun registerAiExtraction(extraction: AiReceiptExtraction) {
        val currency = when (extraction.currency.uppercase(Locale.ROOT)) {
            "VES", "BS", "BS." -> FinanceCurrency.VES
            "EUR", "€" -> FinanceCurrency.EUR
            else -> FinanceCurrency.USD
        }
        if (extraction.amount > 0) {
            addTransaction(
                description = extraction.description.ifBlank { "Movimiento IA" },
                amount = extraction.amount,
                isIncome = extraction.isIncome,
                category = extraction.category.ifBlank { "General" },
                currency = currency,
                isBusiness = _isBusinessMode.value
            )
        }
    }

    private fun parseAiExtractionJson(rawJson: String): AiReceiptExtraction? {
        return try {
            val cleaned = rawJson.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = JSONObject(cleaned)
            val amount = obj.optDouble("amount", 0.0)
            if (amount <= 0.0) return null
            AiReceiptExtraction(
                description = obj.optString("description", "Movimiento IA"),
                amount = amount,
                currency = obj.optString("currency", "USD"),
                isIncome = obj.optBoolean("isIncome", false),
                category = obj.optString("category", "General"),
                summaryNote = obj.optString("summaryNote", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fallbackParseSpokenFinance(spoken: String): AiReceiptExtraction {
        val lower = spoken.lowercase(Locale.getDefault())
        val numberRegex = Regex("""(\d+[.,]?\d*)""")
        val matchedAmount = numberRegex.find(lower)?.value?.replace(",", ".")?.toDoubleOrNull() ?: 10.0
        val isVes = lower.contains("bolívar") || lower.contains("bolivar") || lower.contains(" bs")
        val isEur = lower.contains("euro")
        val isIncome = lower.contains("cobr") || lower.contains("ingres") || lower.contains("vend") || lower.contains("gané") || lower.contains("recib")
        val currency = when {
            isVes -> "VES"
            isEur -> "EUR"
            else -> "USD"
        }
        return AiReceiptExtraction(
            description = spoken.replaceFirstChar { it.uppercase() },
            amount = matchedAmount,
            currency = currency,
            isIncome = isIncome,
            category = if (isIncome) "Ventas" else "General",
            summaryNote = "Interpretado de comando de voz"
        )
    }

    // PERSISTENCIA LOCAL EN SHAREDPREFERENCES (JSON)
    private fun loadPersistedSuites() {
        // 1. Deudas
        val debtsJson = prefs.getString("debts_json", null)
        if (!debtsJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(debtsJson)
                val list = mutableListOf<DebtRecord>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        DebtRecord(
                            id = o.optString("id"),
                            personOrEntity = o.optString("personOrEntity"),
                            concept = o.optString("concept"),
                            totalAmountUsd = o.optDouble("totalAmountUsd", 0.0),
                            paidAmountUsd = o.optDouble("paidAmountUsd", 0.0),
                            dueDate = o.optString("dueDate", "Próximo corte"),
                            type = if (o.optString("type") == "ME_DEBEN") DebtType.ME_DEBEN else DebtType.POR_PAGAR,
                            isBusiness = o.optBoolean("isBusiness", false)
                        )
                    )
                }
                _debts.value = list
            } catch (_: Exception) {}
        }

        // 2. Planes de cuotas (Cashea, Krece, WEPA, Chollo)
        val plansJson = prefs.getString("credit_plans_json", null)
        if (!plansJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(plansJson)
                val list = mutableListOf<CreditInstallmentPlan>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val platform = runCatching { CreditAppPlatform.valueOf(o.optString("platform", "CASHEA")) }
                        .getOrDefault(CreditAppPlatform.CASHEA)
                    list.add(
                        CreditInstallmentPlan(
                            id = o.optString("id"),
                            platform = platform,
                            storeOrItem = o.optString("storeOrItem"),
                            totalPriceUsd = o.optDouble("totalPriceUsd", 0.0),
                            initialPercent = o.optInt("initialPercent", 40),
                            totalInstallments = o.optInt("totalInstallments", 3),
                            paidInstallments = o.optInt("paidInstallments", 0),
                            nextPaymentDate = o.optString("nextPaymentDate", "En 14 días")
                        )
                    )
                }
                _creditPlans.value = list
            } catch (_: Exception) {}
        }

        // 3. Libreta de Pago Móvil y Zelle
        val accountsJson = prefs.getString("payment_accounts_json", null)
        if (!accountsJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(accountsJson)
                val list = mutableListOf<PaymentBookAccount>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val type = runCatching { PaymentAccountType.valueOf(o.optString("type", "PAGO_MOVIL")) }
                        .getOrDefault(PaymentAccountType.PAGO_MOVIL)
                    list.add(
                        PaymentBookAccount(
                            id = o.optString("id"),
                            alias = o.optString("alias"),
                            type = type,
                            bankName = o.optString("bankName"),
                            phoneOrEmail = o.optString("phoneOrEmail"),
                            documentId = o.optString("documentId"),
                            holderName = o.optString("holderName")
                        )
                    )
                }
                _paymentAccounts.value = list
            } catch (_: Exception) {}
        } else {
            _paymentAccounts.value = listOf(
                PaymentBookAccount(
                    id = "pm_default",
                    alias = "Pago Móvil Principal",
                    type = PaymentAccountType.PAGO_MOVIL,
                    bankName = "0102 - Banco de Venezuela / Banesco",
                    phoneOrEmail = "0412-0000000",
                    documentId = "V-00000000",
                    holderName = "Mi Cuenta Personal"
                ),
                PaymentBookAccount(
                    id = "zelle_default",
                    alias = "Cuenta Zelle",
                    type = PaymentAccountType.ZELLE,
                    bankName = "Zelle USA",
                    phoneOrEmail = "pagos@ejemplo.com",
                    documentId = "",
                    holderName = "Titular Zelle"
                )
            )
        }

        // 4. Metas de Ahorro
        val goalsJson = prefs.getString("savings_goals_json", null)
        if (!goalsJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(goalsJson)
                val list = mutableListOf<SavingsGoalItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        SavingsGoalItem(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            targetUsd = o.optDouble("targetUsd", 100.0),
                            savedUsd = o.optDouble("savedUsd", 0.0),
                            isBusiness = o.optBoolean("isBusiness", false)
                        )
                    )
                }
                _savingsGoals.value = list
            } catch (_: Exception) {}
        } else {
            _savingsGoals.value = listOf(
                SavingsGoalItem("goal_1", "Fondo de Emergencia y Liquidez", 500.0, 150.0, false)
            )
        }

        // 5. Presupuestos
        val budgetsJson = prefs.getString("category_budgets_json", null)
        if (!budgetsJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(budgetsJson)
                val list = mutableListOf<CategoryBudgetItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        CategoryBudgetItem(
                            category = o.optString("category"),
                            monthlyLimitUsd = o.optDouble("monthlyLimitUsd", 100.0),
                            isBusiness = o.optBoolean("isBusiness", false)
                        )
                    )
                }
                _categoryBudgets.value = list
            } catch (_: Exception) {}
        } else {
            _categoryBudgets.value = listOf(
                CategoryBudgetItem("Alimentación", 200.0, false),
                CategoryBudgetItem("Transporte", 80.0, false),
                CategoryBudgetItem("Servicios", 60.0, false),
                CategoryBudgetItem("Operación", 300.0, true)
            )
        }

        // 6. Inventario
        val invJson = prefs.getString("inventory_json", null)
        if (!invJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(invJson)
                val list = mutableListOf<InventoryProductItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        InventoryProductItem(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            sku = o.optString("sku"),
                            stock = o.optInt("stock", 0),
                            costUsd = o.optDouble("costUsd", 0.0),
                            priceUsd = o.optDouble("priceUsd", 0.0)
                        )
                    )
                }
                _inventoryItems.value = list
            } catch (_: Exception) {}
        }

        // 7. Contactos (Clientes / Proveedores)
        val contactsJson = prefs.getString("business_contacts_json", null)
        if (!contactsJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(contactsJson)
                val list = mutableListOf<BusinessContactItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        BusinessContactItem(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            role = if (o.optString("role") == "PROVEEDOR") ContactRole.PROVEEDOR else ContactRole.CLIENTE,
                            phone = o.optString("phone"),
                            documentOrRif = o.optString("documentOrRif"),
                            notes = o.optString("notes")
                        )
                    )
                }
                _businessContacts.value = list
            } catch (_: Exception) {}
        }
    }

    private fun saveDebts() {
        val arr = JSONArray()
        _debts.value.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("personOrEntity", d.personOrEntity)
                    put("concept", d.concept)
                    put("totalAmountUsd", d.totalAmountUsd)
                    put("paidAmountUsd", d.paidAmountUsd)
                    put("dueDate", d.dueDate)
                    put("type", d.type.name)
                    put("isBusiness", d.isBusiness)
                }
            )
        }
        prefs.edit().putString("debts_json", arr.toString()).apply()
    }

    private fun saveCreditPlans() {
        val arr = JSONArray()
        _creditPlans.value.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("platform", p.platform.name)
                    put("storeOrItem", p.storeOrItem)
                    put("totalPriceUsd", p.totalPriceUsd)
                    put("initialPercent", p.initialPercent)
                    put("totalInstallments", p.totalInstallments)
                    put("paidInstallments", p.paidInstallments)
                    put("nextPaymentDate", p.nextPaymentDate)
                }
            )
        }
        prefs.edit().putString("credit_plans_json", arr.toString()).apply()
    }

    private fun savePaymentAccountsToPrefs() {
        val arr = JSONArray()
        _paymentAccounts.value.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("alias", a.alias)
                    put("type", a.type.name)
                    put("bankName", a.bankName)
                    put("phoneOrEmail", a.phoneOrEmail)
                    put("documentId", a.documentId)
                    put("holderName", a.holderName)
                }
            )
        }
        prefs.edit().putString("payment_accounts_json", arr.toString()).apply()
    }

    private fun saveSavingsGoals() {
        val arr = JSONArray()
        _savingsGoals.value.forEach { g ->
            arr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("title", g.title)
                    put("targetUsd", g.targetUsd)
                    put("savedUsd", g.savedUsd)
                    put("isBusiness", g.isBusiness)
                }
            )
        }
        prefs.edit().putString("savings_goals_json", arr.toString()).apply()
    }

    private fun saveBudgets() {
        val arr = JSONArray()
        _categoryBudgets.value.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("category", b.category)
                    put("monthlyLimitUsd", b.monthlyLimitUsd)
                    put("isBusiness", b.isBusiness)
                }
            )
        }
        prefs.edit().putString("category_budgets_json", arr.toString()).apply()
    }

    private fun saveInventory() {
        val arr = JSONArray()
        _inventoryItems.value.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("sku", item.sku)
                    put("stock", item.stock)
                    put("costUsd", item.costUsd)
                    put("priceUsd", item.priceUsd)
                }
            )
        }
        prefs.edit().putString("inventory_json", arr.toString()).apply()
    }

    private fun saveContacts() {
        val arr = JSONArray()
        _businessContacts.value.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("role", c.role.name)
                    put("phone", c.phone)
                    put("documentOrRif", c.documentOrRif)
                    put("notes", c.notes)
                }
            )
        }
        prefs.edit().putString("business_contacts_json", arr.toString()).apply()
    }
}
