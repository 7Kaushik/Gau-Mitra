package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.BreakdownProgressCard
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.KpiStatCard
import com.example.ui.components.PaginationBar
import com.example.ui.components.SingleBarChartCard
import com.example.ui.viewmodel.FarmSnapshotBundle
import com.example.ui.viewmodel.NamedValuePoint
import com.example.util.DateUtils
import com.example.util.ExportAndPrintUtils

enum class ReportType(val title: String) {
    MILK_PRODUCTION("Milk Production"),
    INDIVIDUAL_COW("Individual Cow Production"),
    VACCINATION_HISTORY("Vaccination History"),
    HEALTH_HISTORY("Health History"),
    BREEDING_HISTORY("Breeding History"),
    CALVING_HISTORY("Calving History"),
    FEED_COSTS("Feed Costs"),
    FARM_EXPENSES("Farm Expenses")
}

private data class GeneratedReportData(
    val summaryCards: List<Pair<String, String>>,
    val summaryLines: List<String>,
    val chartTitle: String?,
    val chartPoints: List<NamedValuePoint>,
    val chartIsCurrency: Boolean,
    val breakdownTitle: String?,
    val breakdownItems: List<Pair<String, Double>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

@Composable
fun ReportsScreen(
    bundle: FarmSnapshotBundle,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val today = DateUtils.todayIso()

    var selectedType by remember { mutableStateOf(ReportType.MILK_PRODUCTION) }
    var presetRange by remember { mutableIntStateOf(1) } // 0=7d, 1=30d, 2=Year, 3=All, 4=Custom
    var customFrom by remember { mutableStateOf(DateUtils.addDaysIso(today, -29)) }
    var customTo by remember { mutableStateOf(today) }
    var selectedCowId by remember { mutableStateOf(bundle.cows.firstOrNull()?.id ?: "") }
    var currentPage by remember { mutableIntStateOf(0) }

    val (fromDate, toDate) = remember(presetRange, customFrom, customTo, today) {
        when (presetRange) {
            0 -> DateUtils.addDaysIso(today, -6) to today
            1 -> DateUtils.addDaysIso(today, -29) to today
            2 -> "${DateUtils.currentYearPrefix()}-01-01" to today
            3 -> "0000-01-01" to "9999-12-31"
            else -> {
                val f = customFrom.trim().ifBlank { "0000-01-01" }
                val t = customTo.trim().ifBlank { "9999-12-31" }
                if (f <= t) f to t else t to f
            }
        }
    }

    val rangeLabel = remember(presetRange, fromDate, toDate) {
        when (presetRange) {
            0 -> "Last 7 Days"
            1 -> "Last 30 Days"
            2 -> "Year ${DateUtils.currentYearPrefix()}"
            3 -> "All Time"
            else -> "$fromDate to $toDate"
        }
    }

    val reportData = remember(bundle, selectedType, fromDate, toDate, selectedCowId) {
        buildReportData(bundle, selectedType, fromDate, toDate, selectedCowId)
    }

    val pageSize = 15
    val pageRows = reportData.rows.drop(currentPage * pageSize).take(pageSize)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Report Type Selector
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Farm Reports & Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    GauMitraDropdown(
                        label = "Report Type",
                        selectedValue = selectedType.name,
                        options = ReportType.entries.map { it.name },
                        onSelected = { name ->
                            selectedType = ReportType.valueOf(name)
                            currentPage = 0
                        },
                        optionLabel = { name -> ReportType.valueOf(name).title }
                    )

                    if (selectedType == ReportType.INDIVIDUAL_COW && bundle.cows.isNotEmpty()) {
                        val effectiveId = if (bundle.cows.any { it.id == selectedCowId }) selectedCowId else bundle.cows.first().id
                        GauMitraDropdown(
                            label = "Select Cow",
                            selectedValue = effectiveId,
                            options = bundle.cows.map { it.id },
                            onSelected = { selectedCowId = it; currentPage = 0 },
                            optionLabel = { id ->
                                bundle.cows.firstOrNull { it.id == id }?.let { "${it.cowCode} — ${it.name}" } ?: id
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("7 Days", "30 Days", "This Year", "All Time", "Custom").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = presetRange == idx,
                                onClick = { presetRange = idx; currentPage = 0 },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (presetRange == 4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateInputField(
                                label = "From",
                                value = customFrom,
                                onValueChange = { customFrom = it; currentPage = 0 },
                                modifier = Modifier.weight(1f)
                            )
                            DateInputField(
                                label = "To",
                                value = customTo,
                                onValueChange = { customTo = it; currentPage = 0 },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Action Export Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val csv = buildString {
                                    appendLine(reportData.headers.joinToString(",") { ExportAndPrintUtils.escapeCsv(it) })
                                    reportData.rows.forEach { row ->
                                        appendLine(row.joinToString(",") { ExportAndPrintUtils.escapeCsv(it) })
                                    }
                                }
                                val safeName = selectedType.title.replace(" ", "_")
                                ExportAndPrintUtils.shareCsv(context, "GauMitra_${safeName}_${DateUtils.todayIso()}.csv", csv)
                                    .onFailure { onShowMessage("CSV export failed: ${it.message}") }
                            },
                            enabled = reportData.rows.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("export_report_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ExportAndPrintUtils.printStructuredReport(
                                    context = context,
                                    farm = bundle.farm,
                                    reportTitle = selectedType.title,
                                    subtitle = rangeLabel,
                                    summaryLines = reportData.summaryLines,
                                    headers = reportData.headers,
                                    rows = reportData.rows
                                )
                            },
                            enabled = reportData.rows.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("print_report_pdf_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print / PDF")
                        }
                    }
                }
            }
        }

        // Summary KPI Cards
        if (reportData.summaryCards.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    reportData.summaryCards.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (title, value) ->
                                KpiStatCard(
                                    title = title,
                                    value = value,
                                    subtitle = rangeLabel,
                                    icon = Icons.Default.Assessment,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Chart
        if (reportData.chartTitle != null && reportData.chartPoints.isNotEmpty()) {
            item {
                SingleBarChartCard(
                    title = reportData.chartTitle,
                    subtitle = "$rangeLabel • Tap bars for exact values",
                    points = reportData.chartPoints,
                    unitSuffix = if (reportData.chartIsCurrency) "₹" else "L"
                )
            }
        }

        // Breakdown Card
        if (reportData.breakdownTitle != null && reportData.breakdownItems.isNotEmpty()) {
            item {
                BreakdownProgressCard(
                    title = reportData.breakdownTitle,
                    items = reportData.breakdownItems,
                    isCurrency = reportData.chartIsCurrency
                )
            }
        }

        // Preview Rows
        if (pageRows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Assessment,
                    title = "No matching records",
                    subtitle = "No ${selectedType.title.lowercase()} records fall within $rangeLabel."
                )
            }
        } else {
            item {
                Text(
                    text = "Report Records (${reportData.rows.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(pageRows) { row ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        reportData.headers.forEachIndexed { idx, header ->
                            val valStr = row.getOrNull(idx).orEmpty()
                            if (valStr.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = header,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = valStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                PaginationBar(
                    currentPage = currentPage,
                    totalItems = reportData.rows.size,
                    pageSize = pageSize,
                    onPageChange = { currentPage = it }
                )
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private fun buildReportData(
    bundle: FarmSnapshotBundle,
    type: ReportType,
    fromDate: String,
    toDate: String,
    selectedCowId: String
): GeneratedReportData {
    val leadDays = bundle.farm?.reminderLeadDays ?: listOf(7, 3, 1)

    return when (type) {
        ReportType.MILK_PRODUCTION -> {
            val filtered = bundle.milkRecords.filter { it.recordDate in fromDate..toDate }
            val total = filtered.sumOf { it.totalLitres }
            val morning = filtered.sumOf { it.morningLitres }
            val evening = filtered.sumOf { it.eveningLitres }
            val byCow = filtered.groupBy { "${it.cowCode} ${it.cowName}" }
                .map { (k, v) -> k to v.sumOf { it.totalLitres } }
                .sortedByDescending { it.second }
            val chartPts = filtered.groupBy { it.recordDate }
                .toSortedMap()
                .entries
                .toList()
                .takeLast(8)
                .map { (d, list) -> NamedValuePoint(DateUtils.formatShortDay(d), list.sumOf { it.totalLitres }) }

            GeneratedReportData(
                summaryCards = listOf(
                    "Total Milk" to DateUtils.formatLitres(total),
                    "Morning / Evening" to "${DateUtils.formatLitres(morning)} / ${DateUtils.formatLitres(evening)}"
                ),
                summaryLines = listOf(
                    "Entries: ${filtered.size}",
                    "Total Production: ${DateUtils.formatLitres(total)} (Morning ${DateUtils.formatLitres(morning)}, Evening ${DateUtils.formatLitres(evening)})"
                ),
                chartTitle = "Daily Production Trend",
                chartPoints = chartPts,
                chartIsCurrency = false,
                breakdownTitle = "Production by Cow",
                breakdownItems = byCow.take(8),
                headers = listOf("Date", "Cow ID", "Cow Name", "Morning (L)", "Evening (L)", "Total (L)"),
                rows = filtered.map {
                    listOf(it.recordDate, it.cowCode, it.cowName, it.morningLitres.toString(), it.eveningLitres.toString(), it.totalLitres.toString())
                }
            )
        }

        ReportType.INDIVIDUAL_COW -> {
            val cow = bundle.cows.firstOrNull { it.id == selectedCowId } ?: bundle.cows.firstOrNull()
            val cowId = cow?.id.orEmpty()
            val filtered = bundle.milkRecords.filter { it.cowId == cowId && it.recordDate in fromDate..toDate }
            val total = filtered.sumOf { it.totalLitres }
            val avg = if (filtered.isEmpty()) 0.0 else total / filtered.size
            val chartPts = filtered.sortedBy { it.recordDate }.takeLast(10)
                .map { NamedValuePoint(DateUtils.formatShortDay(it.recordDate), it.totalLitres) }

            GeneratedReportData(
                summaryCards = listOf(
                    (cow?.let { "${it.cowCode} ${it.name}" } ?: "No Cow") to DateUtils.formatLitres(total),
                    "Daily Average" to DateUtils.formatLitres(avg)
                ),
                summaryLines = listOf(
                    "Cow: ${cow?.cowCode ?: "N/A"} ${cow?.name ?: ""}",
                    "Records: ${filtered.size} | Total: ${DateUtils.formatLitres(total)} | Avg/Day: ${DateUtils.formatLitres(avg)}"
                ),
                chartTitle = "${cow?.name ?: "Cow"} Yield History",
                chartPoints = chartPts,
                chartIsCurrency = false,
                breakdownTitle = null,
                breakdownItems = emptyList(),
                headers = listOf("Date", "Morning (L)", "Evening (L)", "Total (L)", "Notes"),
                rows = filtered.map {
                    listOf(it.recordDate, it.morningLitres.toString(), it.eveningLitres.toString(), it.totalLitres.toString(), it.notes ?: "")
                }
            )
        }

        ReportType.VACCINATION_HISTORY -> {
            val filtered = bundle.vaccinations.filter { it.dateAdministered in fromDate..toDate || it.nextDueDate in fromDate..toDate }
            val completedCount = filtered.count { it.completed }
            val overdueCount = filtered.count {
                DateUtils.classifyVaccination(it.nextDueDate, it.completed, leadDays) == com.example.data.model.VaccinationDueBucket.OVERDUE
            }
            val byCategory = filtered.groupBy { it.category }.map { (c, l) -> c to l.size.toDouble() }

            GeneratedReportData(
                summaryCards = listOf(
                    "Total Records" to filtered.size.toString(),
                    "Completed / Overdue" to "$completedCount / $overdueCount"
                ),
                summaryLines = listOf("Total Vaccinations: ${filtered.size} | Completed: $completedCount | Overdue: $overdueCount"),
                chartTitle = "Doses by Vaccine Category",
                chartPoints = byCategory.map { NamedValuePoint(it.first, it.second) },
                chartIsCurrency = false,
                breakdownTitle = null,
                breakdownItems = emptyList(),
                headers = listOf("Cow", "Vaccine", "Category", "Administered", "Next Due", "Status"),
                rows = filtered.map {
                    val status = DateUtils.classifyVaccination(it.nextDueDate, it.completed, leadDays).name.replace("_", " ")
                    listOf("${it.cowCode} ${it.cowName}", it.vaccineName, it.category, it.dateAdministered, it.nextDueDate, status)
                }
            )
        }

        ReportType.HEALTH_HISTORY -> {
            val filtered = bundle.healthRecords.filter { it.recordDate in fromDate..toDate }
            val ongoing = filtered.count { it.recoveryStatus != "Recovered" }
            val recovered = filtered.count { it.recoveryStatus == "Recovered" }
            GeneratedReportData(
                summaryCards = listOf(
                    "Health Logs" to filtered.size.toString(),
                    "Active / Recovered" to "$ongoing / $recovered"
                ),
                summaryLines = listOf("Total Health Entries: ${filtered.size} | Active Follow-ups: $ongoing | Recovered: $recovered"),
                chartTitle = null,
                chartPoints = emptyList(),
                chartIsCurrency = false,
                breakdownTitle = "By Recovery Status",
                breakdownItems = filtered.groupBy { it.recoveryStatus }.map { (k, v) -> k to v.size.toDouble() },
                headers = listOf("Date", "Cow", "Problem", "Treatment", "Vet", "Status"),
                rows = filtered.map {
                    listOf(it.recordDate, "${it.cowCode} ${it.cowName}", it.healthProblem, it.treatment ?: it.medicineName ?: "—", it.veterinarian ?: "—", it.recoveryStatus)
                }
            )
        }

        ReportType.BREEDING_HISTORY -> {
            val filtered = bundle.breedingRecords.filter {
                val d = it.inseminationDate ?: it.heatDetectionDate ?: ""
                d.isBlank() || d in fromDate..toDate
            }
            val positive = filtered.count { it.pregnancyResult == "Positive" }
            val pending = filtered.count { it.pregnancyResult == "Pending" }
            GeneratedReportData(
                summaryCards = listOf(
                    "Breeding Events" to filtered.size.toString(),
                    "Positive / Pending" to "$positive / $pending"
                ),
                summaryLines = listOf("Records: ${filtered.size} | Confirmed Pregnant: $positive | Pending Exam: $pending"),
                chartTitle = null,
                chartPoints = emptyList(),
                chartIsCurrency = false,
                breakdownTitle = null,
                breakdownItems = emptyList(),
                headers = listOf("Cow", "Insem Date", "Method", "Result", "Expected Calving"),
                rows = filtered.map {
                    listOf("${it.cowCode} ${it.cowName}", it.inseminationDate ?: "—", it.inseminationMethod, it.pregnancyResult, it.expectedCalvingDate ?: "—")
                }
            )
        }

        ReportType.CALVING_HISTORY -> {
            val filtered = bundle.calvingRecords.filter { it.calvingDate in fromDate..toDate }
            val females = filtered.count { it.calfGender == "Female" }
            val males = filtered.count { it.calfGender == "Male" }
            GeneratedReportData(
                summaryCards = listOf(
                    "Total Calvings" to filtered.size.toString(),
                    "Heifer / Bull Calves" to "$females / $males"
                ),
                summaryLines = listOf("Calvings: ${filtered.size} | Female Calves: $females | Male Calves: $males"),
                chartTitle = null,
                chartPoints = emptyList(),
                chartIsCurrency = false,
                breakdownTitle = null,
                breakdownItems = emptyList(),
                headers = listOf("Date", "Mother", "Calf ID & Name", "Gender", "Weight (kg)", "Condition"),
                rows = filtered.map {
                    listOf(it.calvingDate, "${it.motherCowCode} ${it.motherCowName}", "${it.calfCode} ${it.calfName}", it.calfGender, it.birthWeightKg.toString(), it.birthCondition)
                }
            )
        }

        ReportType.FEED_COSTS -> {
            val filtered = bundle.feedRecords.filter { it.feedingDate in fromDate..toDate }
            val totalCost = filtered.sumOf { it.costInr }
            val byCategory = filtered.groupBy { it.category }.map { (k, v) -> k to v.sumOf { it.costInr } }.sortedByDescending { it.second }
            GeneratedReportData(
                summaryCards = listOf(
                    "Total Feed Cost" to DateUtils.formatInr(totalCost),
                    "Feed Logs" to filtered.size.toString()
                ),
                summaryLines = listOf("Feed Entries: ${filtered.size} | Total Cost: ${DateUtils.formatInr(totalCost)}"),
                chartTitle = "Feed Cost by Category",
                chartPoints = byCategory.map { NamedValuePoint(it.first, it.second) },
                chartIsCurrency = true,
                breakdownTitle = "Feed Spend Share (INR)",
                breakdownItems = byCategory,
                headers = listOf("Date", "Feed", "Category", "Qty", "Target", "Cost (INR)"),
                rows = filtered.map {
                    listOf(it.feedingDate, it.feedName, it.category, "${it.quantity} ${it.unit}", it.cowCode ?: it.targetGroup, it.costInr.toString())
                }
            )
        }

        ReportType.FARM_EXPENSES -> {
            val filtered = bundle.expenses.filter { it.expenseDate in fromDate..toDate }
            val totalCost = filtered.sumOf { it.amountInr }
            val byCategory = filtered.groupBy { it.category }.map { (k, v) -> k to v.sumOf { it.amountInr } }.sortedByDescending { it.second }
            GeneratedReportData(
                summaryCards = listOf(
                    "Total Expenses" to DateUtils.formatInr(totalCost),
                    "Transactions" to filtered.size.toString()
                ),
                summaryLines = listOf("Transactions: ${filtered.size} | Total Farm Expenses: ${DateUtils.formatInr(totalCost)}"),
                chartTitle = "Expenses by Category (INR)",
                chartPoints = byCategory.map { NamedValuePoint(it.first, it.second) },
                chartIsCurrency = true,
                breakdownTitle = "Category Breakdown (INR)",
                breakdownItems = byCategory,
                headers = listOf("Date", "Category", "Description", "Payment", "Cow", "Amount (INR)"),
                rows = filtered.map {
                    listOf(it.expenseDate, it.category, it.description, it.paymentMethod, it.relatedCowCode ?: "Farm", it.amountInr.toString())
                }
            )
        }
    }
}
