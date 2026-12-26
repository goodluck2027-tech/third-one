package com.gl2027.antigvty01.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gl2027.antigvty01.GLApplication
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.BusinessSettings
import com.gl2027.antigvty01.data.model.CustomerSummary
import com.gl2027.antigvty01.data.model.DocLanguage
import com.gl2027.antigvty01.data.model.DocOutputType
import com.gl2027.antigvty01.data.model.DocumentRecordEntity
import com.gl2027.antigvty01.data.model.EntryCategory
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.data.model.ServiceRateEntity
import com.gl2027.antigvty01.engine.docx.DocxGenerator
import com.gl2027.antigvty01.engine.docx.WordPagePreset
import com.gl2027.antigvty01.engine.image.ImageStudioEngine
import com.gl2027.antigvty01.engine.image.PageLayoutPreset
import com.gl2027.antigvty01.engine.image.PagePaperSize
import com.gl2027.antigvty01.engine.image.PrintPhotoItem
import com.gl2027.antigvty01.engine.ocr.OcrEngine
import com.gl2027.antigvty01.engine.pdf.PdfExportEngine
import com.gl2027.antigvty01.notify.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

enum class DocToolMode { WORD_CONVERTER, OCR_ONLY }

data class DocToolsUiState(
    val mode: DocToolMode = DocToolMode.WORD_CONVERTER,
    val language: DocLanguage = DocLanguage.ENGLISH,
    val sourceUri: Uri? = null,
    val sourceLabel: String = "",
    val docTitle: String = "",
    val rawOcrText: String = "",
    val editableText: String = "",
    val isBlankTemplate: Boolean = false,
    val pagePreset: WordPagePreset = WordPagePreset.A4_NORMAL,
    val customTopMarginInches: Float = 2.8f,
    val pageCount: Int = 0,
    val isProcessing: Boolean = false,
    val statusText: String = "",
    val lastExportedFile: File? = null,
    val lastExportMime: String = ""
)

data class PrintStudioUiState(
    val items: List<PrintPhotoItem> = emptyList(),
    val paperSize: PagePaperSize = PagePaperSize.A4,
    val layoutPreset: PageLayoutPreset = PageLayoutPreset.ID_FRONT_BACK,
    val marginPx: Float = 56f,
    val spacingPx: Float = 36f,
    val drawCutBorder: Boolean = true,
    val grayscaleAll: Boolean = false,
    val editingItemId: String? = null,
    val isExporting: Boolean = false,
    val lastExportedFile: File? = null,
    val lastExportMime: String = ""
)

data class TodayStats(
    val cashCollected: Double = 0.0,
    val upiCollected: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalExpense: Double = 0.0,
    val jobsCount: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GLApplication
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    val allDues: StateFlow<List<BondDueEntity>> = repo.allDues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingDues: StateFlow<List<BondDueEntity>> = repo.pendingDues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLedger: StateFlow<List<LedgerEntryEntity>> = repo.allLedger
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serviceRates: StateFlow<List<ServiceRateEntity>> = repo.serviceRates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentDocuments: StateFlow<List<DocumentRecordEntity>> = repo.recentDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<BusinessSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettings())

    val todayStats: StateFlow<TodayStats> = allLedger.map { list ->
        val startOfDay = startOfTodayMs()
        val today = list.filter { it.timestamp >= startOfDay }
        val income = today.filter { it.category == EntryCategory.INCOME.name }
        val cash = income.filter { it.paymentMode == PaymentMode.CASH.name }.sumOf { it.amountPaid }
        val upi = income.filter { it.paymentMode == PaymentMode.UPI.name || it.paymentMode == PaymentMode.ONLINE.name }.sumOf { it.amountPaid }
        val exp = today.filter { it.category == EntryCategory.EXPENSE.name }.sumOf { it.amountTotal }
        TodayStats(
            cashCollected = cash,
            upiCollected = upi,
            totalCollected = income.sumOf { it.amountPaid },
            totalExpense = exp,
            jobsCount = today.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayStats())

    val customerSummaries: StateFlow<List<CustomerSummary>> = allLedger.map { entries ->
        entries.filter { it.category == EntryCategory.INCOME.name && it.customerName.isNotBlank() }
            .groupBy { it.customerName.trim().lowercase() }
            .map { (_, group) ->
                val latest = group.maxByOrNull { it.timestamp }
                CustomerSummary(
                    customerName = latest?.customerName ?: "",
                    phone = group.firstOrNull { it.phone.isNotBlank() }?.phone.orEmpty(),
                    totalBilled = group.sumOf { it.amountTotal },
                    totalPaid = group.sumOf { it.amountPaid },
                    pendingBalance = group.sumOf { it.balance },
                    entryCount = group.size,
                    lastTimestamp = latest?.timestamp ?: 0L
                )
            }
            .sortedWith(compareByDescending<CustomerSummary> { it.pendingBalance }.thenByDescending { it.lastTimestamp })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _docState = MutableStateFlow(DocToolsUiState())
    val docState: StateFlow<DocToolsUiState> = _docState.asStateFlow()

    private val _printState = MutableStateFlow(PrintStudioUiState())
    val printState: StateFlow<PrintStudioUiState> = _printState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _navTarget = MutableStateFlow<String?>(null)
    val navTarget: StateFlow<String?> = _navTarget.asStateFlow()

    fun consumeNavTarget() {
        _navTarget.value = null
    }

    fun requestNavigate(route: String) {
        _navTarget.value = route
    }

    // ---- Incoming WhatsApp / Android Share Intents ----
    fun handleSharedImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val newItems = uris.map { PrintPhotoItem(id = UUID.randomUUID().toString(), uri = it) }
        _printState.value = _printState.value.copy(
            items = _printState.value.items + newItems,
            layoutPreset = if (_printState.value.items.size + newItems.size == 2) PageLayoutPreset.ID_FRONT_BACK else _printState.value.layoutPreset
        )
        _navTarget.value = "print"
        emitMessage("${uris.size} photo(s) loaded into Print Studio!")
    }

    fun handleSharedPdf(uri: Uri) {
        _docState.value = _docState.value.copy(
            sourceUri = uri,
            sourceLabel = "Shared PDF",
            docTitle = "Shared_Document",
            lastExportedFile = null
        )
        _navTarget.value = "docs"
        runOcrOnCurrentSource()
    }

    // ---- Doc Tools / Word / OCR ----
    fun setDocMode(mode: DocToolMode) {
        _docState.value = _docState.value.copy(mode = mode)
    }

    fun setDocLanguage(lang: DocLanguage) {
        _docState.value = _docState.value.copy(language = lang)
    }

    fun setDocTitle(title: String) {
        _docState.value = _docState.value.copy(docTitle = title)
    }

    fun setEditableText(text: String) {
        _docState.value = _docState.value.copy(editableText = text)
    }

    fun setWordPagePreset(preset: WordPagePreset) {
        _docState.value = _docState.value.copy(
            pagePreset = preset,
            customTopMarginInches = preset.defaultTopInches
        )
    }

    fun setBondTopMargin(inches: Float) {
        _docState.value = _docState.value.copy(customTopMarginInches = inches)
    }

    fun toggleBlankTemplate(enable: Boolean) {
        val current = _docState.value
        val newText = if (enable && current.rawOcrText.isNotBlank()) {
            OcrEngine.convertToBlankTemplate(current.rawOcrText, current.language)
        } else if (!enable && current.rawOcrText.isNotBlank()) {
            current.rawOcrText
        } else current.editableText
        _docState.value = current.copy(isBlankTemplate = enable, editableText = newText)
    }

    fun applyBlankTemplateToCurrentText() {
        val current = _docState.value
        if (current.editableText.isBlank()) return
        val converted = OcrEngine.convertToBlankTemplate(current.editableText, current.language)
        _docState.value = current.copy(isBlankTemplate = true, editableText = converted)
        emitMessage("Blank editable fields created!")
    }

    fun insertSourceUri(uri: Uri, label: String, autoRun: Boolean = true) {
        val cleanTitle = label.substringBeforeLast(".").ifBlank { "GL2027_Doc" }
        _docState.value = _docState.value.copy(
            sourceUri = uri,
            sourceLabel = label,
            docTitle = cleanTitle,
            lastExportedFile = null
        )
        if (autoRun) runOcrOnCurrentSource()
    }

    fun runOcrOnCurrentSource() {
        val uri = _docState.value.sourceUri ?: return
        val lang = _docState.value.language
        viewModelScope.launch {
            _docState.value = _docState.value.copy(isProcessing = true, statusText = "Preparing file…")
            try {
                val result = OcrEngine.recognizeUri(app, uri, lang) { msg ->
                    _docState.value = _docState.value.copy(statusText = msg)
                }
                val isBlank = _docState.value.isBlankTemplate && _docState.value.mode == DocToolMode.WORD_CONVERTER
                val displayText = if (isBlank) OcrEngine.convertToBlankTemplate(result.fullText, lang) else result.fullText
                _docState.value = _docState.value.copy(
                    rawOcrText = result.fullText,
                    editableText = displayText,
                    pageCount = result.pageCount,
                    isProcessing = false,
                    statusText = "Done (${result.pageCount} page${if (result.pageCount > 1) "s" else ""})"
                )
                if (result.fullText.isBlank()) {
                    emitMessage("No readable text detected. Try clearer lighting or switch EN/मराठी.")
                } else {
                    emitMessage("Extracted text from ${result.pageCount} page(s)!")
                }
            } catch (e: Exception) {
                _docState.value = _docState.value.copy(isProcessing = false, statusText = "Failed")
                emitMessage("OCR Error: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun exportWordDocx(onReady: (File, String) -> Unit) {
        val s = _docState.value
        if (s.editableText.isBlank()) {
            emitMessage("Please scan or enter text first.")
            return
        }
        viewModelScope.launch {
            _docState.value = s.copy(isProcessing = true, statusText = "Generating Word (.docx)…")
            try {
                val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                val file = withContext(Dispatchers.IO) {
                    DocxGenerator.generateDocumentDocx(
                        context = app,
                        title = s.docTitle.ifBlank { "GL2027_Document" },
                        bodyText = s.editableText,
                        language = s.language,
                        preset = s.pagePreset,
                        customTopMarginInches = s.customTopMarginInches,
                        isBlankTemplate = s.isBlankTemplate
                    )
                }
                repo.addDocumentRecord(
                    DocumentRecordEntity(
                        title = s.docTitle.ifBlank { file.nameWithoutExtension },
                        outputType = if (s.isBlankTemplate) DocOutputType.WORD_TEMPLATE.name else DocOutputType.WORD_EDITABLE.name,
                        language = s.language.name,
                        filePath = file.absolutePath,
                        mimeType = mime,
                        textPreview = s.editableText.take(120)
                    )
                )
                _docState.value = _docState.value.copy(
                    isProcessing = false,
                    statusText = "Saved ${file.name}",
                    lastExportedFile = file,
                    lastExportMime = mime
                )
                onReady(file, mime)
            } catch (e: Exception) {
                _docState.value = _docState.value.copy(isProcessing = false, statusText = "Export failed")
                emitMessage("Word export failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportOcrTxt(onReady: (File, String) -> Unit) {
        val s = _docState.value
        if (s.editableText.isBlank()) {
            emitMessage("No OCR text to save.")
            return
        }
        viewModelScope.launch {
            val mime = "text/plain"
            val file = withContext(Dispatchers.IO) {
                PdfExportEngine.saveTextFile(app, s.docTitle.ifBlank { "OCR" }, s.editableText)
            }
            repo.addDocumentRecord(
                DocumentRecordEntity(
                    title = s.docTitle.ifBlank { file.nameWithoutExtension },
                    outputType = DocOutputType.OCR_TEXT.name,
                    language = s.language.name,
                    filePath = file.absolutePath,
                    mimeType = mime,
                    textPreview = s.editableText.take(120)
                )
            )
            _docState.value = _docState.value.copy(lastExportedFile = file, lastExportMime = mime)
            onReady(file, mime)
        }
    }

    // ---- Print Studio ----
    fun addPrintPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val newItems = uris.map { PrintPhotoItem(id = UUID.randomUUID().toString(), uri = it) }
        val updated = _printState.value.items + newItems
        val suggested = when {
            _printState.value.items.isEmpty() && updated.size == 1 -> PageLayoutPreset.SINGLE
            _printState.value.items.isEmpty() && updated.size == 2 -> PageLayoutPreset.ID_FRONT_BACK
            _printState.value.items.isEmpty() && updated.size in 3..4 -> PageLayoutPreset.FOUR_GRID
            _printState.value.items.isEmpty() && updated.size >= 5 -> PageLayoutPreset.SIX_GRID
            else -> _printState.value.layoutPreset
        }
        _printState.value = _printState.value.copy(items = updated, layoutPreset = suggested)
    }

    fun removePrintPhoto(id: String) {
        _printState.value = _printState.value.copy(
            items = _printState.value.items.filterNot { it.id == id },
            editingItemId = if (_printState.value.editingItemId == id) null else _printState.value.editingItemId
        )
    }

    fun duplicatePrintPhoto(id: String) {
        val list = _printState.value.items.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list.add(idx + 1, list[idx].copy(id = UUID.randomUUID().toString()))
            _printState.value = _printState.value.copy(items = list)
        }
    }

    fun movePrintPhoto(id: String, delta: Int) {
        val list = _printState.value.items.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        val target = idx + delta
        if (idx >= 0 && target in list.indices) {
            val item = list.removeAt(idx)
            list.add(target, item)
            _printState.value = _printState.value.copy(items = list)
        }
    }

    fun clearAllPrintPhotos() {
        _printState.value = _printState.value.copy(items = emptyList(), editingItemId = null, lastExportedFile = null)
    }

    fun openPhotoEditor(id: String?) {
        _printState.value = _printState.value.copy(editingItemId = id)
    }

    fun updatePhotoItem(updated: PrintPhotoItem) {
        _printState.value = _printState.value.copy(
            items = _printState.value.items.map { if (it.id == updated.id) updated else it }
        )
    }

    fun updatePrintSettings(
        paperSize: PagePaperSize = _printState.value.paperSize,
        layoutPreset: PageLayoutPreset = _printState.value.layoutPreset,
        marginPx: Float = _printState.value.marginPx,
        spacingPx: Float = _printState.value.spacingPx,
        drawCutBorder: Boolean = _printState.value.drawCutBorder,
        grayscaleAll: Boolean = _printState.value.grayscaleAll
    ) {
        _printState.value = _printState.value.copy(
            paperSize = paperSize,
            layoutPreset = layoutPreset,
            marginPx = marginPx,
            spacingPx = spacingPx,
            drawCutBorder = drawCutBorder,
            grayscaleAll = grayscaleAll
        )
    }

    fun exportPrintPdf(onReady: (File, String) -> Unit) {
        val s = _printState.value
        if (s.items.isEmpty()) {
            emitMessage("Add at least 1 photo first.")
            return
        }
        viewModelScope.launch {
            _printState.value = s.copy(isExporting = true)
            try {
                val mime = "application/pdf"
                val file = withContext(Dispatchers.IO) {
                    val pages = ImageStudioEngine.composePages(
                        context = app,
                        items = s.items,
                        paperSize = s.paperSize,
                        layout = s.layoutPreset,
                        marginPx = s.marginPx.toInt(),
                        spacingPx = s.spacingPx.toInt(),
                        drawCutBorder = s.drawCutBorder,
                        grayscaleAll = s.grayscaleAll,
                        previewScale = 1.0f
                    )
                    try {
                        PdfExportEngine.saveBitmapsAsPdf(app, pages, s.paperSize, "GL2027_Print_${s.paperSize.name}")
                    } finally {
                        pages.forEach { it.recycle() }
                    }
                }
                repo.addDocumentRecord(
                    DocumentRecordEntity(
                        title = "Print ${s.paperSize.label} (${s.items.size} photos)",
                        outputType = DocOutputType.PRINT_PDF.name,
                        language = DocLanguage.ENGLISH.name,
                        filePath = file.absolutePath,
                        mimeType = mime,
                        textPreview = "${s.layoutPreset.label} • ${s.paperSize.label}"
                    )
                )
                _printState.value = _printState.value.copy(isExporting = false, lastExportedFile = file, lastExportMime = mime)
                onReady(file, mime)
            } catch (e: Exception) {
                _printState.value = _printState.value.copy(isExporting = false)
                emitMessage("PDF error: ${e.localizedMessage}")
            }
        }
    }

    fun exportPrintJpg(onReady: (File, String) -> Unit) {
        val s = _printState.value
        if (s.items.isEmpty()) {
            emitMessage("Add at least 1 photo first.")
            return
        }
        viewModelScope.launch {
            _printState.value = s.copy(isExporting = true)
            try {
                val mime = "image/jpeg"
                val file = withContext(Dispatchers.IO) {
                    val pages = ImageStudioEngine.composePages(
                        context = app,
                        items = s.items,
                        paperSize = s.paperSize,
                        layout = s.layoutPreset,
                        marginPx = s.marginPx.toInt(),
                        spacingPx = s.spacingPx.toInt(),
                        drawCutBorder = s.drawCutBorder,
                        grayscaleAll = s.grayscaleAll,
                        previewScale = 1.0f
                    )
                    val first = pages.first()
                    try {
                        PdfExportEngine.saveBitmapAsJpg(app, first, "GL2027_Arranged")
                    } finally {
                        pages.forEach { it.recycle() }
                    }
                }
                _printState.value = _printState.value.copy(isExporting = false, lastExportedFile = file, lastExportMime = mime)
                onReady(file, mime)
            } catch (e: Exception) {
                _printState.value = _printState.value.copy(isExporting = false)
                emitMessage("Image export error: ${e.localizedMessage}")
            }
        }
    }

    // ---- Bond Dues ----
    fun addBondDue(
        customerName: String,
        phone: String,
        bondType: String,
        amountTotal: Double,
        dueAtMs: Long,
        note: String,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            val due = BondDueEntity(
                customerName = customerName.trim(),
                phone = phone.trim(),
                bondType = bondType.trim().ifBlank { "Bond" },
                amountTotal = amountTotal,
                dueAt = dueAtMs,
                note = note.trim(),
                reminderEnabled = reminderEnabled
            )
            val id = repo.addBondDue(due)
            if (reminderEnabled) {
                ReminderScheduler.scheduleDueReminder(app, id, dueAtMs)
            }
            emitMessage("Added due reminder for ${due.customerName} (₹${amountTotal.toInt()})")
        }
    }

    fun recordDuePayment(due: BondDueEntity, payAmount: Double, mode: PaymentMode) {
        viewModelScope.launch {
            repo.recordDuePayment(due, payAmount, mode)
            if (payAmount >= due.balance - 0.01) {
                ReminderScheduler.cancelDueReminder(app, due.id)
                emitMessage("Marked ${due.customerName} PAID (₹${payAmount.toInt()} ${mode.name})")
            } else {
                emitMessage("Recorded partial ₹${payAmount.toInt()} (${mode.name}) from ${due.customerName}")
            }
        }
    }

    fun deleteBondDue(due: BondDueEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancelDueReminder(app, due.id)
            repo.deleteBondDue(due)
            emitMessage("Removed due reminder")
        }
    }

    // ---- Daily Register / Khata ----
    fun quickAddServiceSale(rate: ServiceRateEntity, mode: PaymentMode = PaymentMode.CASH, customerName: String = "Walk-in Customer") {
        viewModelScope.launch {
            repo.addLedgerEntry(
                LedgerEntryEntity(
                    customerName = customerName,
                    serviceName = rate.name,
                    category = EntryCategory.INCOME.name,
                    amountTotal = rate.defaultAmount,
                    amountPaid = if (mode == PaymentMode.PENDING) 0.0 else rate.defaultAmount,
                    paymentMode = mode.name
                )
            )
            emitMessage("+₹${rate.defaultAmount.toInt()} ${rate.name} (${mode.name})")
        }
    }

    fun addManualLedgerEntry(
        customerName: String,
        phone: String,
        serviceName: String,
        category: EntryCategory,
        amountTotal: Double,
        amountPaid: Double,
        paymentMode: PaymentMode,
        note: String
    ) {
        viewModelScope.launch {
            repo.addLedgerEntry(
                LedgerEntryEntity(
                    customerName = customerName.trim().ifBlank { if (category == EntryCategory.EXPENSE) "Shop Expense" else "Walk-in Customer" },
                    phone = phone.trim(),
                    serviceName = serviceName.trim().ifBlank { if (category == EntryCategory.EXPENSE) "Expense" else "Service" },
                    category = category.name,
                    amountTotal = amountTotal,
                    amountPaid = if (category == EntryCategory.EXPENSE) amountTotal else amountPaid,
                    paymentMode = if (category == EntryCategory.EXPENSE) PaymentMode.EXPENSE.name else paymentMode.name,
                    note = note.trim()
                )
            )
            emitMessage(if (category == EntryCategory.EXPENSE) "Expense ₹${amountTotal.toInt()} logged" else "Entry ₹${amountTotal.toInt()} added to Khata")
        }
    }

    fun deleteLedgerEntry(entry: LedgerEntryEntity) {
        viewModelScope.launch {
            repo.deleteLedgerEntry(entry)
            emitMessage("Entry deleted")
        }
    }

    fun exportKhataDocx(periodLabel: String, entries: List<LedgerEntryEntity>, onReady: (File, String) -> Unit) {
        viewModelScope.launch {
            val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            val file = withContext(Dispatchers.IO) {
                DocxGenerator.generateKhataReportDocx(app, settings.value.shopName, periodLabel, entries)
            }
            onReady(file, mime)
        }
    }

    fun exportKhataPdf(periodLabel: String, entries: List<LedgerEntryEntity>, onReady: (File, String) -> Unit) {
        viewModelScope.launch {
            val mime = "application/pdf"
            val file = withContext(Dispatchers.IO) {
                PdfExportEngine.saveKhataPdf(app, settings.value.shopName, periodLabel, entries)
            }
            onReady(file, mime)
        }
    }

    fun exportKhataCsv(entries: List<LedgerEntryEntity>, onReady: (File, String) -> Unit) {
        viewModelScope.launch {
            val mime = "text/csv"
            val file = withContext(Dispatchers.IO) {
                PdfExportEngine.saveKhataCsv(app, entries)
            }
            onReady(file, mime)
        }
    }

    fun saveServiceRate(rate: ServiceRateEntity) {
        viewModelScope.launch {
            repo.addOrUpdateRate(rate)
            emitMessage("Saved rate: ${rate.name} — ₹${rate.defaultAmount.toInt()}")
        }
    }

    fun deleteServiceRate(rate: ServiceRateEntity) {
        viewModelScope.launch { repo.deleteRate(rate) }
    }

    fun updateSettings(newSettings: BusinessSettings) {
        viewModelScope.launch {
            settingsStore.update(newSettings)
            ReminderScheduler.scheduleDailyEodSummary(
                app,
                hour = newSettings.eodReminderHour,
                minute = newSettings.eodReminderMinute,
                enabled = newSettings.eodReminderEnabled
            )
            emitMessage("Settings saved!")
        }
    }

    private fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    companion object {
        fun startOfTodayMs(): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
