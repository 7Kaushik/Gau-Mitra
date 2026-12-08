package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.BreakdownProgressCard
import com.example.ui.components.DualSeriesMilkChartCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SidebarModule
import com.example.ui.components.SingleBarChartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.FarmSnapshotBundle
import com.example.util.DateUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    bundle: FarmSnapshotBundle,
    onNavigateModule: (SidebarModule) -> Unit,
    onOpenCowDetail: (String) -> Unit,
    onQuickAddCow: () -> Unit,
    onQuickLogMilk: () -> Unit,
    onQuickAddExpense: () -> Unit
) {
    val dash = bundle.dashboard
    val extras = GauMitraThemeExtras.colors
    var chartTab by remember { mutableIntStateOf(0) } // 0 = Daily, 1 = Weekly, 2 = Monthly

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Greeting Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_farm_hero),
                        contentDescription = "Farm overview banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = bundle.farm?.name ?: "Gau Mitra Farm",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Welcome, ${bundle.farm?.farmerName ?: "Farmer"} • ${DateUtils.formatDisplay(DateUtils.todayIso())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "${dash.totalCows} Cows Registered",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "Today: ${DateUtils.formatLitres(dash.todayMilkTotal)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Buttons
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onQuickAddCow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("quick_add_cow")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Cow")
                }
                Button(
                    onClick = onQuickLogMilk,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("quick_log_milk")
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record Milk")
                }
                OutlinedButton(
                    onClick = { onNavigateModule(SidebarModule.QR_SCANNER) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("quick_scan_qr")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan QR")
                }
                OutlinedButton(
                    onClick = onQuickAddExpense,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("quick_add_expense")
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Expense")
                }
            }
        }

        // KPI Grid (All 10 requested metrics calculated from Firestore)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiStatCard(
                        title = "Total Cows",
                        value = dash.totalCows.toString(),
                        subtitle = "${dash.healthyCows} healthy • ${dash.attentionCows} attention",
                        icon = Icons.Default.Pets,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.COWS) }
                    )
                    KpiStatCard(
                        title = "Today's Milk",
                        value = DateUtils.formatLitres(dash.todayMilkTotal),
                        subtitle = "M: ${DateUtils.formatLitres(dash.todayMorningMilk)} • E: ${DateUtils.formatLitres(dash.todayEveningMilk)}",
                        icon = Icons.Default.WaterDrop,
                        accentColor = extras.info,
                        accentContainer = extras.infoContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.MILK) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiStatCard(
                        title = "Morning / Evening",
                        value = "${dash.todayMorningMilk} / ${dash.todayEveningMilk} L",
                        subtitle = "Monthly: ${DateUtils.formatLitres(dash.monthlyMilkTotal)}",
                        icon = Icons.Default.WbSunny,
                        accentColor = extras.morningSeries,
                        accentContainer = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.MILK) }
                    )
                    KpiStatCard(
                        title = "Month Expenses",
                        value = DateUtils.formatInr(dash.monthlyExpensesTotal),
                        subtitle = "Current month total",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.EXPENSES) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiStatCard(
                        title = "Upcoming Vaccines",
                        value = dash.upcomingVaccinationsCount.toString(),
                        subtitle = "${dash.dueTodayVaccinationsCount} due today",
                        icon = Icons.Default.Vaccines,
                        accentColor = extras.warning,
                        accentContainer = extras.warningContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.VACCINATION) }
                    )
                    KpiStatCard(
                        title = "Overdue Vaccines",
                        value = dash.overdueVaccinationsCount.toString(),
                        subtitle = if (dash.overdueVaccinationsCount > 0) "Action needed" else "All up to date",
                        icon = Icons.Default.WarningAmber,
                        accentColor = if (dash.overdueVaccinationsCount > 0) extras.critical else extras.healthy,
                        accentContainer = if (dash.overdueVaccinationsCount > 0) extras.criticalContainer else extras.healthyContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateModule(SidebarModule.VACCINATION) }
                    )
                }
            }
        }

        // Production Charts (Daily / Weekly / Monthly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = chartTab == 0,
                        onClick = { chartTab = 0 },
                        label = { Text("Daily (7d)") }
                    )
                    FilterChip(
                        selected = chartTab == 1,
                        onClick = { chartTab = 1 },
                        label = { Text("Weekly (4w)") }
                    )
                    FilterChip(
                        selected = chartTab == 2,
                        onClick = { chartTab = 2 },
                        label = { Text("Monthly (6m)") }
                    )
                }

                when (chartTab) {
                    0 -> DualSeriesMilkChartCard(
                        title = "Daily Milk Production",
                        subtitle = "Last 7 days • Morning vs Evening yield (tap a day)",
                        points = dash.dailyMilk7Days
                    )
                    1 -> SingleBarChartCard(
                        title = "Weekly Milk Production",
                        subtitle = "Last 4 weeks total yield",
                        points = dash.weeklyMilk4Weeks.map {
                            it.copy(value = it.value + it.secondaryValue)
                        }
                    )
                    else -> SingleBarChartCard(
                        title = "Monthly Milk Production",
                        subtitle = "Last 6 months total yield",
                        points = dash.monthlyMilk6Months
                    )
                }
            }
        }

        // Cow Health Summary
        item {
            BreakdownProgressCard(
                title = "Cow Health Summary (${dash.totalCows} total)",
                items = if (dash.totalCows == 0) emptyList() else listOf(
                    "Healthy" to dash.healthyCows.toDouble(),
                    "Attention Needed" to (dash.attentionCows - dash.underTreatmentCows - dash.recoveringCows).coerceAtLeast(0).toDouble(),
                    "Under Treatment" to dash.underTreatmentCows.toDouble(),
                    "Recovering" to dash.recoveringCows.toDouble()
                ).filter { it.second > 0.0 },
                isCurrency = false
            )
        }

        // Upcoming & Overdue Vaccination Reminders
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vaccination Reminders", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onNavigateModule(SidebarModule.VACCINATION) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val combined = (dash.overdueVaccinationItems + dash.upcomingVaccinationItems).take(5)
                    if (combined.isEmpty()) {
                        Text(
                            text = "No overdue or upcoming vaccinations within your reminder window.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        combined.forEach { vac ->
                            val isOverdue = dash.overdueVaccinationItems.any { it.id == vac.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenCowDetail(vac.cowId) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${vac.vaccineName} • ${vac.cowName} (${vac.cowCode})",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Due: ${DateUtils.formatDisplay(vac.nextDueDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (isOverdue) "Overdue" else "Upcoming",
                                    containerColor = if (isOverdue) extras.criticalContainer else extras.warningContainer,
                                    contentColor = if (isOverdue) extras.critical else extras.warning
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Activities
        item {
            if (dash.recentActivities.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Pets,
                    title = "Your farm ledger is ready",
                    subtitle = "Register your first cow or record today's milk yield to see live herd analytics and recent activity here.",
                    actionLabel = "Register First Cow",
                    onAction = onQuickAddCow
                )
            } else {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Recent Farm Activities", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        dash.recentActivities.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (item.category) {
                                            "Milk" -> Icons.Default.WaterDrop
                                            "Health" -> Icons.Default.Favorite
                                            "Expense" -> Icons.Default.AccountBalanceWallet
                                            else -> Icons.Default.Pets
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = DateUtils.formatShortDay(item.dateStr),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
