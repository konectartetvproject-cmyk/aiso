package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "finance_transactions")
data class FinanceTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val isIncome: Boolean,
    val amount: Double, // Stored in USD base for unified calculations
    val description: String,
    val category: String = "General",
    val isBusiness: Boolean = false,
    val originalCurrency: String = "USD",
    val originalAmount: Double = amount,
    val exchangeRateUsed: Double = 1.0,
    val timestamp: Long = System.currentTimeMillis()
)
