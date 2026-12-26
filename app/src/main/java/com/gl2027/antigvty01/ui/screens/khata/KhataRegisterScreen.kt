package com.gl2027.antigvty01.ui.screens.khata

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gl2027.antigvty01.data.model.BusinessSettings
import com.gl2027.antigvty01.data.model.DocLanguage
import com.gl2027.antigvty01.data.model.EntryCategory
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.data.model.ServiceRateEntity
import com.gl2027.antigvty01.engine.share.ShareHelper
import com.gl2027.antigvty01.ui.components.StatusBadge
import com.gl2027.antigvty01.ui.components.formatDateTimeShort
import com.gl2027.antigvty01.ui.components.formatRupees
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.MainViewModel
import java.util.Calendar

private enum class KhataTab(val label: String) {
    REGISTER("Daily Register"),
    CUSTOMERS("Customers"),
    SETTINGS("Rates & Setup")
}

private enum class DateFilter(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    WEEK("7 Days"),
    MONTH("This Month"),
    ALL("All")
}

@Composable
fun KhataRegisterScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val allEntries by vm.allLedger.collectAsStateWithLifecycle()
    val customers by vm.customerSummaries.collectAsStateWithLifecycle()
    val rates by vm.serviceRates.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(KhataTab.REGISTER) }
    var dateFilter by remember { mutableStateOf(DateFilter.TODAY) }
    var search by remember { mutableStateOf("") }
    var showAddEntry by remember { mutableStateOf(false) }
    var showAddRate by remember { mutableStateOf(false) }

    val filteredEntries = remember(allEntries, dateFilter, search) {
        val now = Calendar.getInstance()
        val startOfToday = MainViewModel.startOfTodayMs()
        val startOfYesterday = startOfToday - 24L * 60 * 60 * 1000
        val startOfWeek = startOfToday - 6L * 24 * 60 * 60 * 1000
        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
        val endMs = now.timeInMillis + 60_000L

        allEntries.filter { e ->
            val matchDate = when (dateFilter) {
                DateFilter.TODAY -> e.timestamp >= startOfToday
                DateFilter.YESTERDAY -> e.timestamp in startOfYesterday until startOfToday
                DateFilter.WEEK -> e.timestamp >= startOfWeek
                DateFilter.MONTH -> e.timestamp >= startOfMonth
                DateFilter.ALL -> e.timestamp <= endMs
            }
            val matchSearch = search.isBlank() ||
                e.customerName.contains(search, true) ||
                e.serviceName.contains(search, true) ||
                e.note.contains(search, true)
            matchDate && matchSearch
        }
    }

    val totalCollected = remember(filteredEntries) { filteredEntries.filter { it.category == "INCOME" }.sumOf { it.amountPaid } }
    val cashSum = remember(filteredEntries) { filteredEntries.filter { it.category == "INCOME" && it.paymentMode == "CASH" }.sumOf { it.amountPaid } }
    val upiSum = remember(filteredEntries) { filteredEntries.filter { it.category == "INCOME" && (it.paymentMode == "UPI" || it.paymentMode == "ONLINE") }.sumOf { it.amountPaid } }
    val pendingSum = remember(filteredEntries) { filteredEntries.filter { it.category == "INCOME" }.sumOf { it.balance } }
    val expenseSum = remember(filteredEntries) { filteredEntries.filter { it.category == "EXPENSE" }.sumOf { it.amountTotal } }

    Box(modifier = Modifier.fillMaxSize().background(GLColors.Background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column {
                    Text("Khata & Daily Register", style = MaterialTheme.typography.headlineSmall, color = GLColors.Navy)
                    Text("Fees tracking, customer balances, Galla closing & Word/PDF/Excel reports", style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    KhataTab.entries.forEachIndexed { i, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(i, KhataTab.entries.size)
                        ) {
                            Text(tab.label, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
            }

            when (activeTab) {
                KhataTab.REGISTER -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            DateFilter.entries.forEach { df ->
                                FilterChip(
                                    selected = dateFilter == df,
                                    onClick = { dateFilter = df },
                                    label = { Text(df.label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    // Summary Card
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = GLColors.Navy)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    SummaryCell("Collected", formatRupees(totalCollected), Color(0xFF6EE7B7))
                                    SummaryCell("Cash", formatRupees(cashSum), Color.White)
                                    SummaryCell("UPI", formatRupees(upiSum), Color.White)
                                    SummaryCell("Pending", formatRupees(pendingSum), Color(0xFFFCD34D))
                                }
                                if (expenseSum > 0) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Expenses: -${formatRupees(expenseSum)}  •  Net in Hand: ${formatRupees(totalCollected - expenseSum)}",
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Export Row
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Button(
                                onClick = {
                                    val msg = buildString {
                                        append("*${settings.shopName} — Closing Summary (${dateFilter.label})*\n")
                                        append("Collected: *${formatRupees(totalCollected)}*\n")
                                        append("  • Cash: ${formatRupees(cashSum)}\n")
                                        append("  • UPI/Online: ${formatRupees(upiSum)}\n")
                                        append("Pending Dues: *${formatRupees(pendingSum)}*\n")
                                        if (expenseSum > 0) append("Expenses: ${formatRupees(expenseSum)}\n")
                                        append("Total Entries: ${filteredEntries.size}")
                                    }
                                    ShareHelper.shareText(context, msg, "Share Closing Report", preferWhatsApp = true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GLColors.WhatsApp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp EOD", fontSize = 11.5.sp)
                            }
                            OutlinedButton(
                                onClick = { vm.exportKhataDocx(dateFilter.label, filteredEntries) { f, m -> ShareHelper.shareFile(context, f, m, "Khata Report") } },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Word .docx", fontSize = 11.5.sp)
                            }
                            OutlinedButton(
                                onClick = { vm.exportKhataPdf(dateFilter.label, filteredEntries) { f, m -> ShareHelper.shareFile(context, f, m, "Khata PDF") } },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", fontSize = 11.5.sp)
                            }
                            OutlinedButton(
                                onClick = { vm.exportKhataCsv(filteredEntries) { f, m -> ShareHelper.shareFile(context, f, m, "Khata Excel CSV") } },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Excel CSV", fontSize = 11.5.sp)
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search customer or service…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (filteredEntries.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GLColors.Border)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("No entries for ${dateFilter.label}.", fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
                                    Text("Tap '+' to log income/expense or use 1-Tap chips on Home.", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else {
                        items(filteredEntries, key = { it.id }) { e ->
                            LedgerRowCard(entry = e, onDelete = { vm.deleteLedgerEntry(e) })
                        }
                    }
                }

                KhataTab.CUSTOMERS -> {
                    if (customers.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GLColors.Border)
                            ) {
                                Text("Customer accounts appear automatically as you add entries or bond dues.", modifier = Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        items(customers, key = { it.customerName + it.phone }) { cust ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, if (cust.pendingBalance > 0) GLColors.Amber.copy(alpha = 0.5f) else GLColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.customerName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("${cust.entryCount} job(s) • Total: ${formatRupees(cust.totalBilled)} • Paid: ${formatRupees(cust.totalPaid)}", fontSize = 12.sp, color = GLColors.TextSecondary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (cust.pendingBalance > 0) "Due ${formatRupees(cust.pendingBalance)}" else "Settled",
                                            color = if (cust.pendingBalance > 0) GLColors.Amber else GLColors.Emerald,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        )
                                        if (cust.pendingBalance > 0) {
                                            TextButton(
                                                onClick = {
                                                    val msg = "Namaskar ${cust.customerName},\nTotal pending balance with *${settings.shopName}* is *${formatRupees(cust.pendingBalance)}*.\nKindly clear it at your convenience. Thank you!"
                                                    ShareHelper.sendWhatsAppToPhone(context, cust.phone, msg)
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(14.dp), tint = GLColors.WhatsApp)
                                                Spacer(Modifier.width(3.dp))
                                                Text("Send Statement", fontSize = 11.5.sp, color = GLColors.WhatsApp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                KhataTab.SETTINGS -> {
                    item {
                        SettingsEditorCard(settings = settings, onSave = { vm.updateSettings(it) })
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Quick Service Rate Chips", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showAddRate = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Add Rate")
                            }
                        }
                    }
                    items(rates, key = { it.id }) { rate ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, GLColors.Border)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rate.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(rate.tag, fontSize = 11.sp, color = GLColors.TextMuted)
                                }
                                Text(formatRupees(rate.defaultAmount), fontWeight = FontWeight.Bold, color = GLColors.Emerald, fontSize = 15.sp)
                                IconButton(onClick = { vm.deleteServiceRate(rate) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = GLColors.TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == KhataTab.REGISTER) {
            FloatingActionButton(
                onClick = { showAddEntry = true },
                containerColor = GLColors.Navy,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Entry")
            }
        }
    }

    if (showAddEntry) {
        AddManualLedgerDialog(
            rates = rates,
            onDismiss = { showAddEntry = false },
            onSave = { cust, phone, svc, cat, total, paid, mode, note ->
                vm.addManualLedgerEntry(cust, phone, svc, cat, total, paid, mode, note)
                showAddEntry = false
            }
        )
    }

    if (showAddRate) {
        AddServiceRateDialog(
            onDismiss = { showAddRate = false },
            onSave = { name, amt, tag ->
                vm.saveServiceRate(ServiceRateEntity(name = name, defaultAmount = amt, tag = tag))
                showAddRate = false
            }
        )
    }
}

@Composable
private fun SummaryCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp)
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 10.5.sp)
    }
}

@Composable
private fun LedgerRowCard(entry: LedgerEntryEntity, onDelete: () -> Unit) {
    val isExpense = entry.category == EntryCategory.EXPENSE.name
    val isPending = !isExpense && entry.balance > 0.01
    val badgeColor = when {
        isExpense -> GLColors.BrickRed
        isPending -> GLColors.Amber
        else -> GLColors.Emerald
    }
    val badgeBg = when {
        isExpense -> GLColors.BrickRedSoft
        isPending -> GLColors.AmberSoft
        else -> GLColors.EmeraldSoft
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GLColors.Border)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.serviceName, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.customerName} • ${formatDateTimeShort(entry.timestamp)}", fontSize = 11.5.sp, color = GLColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (entry.note.isNotBlank()) {
                    Text(entry.note, fontSize = 11.sp, color = GLColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isExpense) "-${formatRupees(entry.amountTotal)}" else formatRupees(entry.amountTotal),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = badgeColor
                )
                StatusBadge(
                    text = if (isPending) "DUE ${formatRupees(entry.balance)}" else entry.paymentMode,
                    bg = badgeBg,
                    fg = badgeColor
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = GLColors.TextMuted, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SettingsEditorCard(settings: BusinessSettings, onSave: (BusinessSettings) -> Unit) {
    var shopName by remember { mutableStateOf(settings.shopName) }
    var ownerName by remember { mutableStateOf(settings.ownerName) }
    var phone by remember { mutableStateOf(settings.shopPhone) }
    var reminderLang by remember { mutableStateOf(settings.reminderLanguage) }
    var bondMargin by remember { mutableStateOf(settings.bondTopMarginInches) }
    var eodEnabled by remember { mutableStateOf(settings.eodReminderEnabled) }

    LaunchedEffect(settings) {
        shopName = settings.shopName
        ownerName = settings.ownerName
        phone = settings.shopPhone
        reminderLang = settings.reminderLanguage
        bondMargin = settings.bondTopMarginInches
        eodEnabled = settings.eodReminderEnabled
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GLColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Business Profile & Preferences", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = GLColors.Navy)
            OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Shop / Office Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner / Notary Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Office Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("WhatsApp Reminder Language", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = reminderLang == DocLanguage.MARATHI, onClick = { reminderLang = DocLanguage.MARATHI }, label = { Text("मराठी (Marathi)") })
                FilterChip(selected = reminderLang == DocLanguage.ENGLISH, onClick = { reminderLang = DocLanguage.ENGLISH }, label = { Text("English") })
            }

            Text("Default Bond Stamp Top Margin: ${"%.1f".format(bondMargin)} in", fontSize = 12.5.sp, color = GLColors.Navy)
            Slider(value = bondMargin, onValueChange = { bondMargin = it }, valueRange = 1.5f..4.2f)

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("7:00 PM Daily Pending Dues Alert", fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = eodEnabled, onCheckedChange = { eodEnabled = it })
            }

            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            shopName = shopName.ifBlank { "GL 2027 Bond & Notary Multiservice" },
                            ownerName = ownerName,
                            shopPhone = phone,
                            reminderLanguage = reminderLang,
                            bondTopMarginInches = bondMargin,
                            eodReminderEnabled = eodEnabled
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Preferences")
            }
        }
    }
}

@Composable
private fun AddManualLedgerDialog(
    rates: List<ServiceRateEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, EntryCategory, Double, Double, PaymentMode, String) -> Unit
) {
    var category by remember { mutableStateOf(EntryCategory.INCOME) }
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var service by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Register Entry", fontWeight = FontWeight.Bold, color = GLColors.Navy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == EntryCategory.INCOME, onClick = { category = EntryCategory.INCOME }, label = { Text("Income (+)") })
                    FilterChip(selected = category == EntryCategory.EXPENSE, onClick = { category = EntryCategory.EXPENSE }, label = { Text("Expense (-)") })
                }
                if (category == EntryCategory.INCOME && rates.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        rates.take(6).forEach { r ->
                            FilterChip(
                                selected = service == r.name,
                                onClick = {
                                    service = r.name
                                    amountText = r.defaultAmount.toInt().toString()
                                },
                                label = { Text("${r.name} ₹${r.defaultAmount.toInt()}", fontSize = 11.sp) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text(if (category == EntryCategory.EXPENSE) "Expense Reason" else "Service / Bond Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amountText, onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (category == EntryCategory.INCOME) {
                    OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.PENDING).forEach { pm ->
                            FilterChip(selected = mode == pm, onClick = { mode = pm }, label = { Text(pm.name, fontSize = 11.5.sp) })
                        }
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        val paid = if (mode == PaymentMode.PENDING) 0.0 else amt
                        onSave(customer, phone, service, category, amt, paid, mode, note)
                    }
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0,
                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddServiceRateDialog(onDismiss: () -> Unit, onSave: (String, Double, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("SERVICE") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Quick Rate Chip", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name") }, singleLine = true)
                OutlinedTextField(value = amt, onValueChange = { amt = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Default Fee (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("PRINT", "BOND", "NOTARY", "WORD", "OCR", "SERVICE").forEach { t ->
                        FilterChip(selected = tag == t, onClick = { tag = t }, label = { Text(t, fontSize = 11.sp) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = amt.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank() && a > 0) onSave(name.trim(), a, tag)
                },
                enabled = name.isNotBlank() && (amt.toDoubleOrNull() ?: 0.0) > 0
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
