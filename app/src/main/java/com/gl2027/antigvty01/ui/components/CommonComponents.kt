package com.gl2027.antigvty01.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.ui.theme.GLColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatRupees(amount: Double): String {
    return if (amount % 1.0 == 0.0) "₹${amount.toLong()}" else "₹${"%.2f".format(amount)}"
}

fun formatTimeShort(ms: Long): String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(ms))
fun formatDateTimeShort(ms: Long): String = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ms))
fun formatDateHeader(ms: Long = System.currentTimeMillis()): String = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(ms))

@Composable
fun StatusBadge(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun BondDueCard(
    due: BondDueEntity,
    onMarkPaid: (BondDueEntity) -> Unit,
    onPartialPay: (BondDueEntity) -> Unit,
    onWhatsAppRemind: (BondDueEntity) -> Unit,
    onCall: (String) -> Unit,
    onDelete: ((BondDueEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isPaid = due.isPaid
    val isOverdue = due.isOverdue
    val accentColor = when {
        isPaid -> GLColors.Emerald
        isOverdue -> GLColors.BrickRed
        else -> GLColors.Amber
    }
    val badgeBg = when {
        isPaid -> GLColors.EmeraldSoft
        isOverdue -> GLColors.BrickRedSoft
        else -> GLColors.AmberSoft
    }
    val statusLabel = when {
        isPaid -> "PAID (${due.paymentMode})"
        isOverdue -> "OVERDUE"
        due.amountPaid > 0 -> "PARTIAL"
        else -> "PENDING"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, if (isOverdue && !isPaid) GLColors.BrickRed.copy(alpha = 0.35f) else GLColors.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = due.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = due.bondType + if (due.note.isNotBlank()) " • ${due.note}" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRupees(if (isPaid) due.amountTotal else due.balance),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    StatusBadge(text = statusLabel, bg = badgeBg, fg = accentColor)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = GLColors.TextMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isPaid && due.paidAt != null) "Paid ${formatDateTimeShort(due.paidAt)}"
                    else "Due: ${formatDateTimeShort(due.dueAt)}",
                    fontSize = 12.sp,
                    color = if (isOverdue && !isPaid) GLColors.BrickRed else GLColors.TextMuted,
                    modifier = Modifier.weight(1f)
                )
                if (due.amountPaid > 0 && !isPaid) {
                    Text(
                        text = "Paid ${formatRupees(due.amountPaid)} of ${formatRupees(due.amountTotal)}",
                        fontSize = 11.5.sp,
                        color = GLColors.Emerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!isPaid) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onMarkPaid(due) },
                        colors = ButtonDefaults.buttonColors(containerColor = GLColors.Emerald),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Paid", fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = { onPartialPay(due) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text("Partial", fontSize = 12.5.sp)
                    }

                    Button(
                        onClick = { onWhatsAppRemind(due) },
                        colors = ButtonDefaults.buttonColors(containerColor = GLColors.WhatsApp),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remind", fontSize = 12.5.sp)
                    }

                    if (due.phone.isNotBlank()) {
                        IconButton(
                            onClick = { onCall(due.phone) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GLColors.BlueSoft)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = GLColors.BlueAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = { onDelete(due) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = GLColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else if (onDelete != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onDelete(due) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text("Remove", color = GLColors.TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddBondDueDialog(
    knownCustomerNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, bondType: String, amount: Double, dueAtMs: Long, note: String, reminder: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var bondType by remember { mutableStateOf("₹100 Bond") }
    var amountText by remember { mutableStateOf("150") }
    var note by remember { mutableStateOf("") }
    var selectedHoursOption by remember { mutableIntStateOf(2) } // 1,2,4,0=EOD,24=Tomorrow
    var reminderEnabled by remember { mutableStateOf(true) }

    val bondPresets = listOf(
        "₹100 Bond" to "150",
        "₹500 Bond" to "580",
        "₹1000 Bond" to "1120",
        "Affidavit" to "200",
        "Notary" to "100",
        "Agreement" to "300",
        "Stamp Paper" to ""
    )

    val matchingNames = remember(name, knownCustomerNames) {
        if (name.length < 2) emptyList()
        else knownCustomerNames.filter { it.contains(name, ignoreCase = true) && !it.equals(name, ignoreCase = true) }.take(3)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Bond Due Reminder", fontWeight = FontWeight.Bold, color = GLColors.Navy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (matchingNames.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        matchingNames.forEach { s ->
                            Surface(
                                color = GLColors.BlueSoft,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.clickable { name = s }
                            ) {
                                Text(s, fontSize = 12.sp, color = GLColors.BlueAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("WhatsApp Mobile (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Bond / Service:", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bondPresets.forEach { (label, defaultAmt) ->
                        FilterChip(
                            selected = bondType == label,
                            onClick = {
                                bondType = label
                                if (defaultAmt.isNotEmpty()) amountText = defaultAmt
                            },
                            label = { Text(label, fontSize = 11.5.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Pending Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Remind After:", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(1 to "1 Hr", 2 to "2 Hrs", 4 to "4 Hrs", 0 to "Evening", 24 to "Tomorrow").forEach { (hrs, lbl) ->
                        FilterChip(
                            selected = selectedHoursOption == hrs,
                            onClick = { selectedHoursOption = hrs },
                            label = { Text(lbl, fontSize = 11.5.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Serial No / Detail)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Phone Alert Notification", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank() && amt > 0) {
                        val dueAtMs = when (selectedHoursOption) {
                            0 -> Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, 19)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                if (timeInMillis <= System.currentTimeMillis()) {
                                    add(Calendar.HOUR_OF_DAY, 2)
                                }
                            }.timeInMillis
                            else -> System.currentTimeMillis() + selectedHoursOption * 60L * 60L * 1000L
                        }
                        onSave(name, phone, bondType, amt, dueAtMs, note, reminderEnabled)
                    }
                },
                enabled = name.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0,
                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Navy)
            ) {
                Text("Save Reminder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CollectPaymentDialog(
    due: BondDueEntity,
    isPartialOnly: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, mode: PaymentMode) -> Unit
) {
    var amountText by remember { mutableStateOf(if (isPartialOnly) "" else due.balance.toInt().toString()) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isPartialOnly) "Partial Payment" else "Receive Payment",
                fontWeight = FontWeight.Bold,
                color = GLColors.Navy
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${due.customerName} • ${due.bondType}\nPending: ${formatRupees(due.balance)}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount Received (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.ONLINE).forEach { pm ->
                        FilterChip(
                            selected = mode == pm,
                            onClick = { mode = pm },
                            label = { Text(pm.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onConfirm(amt.coerceAtMost(due.balance), mode)
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0,
                colors = ButtonDefaults.buttonColors(containerColor = GLColors.Emerald)
            ) {
                Text("Confirm Paid")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
