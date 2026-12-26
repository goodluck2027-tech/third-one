package com.gl2027.antigvty01.ui.screens.dues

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.engine.share.ShareHelper
import com.gl2027.antigvty01.ui.components.AddBondDueDialog
import com.gl2027.antigvty01.ui.components.BondDueCard
import com.gl2027.antigvty01.ui.components.CollectPaymentDialog
import com.gl2027.antigvty01.ui.components.formatRupees
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.MainViewModel

private enum class DueFilter(val label: String) {
    PENDING("Pending"),
    OVERDUE("Overdue"),
    PAID("Paid"),
    ALL("All")
}

@Composable
fun BondDuesScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val allDues by vm.allDues.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val customers by vm.customerSummaries.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(DueFilter.PENDING) }
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<Pair<BondDueEntity, Boolean>?>(null) }

    val pendingList = remember(allDues) { allDues.filter { !it.isPaid } }
    val overdueCount = remember(pendingList) { pendingList.count { it.isOverdue } }
    val totalPending = remember(pendingList) { pendingList.sumOf { it.balance } }

    val filtered = remember(allDues, filter, search) {
        allDues.filter { due ->
            val matchFilter = when (filter) {
                DueFilter.PENDING -> !due.isPaid
                DueFilter.OVERDUE -> due.isOverdue
                DueFilter.PAID -> due.isPaid
                DueFilter.ALL -> true
            }
            val matchSearch = search.isBlank() ||
                due.customerName.contains(search, true) ||
                due.bondType.contains(search, true) ||
                due.phone.contains(search) ||
                due.note.contains(search, true)
            matchFilter && matchSearch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GLColors.Background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column {
                    Text("Bond Dues & Reminders", style = MaterialTheme.typography.headlineSmall, color = GLColors.Navy)
                    Text("Temporary bond payments to collect in few hours or end of day", style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Summary Banner
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = if (overdueCount > 0) GLColors.BrickRed else GLColors.Amber)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Pending to Collect", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp)
                            Text(formatRupees(totalPending), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                            Text("${pendingList.size} customer(s) • $overdueCount overdue", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                        }
                        if (pendingList.isNotEmpty()) {
                            Button(
                                onClick = {
                                    val summary = buildString {
                                        append("*${settings.shopName} — Pending Bond Dues*\n\n")
                                        pendingList.forEachIndexed { idx, d ->
                                            append("${idx + 1}. ${d.customerName} — ${d.bondType}: *${formatRupees(d.balance)}*\n")
                                        }
                                        append("\n*Total Pending: ${formatRupees(totalPending)}*")
                                    }
                                    ShareHelper.shareText(context, summary, "Share Dues List", preferWhatsApp = true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = GLColors.Navy),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = GLColors.WhatsApp)
                                Spacer(Modifier.width(5.dp))
                                Text("Share List", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Search + Filter
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, bond type, phone…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    DueFilter.entries.forEach { df ->
                        val count = when (df) {
                            DueFilter.PENDING -> pendingList.size
                            DueFilter.OVERDUE -> overdueCount
                            DueFilter.PAID -> allDues.count { it.isPaid }
                            DueFilter.ALL -> allDues.size
                        }
                        FilterChip(
                            selected = filter == df,
                            onClick = { filter = df },
                            label = { Text("${df.label} ($count)", fontSize = 12.sp) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GLColors.Border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No reminders found here.", fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Text("Tap '+ New Bond Due' below to add one quickly.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { due ->
                    BondDueCard(
                        due = due,
                        onMarkPaid = { payTarget = it to false },
                        onPartialPay = { payTarget = it to true },
                        onWhatsAppRemind = { ShareHelper.sendWhatsAppDueReminder(context, it, settings.shopName, settings.reminderLanguage) },
                        onCall = { ShareHelper.dialPhone(context, it) },
                        onDelete = { vm.deleteBondDue(it) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            containerColor = GLColors.Navy,
            contentColor = Color.White,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("New Bond Due") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showAdd) {
        AddBondDueDialog(
            knownCustomerNames = customers.map { it.customerName },
            onDismiss = { showAdd = false },
            onSave = { name, phone, type, amt, dueAt, note, rem ->
                vm.addBondDue(name, phone, type, amt, dueAt, note, rem)
                showAdd = false
            }
        )
    }

    payTarget?.let { (due, partialOnly) ->
        CollectPaymentDialog(
            due = due,
            isPartialOnly = partialOnly,
            onDismiss = { payTarget = null },
            onConfirm = { amt, mode ->
                vm.recordDuePayment(due, amt, mode)
                payTarget = null
            }
        )
    }
}
