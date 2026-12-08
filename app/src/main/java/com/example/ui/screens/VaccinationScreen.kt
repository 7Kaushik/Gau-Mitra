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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Vaccines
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.DairyConstants
import com.example.data.model.VaccinationDueBucket
import com.example.data.model.VaccinationRecord
import com.example.data.model.VaccineScheduleTemplate
import com.example.data.model.defaultVaccineSchedules
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.PaginationBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.util.DateUtils

@Composable
fun VaccinationScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    vaccinations: List<VaccinationRecord>,
    leadDays: List<Int>,
    scheduleTemplates: List<VaccineScheduleTemplate>,
    onSaveVaccination: (VaccinationRecord, Boolean, () -> Unit) -> Unit,
    onMarkCompleted: (String) -> Unit,
    onDeleteVaccination: (String) -> Unit
) {
    val extras = GauMitraThemeExtras.colors
    var filterIdx by remember { mutableIntStateOf(0) } // 0=All,1=Upcoming,2=Due Today,3=Overdue,4=Completed
    var currentPage by remember { mutableIntStateOf(0) }
    var editingVac by remember { mutableStateOf<VaccinationRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val classified = remember(vaccinations, leadDays) {
        vaccinations.map { it to DateUtils.classifyVaccination(it.nextDueDate, it.completed, leadDays) }
    }

    val filtered = remember(classified, filterIdx) {
        when (filterIdx) {
            1 -> classified.filter { it.second == VaccinationDueBucket.UPCOMING }
            2 -> classified.filter { it.second == VaccinationDueBucket.DUE_TODAY }
            3 -> classified.filter { it.second == VaccinationDueBucket.OVERDUE }
            4 -> classified.filter { it.second == VaccinationDueBucket.COMPLETED }
            else -> classified
        }
    }

    val pageSize = 15
    val pageItems = filtered.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingVac = null; showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_vaccination_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Vaccination")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val labels = listOf(
                        "All (${classified.size})",
                        "Upcoming (${classified.count { it.second == VaccinationDueBucket.UPCOMING }})",
                        "Due Today (${classified.count { it.second == VaccinationDueBucket.DUE_TODAY }})",
                        "Overdue (${classified.count { it.second == VaccinationDueBucket.OVERDUE }})",
                        "Completed (${classified.count { it.second == VaccinationDueBucket.COMPLETED }})"
                    )
                    labels.forEachIndexed { idx, text ->
                        FilterChip(
                            selected = filterIdx == idx,
                            onClick = { filterIdx = idx; currentPage = 0 },
                            label = { Text(text) }
                        )
                    }
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Vaccines,
                        title = "No vaccination records here",
                        subtitle = "Configure regional schedules in Settings and log vaccinations to receive upcoming, due today, and overdue reminders.",
                        actionLabel = if (cows.isNotEmpty()) "Add Vaccination" else null,
                        onAction = if (cows.isNotEmpty()) {
                            { editingVac = null; showForm = true }
                        } else null
                    )
                }
            } else {
                items(pageItems, key = { it.first.id }) { (vac, bucket) ->
                    val (pillBg, pillFg, pillText) = when (bucket) {
                        VaccinationDueBucket.OVERDUE -> Triple(extras.criticalContainer, extras.critical, "Overdue")
                        VaccinationDueBucket.DUE_TODAY -> Triple(extras.warningContainer, extras.warning, "Due Today")
                        VaccinationDueBucket.UPCOMING -> Triple(extras.infoContainer, extras.info, "Upcoming")
                        VaccinationDueBucket.COMPLETED -> Triple(extras.healthyContainer, extras.healthy, "Completed")
                        VaccinationDueBucket.SCHEDULED_LATER -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Scheduled")
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = vac.cowCode,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(vac.cowName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                StatusPill(text = pillText, containerColor = pillBg, contentColor = pillFg)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("${vac.vaccineName} (${vac.category})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Administered: ${DateUtils.formatDisplay(vac.dateAdministered)} • Next Due: ${DateUtils.formatDisplay(vac.nextDueDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            vac.veterinarian?.takeIf { it.isNotBlank() }?.let { vet ->
                                Text("Vet: $vet ${vac.batchNumber?.let { "• Batch: $it" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                            }
                            vac.notes?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!vac.completed) {
                                    OutlinedButton(
                                        onClick = { onMarkCompleted(vac.id) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Mark Completed")
                                    }
                                } else {
                                    Text(
                                        "Completed ${DateUtils.formatDisplay(vac.completedDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.healthy
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingVac = vac; showForm = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit vaccination")
                                    }
                                    IconButton(onClick = { deleteId = vac.id }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete vaccination", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    PaginationBar(
                        currentPage = currentPage,
                        totalItems = filtered.size,
                        pageSize = pageSize,
                        onPageChange = { currentPage = it }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        VaccinationFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            templates = scheduleTemplates.ifEmpty { defaultVaccineSchedules() },
            initial = editingVac,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit ->
                onSaveVaccination(rec, isEdit) { showForm = false }
            }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Vaccination Record?",
            message = "This removes the selected vaccination entry.",
            onConfirm = { onDeleteVaccination(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun VaccinationFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    templates: List<VaccineScheduleTemplate>,
    initial: VaccinationRecord?,
    onDismiss: () -> Unit,
    onSave: (VaccinationRecord, Boolean) -> Unit
) {
    val isEdit = initial != null
    var selectedCowId by remember { mutableStateOf(initial?.cowId ?: cows.firstOrNull()?.id.orEmpty()) }
    var vaccineName by remember { mutableStateOf(initial?.vaccineName ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "FMD") }
    var dateAdministered by remember { mutableStateOf(initial?.dateAdministered ?: DateUtils.todayIso()) }
    var nextDueDate by remember { mutableStateOf(initial?.nextDueDate ?: DateUtils.addDaysIso(DateUtils.todayIso(), 180)) }
    var vet by remember { mutableStateOf(initial?.veterinarian ?: "") }
    var batch by remember { mutableStateOf(initial?.batchNumber ?: "") }
    var attachmentLabel by remember { mutableStateOf(initial?.attachmentLabel ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Vaccination" else "Add Vaccination") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (cows.isNotEmpty()) {
                    GauMitraDropdown(
                        label = "Select Cow",
                        selectedValue = selectedCowId,
                        options = cows.map { it.id },
                        onSelected = { selectedCowId = it },
                        optionLabel = { id ->
                            val c = cows.firstOrNull { it.id == id }
                            if (c != null) "${c.cowCode} — ${c.name}" else id
                        }
                    )
                }
                if (!isEdit && templates.isNotEmpty()) {
                    GauMitraDropdown(
                        label = "Quick Template (Optional)",
                        selectedValue = vaccineName.ifBlank { "Select schedule preset" },
                        options = templates.map { it.name },
                        onSelected = { chosen ->
                            val tpl = templates.firstOrNull { it.name == chosen }
                            if (tpl != null) {
                                vaccineName = tpl.name
                                category = tpl.category
                                nextDueDate = DateUtils.addDaysIso(dateAdministered, tpl.intervalDays)
                            }
                        }
                    )
                }
                OutlinedTextField(
                    value = vaccineName,
                    onValueChange = { vaccineName = it; errorMsg = null },
                    label = { Text("Vaccine Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("vaccine_name_input")
                )
                GauMitraDropdown(
                    label = "Category",
                    selectedValue = category,
                    options = DairyConstants.VACCINE_CATEGORIES,
                    onSelected = { category = it }
                )
                DateInputField("Date Administered", dateAdministered, { dateAdministered = it })
                DateInputField("Next Due Date", nextDueDate, { nextDueDate = it })
                OutlinedTextField(
                    value = vet,
                    onValueChange = { vet = it },
                    label = { Text("Veterinarian Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = batch,
                    onValueChange = { batch = it },
                    label = { Text("Batch Number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = attachmentLabel,
                    onValueChange = { attachmentLabel = it },
                    label = { Text("Certificate / Slip Reference") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                enabled = cows.isNotEmpty(),
                onClick = {
                    val cow = cows.firstOrNull { it.id == selectedCowId }
                    if (cow == null || vaccineName.isBlank()) {
                        errorMsg = "Select a cow and enter vaccine name."
                        return@Button
                    }
                    onSave(
                        VaccinationRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            cowId = cow.id,
                            cowCode = cow.cowCode,
                            cowName = cow.name,
                            vaccineName = vaccineName.trim(),
                            category = category,
                            dateAdministered = dateAdministered.trim(),
                            nextDueDate = nextDueDate.trim(),
                            veterinarian = vet.trim().ifBlank { null },
                            batchNumber = batch.trim().ifBlank { null },
                            attachmentLabel = attachmentLabel.trim().ifBlank { null },
                            notes = notes.trim().ifBlank { null },
                            completed = initial?.completed ?: false,
                            completedDate = initial?.completedDate,
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_vaccination_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
