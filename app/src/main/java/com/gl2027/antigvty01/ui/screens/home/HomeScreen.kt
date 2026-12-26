package com.gl2027.antigvty01.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.PaymentMode
import com.gl2027.antigvty01.engine.share.ShareHelper
import com.gl2027.antigvty01.ui.components.AddBondDueDialog
import com.gl2027.antigvty01.ui.components.BondDueCard
import com.gl2027.antigvty01.ui.components.CollectPaymentDialog
import com.gl2027.antigvty01.ui.components.formatDateHeader
import com.gl2027.antigvty01.ui.components.formatRupees
import com.gl2027.antigvty01.ui.navigation.AppRoute
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.DocToolMode
import com.gl2027.antigvty01.viewmodel.MainViewModel

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onNavigate: (AppRoute) -> Unit
) {
    val context = LocalContext.current
    val stats by vm.todayStats.collectAsStateWithLifecycle()
    val pendingDues by vm.pendingDues.collectAsStateWithLifecycle()
    val rates by vm.serviceRates.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val customers by vm.customerSummaries.collectAsStateWithLifecycle()

    var quickPayMode by remember { mutableStateOf(PaymentMode.CASH) }
    var showAddDue by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<Pair<BondDueEntity, Boolean>?>(null) }

    val totalPendingAmount = remember(pendingDues) { pendingDues.sumOf { it.balance } }
    val overdueCount = remember(pendingDues) { pendingDues.count { it.isOverdue } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GLColors.Background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Navy Branded Hero Counter Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(GLColors.NavyDark, GLColors.Navy, GLColors.NavyLight))
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(GLColors.Emerald),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GL 2027 Antigvty0.1",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = formatDateHeader(),
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.5.sp
                            )
                        }
                        Surface(
                            color = if (overdueCount > 0) GLColors.BrickRed else GLColors.Amber,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.clickable { onNavigate(AppRoute.DUES) }
                        ) {
                            Text(
                                text = "${pendingDues.size} Dues",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Today's Galla strip
                    Surface(
                        color = Color.White.copy(alpha = 0.11f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            HeroMetric("Collected Today", formatRupees(stats.totalCollected), Color(0xFF6EE7B7))
                            HeroMetric("Cash / UPI", "${stats.cashCollected.toInt()} / ${stats.upiCollected.toInt()}", Color.White)
                            HeroMetric("Bond Pending", formatRupees(totalPendingAmount), Color(0xFFFCD34D))
                        }
                    }
                }
            }
        }

        // 2x2 Quick Tools Grid
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Office Tools", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTile(
                        title = "PDF/Img → Word",
                        subtitle = "Editable .docx & Blank Template",
                        icon = Icons.Rounded.Description,
                        accent = GLColors.Navy,
                        softBg = Color(0xFFE6EEF6),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.setDocMode(DocToolMode.WORD_CONVERTER)
                            onNavigate(AppRoute.DOCS)
                        }
                    )
                    ActionTile(
                        title = "Only OCR",
                        subtitle = "English & मराठी Text",
                        icon = Icons.Rounded.DocumentScanner,
                        accent = GLColors.BlueAccent,
                        softBg = GLColors.BlueSoft,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            vm.setDocMode(DocToolMode.OCR_ONLY)
                            onNavigate(AppRoute.DOCS)
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ActionTile(
                        title = "Print Studio",
                        subtitle = "Crop • Enhance • Arrange A4",
                        icon = Icons.Rounded.Print,
                        accent = GLColors.Emerald,
                        softBg = GLColors.EmeraldSoft,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppRoute.PRINT) }
                    )
                    ActionTile(
                        title = "+ Bond Due",
                        subtitle = "Quick Payment Reminder",
                        icon = Icons.Rounded.AddAlert,
                        accent = GLColors.Amber,
                        softBg = GLColors.AmberSoft,
                        modifier = Modifier.weight(1f),
                        onClick = { showAddDue = true }
                    )
                }
            }
        }

        // 1-Tap Quick Khata Entry Bar
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = GLColors.Amber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("1-Tap Khata Entry", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilterChip(
                        selected = quickPayMode == PaymentMode.CASH,
                        onClick = { quickPayMode = PaymentMode.CASH },
                        label = { Text("CASH", fontSize = 11.sp) }
                    )
                    Spacer(Modifier.width(6.dp))
                    FilterChip(
                        selected = quickPayMode == PaymentMode.UPI,
                        onClick = { quickPayMode = PaymentMode.UPI },
                        label = { Text("UPI", fontSize = 11.sp) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rates.forEach { rate ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, GLColors.Border),
                            modifier = Modifier.clickable {
                                vm.quickAddServiceSale(rate, mode = quickPayMode)
                            }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(rate.name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = GLColors.TextPrimary)
                                Text("+${formatRupees(rate.defaultAmount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GLColors.Emerald)
                            }
                        }
                    }
                }
            }
        }

        // Pending Bond Reminders
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pending Bond Payments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { onNavigate(AppRoute.DUES) }) {
                    Text("View All (${pendingDues.size})", color = GLColors.Navy, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (pendingDues.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, GLColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("All clear! No pending bond dues.", fontWeight = FontWeight.SemiBold, color = GLColors.Emerald)
                        Spacer(Modifier.height(4.dp))
                        Text("Tap '+ Bond Due' whenever a customer takes a bond and will pay later.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else {
            items(pendingDues.take(4), key = { it.id }) { due ->
                BondDueCard(
                    due = due,
                    onMarkPaid = { payTarget = it to false },
                    onPartialPay = { payTarget = it to true },
                    onWhatsAppRemind = { ShareHelper.sendWhatsAppDueReminder(context, it, settings.shopName, settings.reminderLanguage) },
                    onCall = { ShareHelper.dialPhone(context, it) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    if (showAddDue) {
        AddBondDueDialog(
            knownCustomerNames = customers.map { it.customerName },
            onDismiss = { showAddDue = false },
            onSave = { name, phone, type, amt, dueAt, note, rem ->
                vm.addBondDue(name, phone, type, amt, dueAt, note, rem)
                showAddDue = false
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

@Composable
private fun HeroMetric(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
    }
}

@Composable
private fun ActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    softBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GLColors.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(softBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = GLColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = GLColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
