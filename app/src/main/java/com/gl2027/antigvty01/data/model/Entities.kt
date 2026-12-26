package com.gl2027.antigvty01.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DueStatus { PENDING, PARTIAL, PAID }
enum class PaymentMode { CASH, UPI, ONLINE, PENDING, EXPENSE }
enum class EntryCategory { INCOME, EXPENSE }
enum class DocLanguage { ENGLISH, MARATHI }
enum class DocOutputType { WORD_EDITABLE, WORD_TEMPLATE, OCR_TEXT, PRINT_PDF, PRINT_IMAGE }

@Entity(tableName = "bond_dues")
data class BondDueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val phone: String = "",
    val bondType: String,
    val amountTotal: Double,
    val amountPaid: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dueAt: Long = System.currentTimeMillis() + 4 * 60 * 60 * 1000L,
    val status: String = DueStatus.PENDING.name,
    val paidAt: Long? = null,
    val paymentMode: String = PaymentMode.PENDING.name,
    val reminderEnabled: Boolean = true
) {
    val balance: Double get() = (amountTotal - amountPaid).coerceAtLeast(0.0)
    val isPaid: Boolean get() = status == DueStatus.PAID.name || balance <= 0.01
    val isOverdue: Boolean get() = !isPaid && System.currentTimeMillis() > dueAt
}

@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String = "Walk-in Customer",
    val phone: String = "",
    val serviceName: String,
    val category: String = EntryCategory.INCOME.name,
    val amountTotal: Double,
    val amountPaid: Double,
    val paymentMode: String = PaymentMode.CASH.name,
    val note: String = "",
    val linkedDueId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    val balance: Double get() = if (category == EntryCategory.EXPENSE.name) 0.0 else (amountTotal - amountPaid).coerceAtLeast(0.0)
}

@Entity(tableName = "service_rates")
data class ServiceRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val defaultAmount: Double,
    val tag: String = "SERVICE",
    val sortOrder: Int = 0
)

@Entity(tableName = "document_records")
data class DocumentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val outputType: String,
    val language: String = DocLanguage.ENGLISH.name,
    val filePath: String,
    val mimeType: String,
    val textPreview: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class CustomerSummary(
    val customerName: String,
    val phone: String,
    val totalBilled: Double,
    val totalPaid: Double,
    val pendingBalance: Double,
    val entryCount: Int,
    val lastTimestamp: Long
)

data class BusinessSettings(
    val shopName: String = "GL 2027 Bond & Notary Multiservice",
    val ownerName: String = "",
    val shopPhone: String = "",
    val shopAddress: String = "",
    val defaultOcrLanguage: DocLanguage = DocLanguage.ENGLISH,
    val reminderLanguage: DocLanguage = DocLanguage.MARATHI,
    val bondTopMarginInches: Float = 2.8f,
    val eodReminderEnabled: Boolean = true,
    val eodReminderHour: Int = 19,
    val eodReminderMinute: Int = 0
)
