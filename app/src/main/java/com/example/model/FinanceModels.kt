package com.example.model

enum class FinanceCurrency(val code: String, val symbol: String, val label: String) {
    USD("USD", "$", "Dólares ($)"),
    VES("VES", "Bs.", "Bolívares (Bs.)"),
    EUR("EUR", "€", "Euros (€)")
}

enum class ConversionDirection(val label: String, val fromSymbol: String, val toSymbol: String) {
    USD_TO_VES("$ → Bs (BCV)", "$", "Bs."),
    VES_TO_USD("Bs → $ (BCV)", "Bs.", "$"),
    EUR_TO_VES("€ → Bs (BCV)", "€", "Bs."),
    VES_TO_EUR("Bs → € (BCV)", "Bs.", "€")
}

enum class DebtType(val label: String) {
    POR_PAGAR("Por Pagar"),
    ME_DEBEN("Me Deben")
}

data class DebtRecord(
    val id: String,
    val personOrEntity: String,
    val concept: String,
    val totalAmountUsd: Double,
    val paidAmountUsd: Double = 0.0,
    val dueDate: String = "Próximo corte",
    val type: DebtType = DebtType.POR_PAGAR,
    val isBusiness: Boolean = false
) {
    val remainingUsd: Double get() = (totalAmountUsd - paidAmountUsd).coerceAtLeast(0.0)
    val isSettled: Boolean get() = remainingUsd <= 0.01
}

enum class CreditAppPlatform(
    val displayName: String,
    val badgeColorHex: Long,
    val defaultInitialPercent: Int,
    val defaultInstallments: Int,
    val description: String
) {
    CASHEA("Cashea", 0xFFFACC15, 40, 3, "Inicial desde 40% + 3 cuotas sin interés cada 14 días"),
    KRECE("Krece", 0xFF10B981, 35, 4, "Inicial desde 35% + hasta 4 o 6 cuotas quincenales"),
    WEPA("WEPA", 0xFF8B5CF6, 40, 3, "Inicial de 40% + 3 cuotas quincenales sin interés"),
    CHOLLO("Chollo", 0xFFEF4444, 50, 3, "Inicial de 50% + 3 cuotas en tiendas afiliadas")
}

data class CreditInstallmentPlan(
    val id: String,
    val platform: CreditAppPlatform,
    val storeOrItem: String,
    val totalPriceUsd: Double,
    val initialPercent: Int,
    val totalInstallments: Int,
    val paidInstallments: Int = 0,
    val nextPaymentDate: String = "En 14 días"
) {
    val initialAmountUsd: Double get() = totalPriceUsd * (initialPercent / 100.0)
    val financedAmountUsd: Double get() = (totalPriceUsd - initialAmountUsd).coerceAtLeast(0.0)
    val installmentAmountUsd: Double
        get() = if (totalInstallments > 0) financedAmountUsd / totalInstallments else 0.0
    val remainingInstallments: Int
        get() = (totalInstallments - paidInstallments).coerceAtLeast(0)
    val remainingBalanceUsd: Double
        get() = remainingInstallments * installmentAmountUsd
}

enum class PaymentAccountType(val label: String) {
    PAGO_MOVIL("Pago Móvil"),
    ZELLE("Zelle"),
    BINANCE("Binance Pay"),
    TRANSFERENCIA("Transferencia")
}

data class PaymentBookAccount(
    val id: String,
    val alias: String,
    val type: PaymentAccountType,
    val bankName: String = "",
    val phoneOrEmail: String = "",
    val documentId: String = "",
    val holderName: String = ""
)

data class SavingsGoalItem(
    val id: String,
    val title: String,
    val targetUsd: Double,
    val savedUsd: Double,
    val isBusiness: Boolean = false
)

data class CategoryBudgetItem(
    val category: String,
    val monthlyLimitUsd: Double,
    val isBusiness: Boolean = false
)

data class InventoryProductItem(
    val id: String,
    val name: String,
    val sku: String,
    val stock: Int,
    val costUsd: Double,
    val priceUsd: Double
)

enum class ContactRole(val label: String) {
    CLIENTE("Cliente"),
    PROVEEDOR("Proveedor")
}

data class BusinessContactItem(
    val id: String,
    val name: String,
    val role: ContactRole,
    val phone: String,
    val documentOrRif: String,
    val notes: String
)

data class AiReceiptExtraction(
    val description: String,
    val amount: Double,
    val currency: String,
    val isIncome: Boolean,
    val category: String,
    val summaryNote: String
)

data class AiSavingsBudgetAdvisorPlan(
    val executiveDiagnosis: String,
    val savingsRecommendation: String,
    val currencyProtectionTip: String,
    val suggestedGoalTitle: String,
    val suggestedGoalUsd: Double,
    val suggestedMonthlySavingUsd: Double,
    val recommendedBudgets: List<CategoryBudgetItem>
)

