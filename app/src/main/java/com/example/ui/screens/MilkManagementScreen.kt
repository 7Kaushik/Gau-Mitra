package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.MilkRecord
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateInputField
import com.example.ui.components.DualSeriesMilkChartCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.PaginationBar
import com.example.ui.components.SingleBarChartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.DailyMilkSeriesPoint
import com.example.ui.viewmodel.NamedValuePoint
import com.example.util.DateUtils
import com.example.util.ExportAndPrintUtils

@Composable
fun MilkManagementScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    records: List<MilkRecord>,
    openAddDialogInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    onSaveRecord: (MilkRecord, Boolean, () -> Unit) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var rangeFilter by remember { mutableIntStateOf(1) } // 0=Today, 1=7d, 2=30d, 3=All
    var currentPage by remember { mutableIntStateOf(0) }
    var editingRecord by remember { mutableStateOf<MilkRecord?>(null) }
    var showForm by remember(openAddDialogInitially) {
        mutableStateOf(openAddDialogInitially).also {
            if (openAddDialogInitially) onConsumeInitialDialog()
        }
    }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val today = DateUtils.todayIso()
    val filteredRecords = remember(records, rangeFilter, today) {
        when (rangeFilter) {
            0 -> records.filter { it.recordDate == today }
            1 -> {
                val cutoff = DateUtils.addDaysIso(today, -6)
                records.filter { it.recordDate >= cutoff }
            }
            2 -> {
                val cutoff = DateUtils.addDaysIso(today, -29)
                records.filter { it.recordDate >= cutoff }
            }
            else -> records
        }
    }

    val totalMorning = filteredRecords.sumOf { it.morningLitres }
    val totalEvening = filteredRecords.sumOf { it.eveningLitres }
    val totalAll = filteredRecords.sumOf { it.totalLitres }

    val chartPoints = remember(records, today) {
        DateUtils.lastNDaysIso(7).map { d ->
            val dayRecs = records.filter { it.recordDate == d }
            DailyMilkSeriesPoint(
                dateIso = d,
                label = DateUtils.formatShortDay(d),
                morningLitres = dayRecs.sumOf { it.morningLitres },
                eveningLitres = dayRecs.sumOf { it.eveningLitres }
            )
        }
    }

    val cowWisePoints = remember(filteredRecords) {
        filteredRecords.groupBy { "${it.cowCode} ${it.cowName}" }
            .map { (label, list) -> NamedValuePoint(label.take(12), list.sumOf { it.totalLitres }) }
            .sortedByDescending { it.value }
            .take(6)
    }

    val pageSize = 15
    val pageItems = filteredRecords.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingRecord = null; showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_milk_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Record Milk")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Range & CSV Export Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Today", "7 Days", "30 Days", "All").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = rangeFilter == idx,
                                onClick = { rangeFilter = idx; currentPage = 0 },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = buildString {
                                appendLine("Date,Cow ID,Cow Name,Morning (L),Evening (L),Total (L),Notes")
                                filteredRecords.forEach {
                                    appendLine(
                                        listOf(
                                            it.recordDate,
                                            it.cowCode,
                                            ExportAndPrintUtils.escapeCsv(it.cowName),
                                            it.morningLitres.toString(),
                                            it.eveningLitres.toString(),
                                            it.totalLitres.toString(),
                                            ExportAndPrintUtils.escapeCsv(it.notes)
                                        ).joinToString(",")
                                    )
                                }
                            }
                            ExportAndPrintUtils.shareCsv(context, "GauMitra_Milk_${DateUtils.todayIso()}.csv", csv)
                                .onFailure { onShowMessage("Export failed: ${it.message}") }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CSV")
                    }
                }
            }

            // Summary Banner
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Yield", style = MaterialTheme.typography.labelMedium)
                            Text(DateUtils.formatLitres(totalAll), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Morning", style = MaterialTheme.typography.labelMedium)
                            Text(DateUtils.formatLitres(totalMorning), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("Evening", style = MaterialTheme.typography.labelMedium)
                            Text(DateUtils.formatLitres(totalEvening), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Charts
            item {
                DualSeriesMilkChartCard(
                    title = "Morning vs Evening Yield (7 Days)",
                    subtitle = "Tap any day bar for session totals",
                    points = chartPoints
                )
            }
            if (cowWisePoints.isNotEmpty()) {
                item {
                    SingleBarChartCard(
                        title = "Cow-Wise Milk Comparison",
                        subtitle = "Top yielding cows in selected range",
                        points = cowWisePoints
                    )
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.WaterDrop,
                        title = "No milk logs for this period",
                        subtitle = if (cows.isEmpty()) "Register a cow first before recording daily milk yields." else "Tap + to record morning and evening milk production.",
                        actionLabel = if (cows.isNotEmpty()) "Record Milk Now" else null,
                        onAction = if (cows.isNotEmpty()) {
                            { editingRecord = null; showForm = true }
                        } else null
                    )
                }
            } else {
                items(pageItems, key = { it.id }) { rec ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = rec.cowCode,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(rec.cowName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${DateUtils.formatDisplay(rec.recordDate)} • Total: ${DateUtils.formatLitres(rec.totalLitres)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Morning: ${rec.morningLitres} L  |  Evening: ${rec.eveningLitres} L",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                rec.notes?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { editingRecord = rec; showForm = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit milk log")
                            }
                            IconButton(onClick = { deleteId = rec.id }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete milk log", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item {
                    PaginationBar(
                        currentPage = currentPage,
                        totalItems = filteredRecords.size,
                        pageSize = pageSize,
                        onPageChange = { currentPage = it }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        MilkFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            existingRecords = records,
            initialRecord = editingRecord,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit ->
                onSaveRecord(rec, isEdit) { showForm = false }
            }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Milk Record?",
            message = "This removes the selected milk yield entry.",
            onConfirm = { onDeleteRecord(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun MilkFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    existingRecords: List<MilkRecord>,
    initialRecord: MilkRecord?,
    onDismiss: () -> Unit,
    onSave: (MilkRecord, Boolean) -> Unit
) {
    val isEdit = initialRecord != null
    var selectedCowId by remember { mutableStateOf(initialRecord?.cowId ?: cows.firstOrNull()?.id.orEmpty()) }
    var recordDate by remember { mutableStateOf(initialRecord?.recordDate ?: DateUtils.todayIso()) }
    var morningStr by remember { mutableStateOf(initialRecord?.morningLitres?.toString() ?: "") }
    var eveningStr by remember { mutableStateOf(initialRecord?.eveningLitres?.toString() ?: "") }
    var notes by remember { mutableStateOf(initialRecord?.notes ?: "") }
    var allowDuplicateOverride by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val selectedCow = cows.firstOrNull { it.id == selectedCowId }
    val morningVal = morningStr.toDoubleOrNull() ?: 0.0
    val eveningVal = eveningStr.toDoubleOrNull() ?: 0.0
    val totalVal = morningVal + eveningVal

    val duplicateRecord = remember(selectedCowId, recordDate, existingRecords, initialRecord) {
        existingRecords.firstOrNull {
            it.cowId == selectedCowId &&
                it.recordDate == recordDate.trim() &&
                it.id != initialRecord?.id
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Milk Record" else "Record Daily Milk") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (cows.isEmpty()) {
                    Text("Please register at least one cow first.", color = MaterialTheme.colorScheme.error)
                } else {
                    GauMitraDropdown(
                        label = "Select Cow",
                        selectedValue = selectedCowId,
                        options = cows.map { it.id },
                        onSelected = { selectedCowId = it; allowDuplicateOverride = false },
                        optionLabel = { id ->
                            val c = cows.firstOrNull { it.id == id }
                            if (c != null) "${c.cowCode} — ${c.name}" else id
                        }
                    )
                }
                DateInputField(
                    label = "Date",
                    value = recordDate,
                    onValueChange = { recordDate = it; allowDuplicateOverride = false }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = morningStr,
                        onValueChange = { morningStr = it; errorMsg = null },
                        label = { Text("Morning (L)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("milk_morning_input")
                    )
                    OutlinedTextField(
                        value = eveningStr,
                        onValueChange = { eveningStr = it; errorMsg = null },
                        label = { Text("Evening (L)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("milk_evening_input")
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Auto-Calculated Total: ${DateUtils.formatLitres(totalVal)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (duplicateRecord != null && !allowDuplicateOverride) {
                    val extras = GauMitraThemeExtras.colors
                    Surface(
                        color = extras.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = extras.warning, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Duplicate entry detected for ${duplicateRecord.cowCode} on $recordDate (${DateUtils.formatLitres(duplicateRecord.totalLitres)}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    onSave(
                                        duplicateRecord.copy(
                                            morningLitres = morningVal,
                                            eveningLitres = eveningVal,
                                            totalLitres = totalVal,
                                            notes = notes.trim().ifBlank { duplicateRecord.notes }
                                        ),
                                        true
                                    )
                                }) {
                                    Text("Update Existing")
                                }
                                TextButton(onClick = { allowDuplicateOverride = true }) {
                                    Text("Allow Separate")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = cows.isNotEmpty() && (duplicateRecord == null || allowDuplicateOverride),
                onClick = {
                    val cow = selectedCow
                    if (cow == null) {
                        errorMsg = "Select a cow."
                        return@Button
                    }
                    if (morningVal < 0 || eveningVal < 0 || totalVal <= 0) {
                        errorMsg = "Enter a valid morning or evening milk quantity."
                        return@Button
                    }
                    onSave(
                        MilkRecord(
                            id = initialRecord?.id ?: "",
                            userId = initialRecord?.userId?.ifBlank { userId } ?: userId,
                            farmId = initialRecord?.farmId?.ifBlank { farmId } ?: farmId,
                            cowId = cow.id,
                            cowCode = cow.cowCode,
                            cowName = cow.name,
                            recordDate = recordDate.trim(),
                            morningLitres = morningVal,
                            eveningLitres = eveningVal,
                            totalLitres = totalVal,
                            notes = notes.trim().ifBlank { null },
                            sampleData = initialRecord?.sampleData ?: false,
                            createdAt = initialRecord?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_milk_button")
            ) {
                Text(if (isEdit) "Update" else "Save Record")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
