package com.gl2027.antigvty01.data.repository

import com.gl2027.antigvty01.data.db.AppDatabase
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.DocumentRecordEntity
import com.gl2027.antigvty01.data.model.DueStatus
import com.gl2027.antigvty01.data.model.EntryCategory
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.data.model.ServiceRateEntity
import kotlinx.coroutines.flow.Flow

class AppRepository(private val db: AppDatabase) {
    private val bondDueDao = db.bondDueDao()
    private val ledgerDao = db.ledgerDao()
    private val rateDao = db.serviceRateDao()
    private val docDao = db.documentRecordDao()

    val allDues: Flow<List<BondDueEntity>> = bondDueDao.observeAll()
    val pendingDues: Flow<List<BondDueEntity>> = bondDueDao.observePending()
    val allLedger: Flow<List<LedgerEntryEntity>> = ledgerDao.observeAll()
    val serviceRates: Flow<List<ServiceRateEntity>> = rateDao.observeAll()
    val recentDocuments: Flow<List<DocumentRecordEntity>> = docDao.observeRecent()

    suspend fun seedDefaultRatesIfNeeded() {
        if (rateDao.count() == 0) {
            rateDao.insertAll(
                listOf(
                    ServiceRateEntity(name = "Print B&W", defaultAmount = 10.0, tag = "PRINT", sortOrder = 1),
                    ServiceRateEntity(name = "ID Front & Back", defaultAmount = 20.0, tag = "PRINT", sortOrder = 2),
                    ServiceRateEntity(name = "Clean Photo Print", defaultAmount = 30.0, tag = "PRINT", sortOrder = 3),
                    ServiceRateEntity(name = "OCR (EN / मराठी)", defaultAmount = 30.0, tag = "OCR", sortOrder = 4),
                    ServiceRateEntity(name = "PDF to Word (.docx)", defaultAmount = 50.0, tag = "WORD", sortOrder = 5),
                    ServiceRateEntity(name = "Notary Fee", defaultAmount = 100.0, tag = "NOTARY", sortOrder = 6),
                    ServiceRateEntity(name = "₹100 Bond + Fee", defaultAmount = 150.0, tag = "BOND", sortOrder = 7),
                    ServiceRateEntity(name = "Affidavit", defaultAmount = 200.0, tag = "AFFIDAVIT", sortOrder = 8),
                    ServiceRateEntity(name = "Agreement Typing", defaultAmount = 300.0, tag = "AGREEMENT", sortOrder = 9),
                    ServiceRateEntity(name = "₹500 Bond + Fee", defaultAmount = 580.0, tag = "BOND", sortOrder = 10)
                )
            )
        }
    }

    suspend fun addBondDue(due: BondDueEntity): Long {
        val id = bondDueDao.insert(due)
        // Also record as pending in unified daily register so Khata stays accurate automatically
        ledgerDao.insert(
            LedgerEntryEntity(
                customerName = due.customerName,
                phone = due.phone,
                serviceName = due.bondType,
                category = EntryCategory.INCOME.name,
                amountTotal = due.amountTotal,
                amountPaid = due.amountPaid,
                paymentMode = if (due.amountPaid >= due.amountTotal) PaymentMode.CASH.name else PaymentMode.PENDING.name,
                note = due.note.ifBlank { "Temporary Bond Due" },
                linkedDueId = id,
                timestamp = due.createdAt
            )
        )
        return id
    }

    suspend fun recordDuePayment(due: BondDueEntity, payAmount: Double, mode: PaymentMode) {
        val newPaid = (due.amountPaid + payAmount).coerceAtMost(due.amountTotal)
        val isNowPaid = newPaid >= due.amountTotal - 0.01
        val updatedDue = due.copy(
            amountPaid = newPaid,
            status = if (isNowPaid) DueStatus.PAID.name else DueStatus.PARTIAL.name,
            paidAt = if (isNowPaid) System.currentTimeMillis() else due.paidAt,
            paymentMode = mode.name
        )
        bondDueDao.update(updatedDue)

        val linked = ledgerDao.getByLinkedDueId(due.id)
        if (linked != null) {
            ledgerDao.update(
                linked.copy(
                    amountPaid = newPaid,
                    paymentMode = if (isNowPaid) mode.name else PaymentMode.PENDING.name,
                    note = if (isNowPaid) "${linked.note} • Paid via ${mode.name}".trim(' ', '•')
                    else "${linked.note} • Partial ₹${payAmount.toInt()} (${mode.name})".trim(' ', '•')
                )
            )
        } else {
            ledgerDao.insert(
                LedgerEntryEntity(
                    customerName = due.customerName,
                    phone = due.phone,
                    serviceName = "${due.bondType} (Due Received)",
                    category = EntryCategory.INCOME.name,
                    amountTotal = payAmount,
                    amountPaid = payAmount,
                    paymentMode = mode.name,
                    note = due.note,
                    linkedDueId = due.id,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteBondDue(due: BondDueEntity) {
        bondDueDao.delete(due)
    }

    suspend fun getPendingDuesNow(): List<BondDueEntity> = bondDueDao.getPendingNow()

    suspend fun addLedgerEntry(entry: LedgerEntryEntity): Long = ledgerDao.insert(entry)

    suspend fun deleteLedgerEntry(entry: LedgerEntryEntity) = ledgerDao.delete(entry)

    suspend fun addOrUpdateRate(rate: ServiceRateEntity) {
        if (rate.id == 0L) rateDao.insert(rate) else rateDao.update(rate)
    }

    suspend fun deleteRate(rate: ServiceRateEntity) = rateDao.delete(rate)

    suspend fun addDocumentRecord(record: DocumentRecordEntity): Long = docDao.insert(record)

    suspend fun deleteDocumentRecord(record: DocumentRecordEntity) = docDao.delete(record)
}
