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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.HealthRecord
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.HealthStatusPill
import com.example.ui.components.PaginationBar
import com.example.ui.components.StatusPill
import com.example.ui.components.VeterinaryDisclaimerBanner
import com.example.util.DateUtils

@Composable
fun HealthRecordsScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    records: List<HealthRecord>,
    onSaveRecord: (HealthRecord, Boolean, () -> Unit) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    var currentPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<HealthRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val pageSize = 15
    val pageItems = records.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_health_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Health Record")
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
            item { VeterinaryDisclaimerBanner() }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.MedicalServices,
                        title = "No medical records yet",
                        subtitle = "Log symptoms, veterinary diagnosis, medicines, dosage, and recovery progress for each cow.",
                        actionLabel = if (cows.isNotEmpty()) "Add Medical Record" else null,
                        onAction = if (cows.isNotEmpty()) {
                            { editing = null; showForm = true }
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
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = rec.cowCode,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(rec.cowName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                HealthStatusPill(status = rec.recoveryStatus)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("${DateUtils.formatDisplay(rec.recordDate)} — ${rec.healthProblem}", style = MaterialTheme.typography.titleMedium)
                            if (rec.symptoms.isNotBlank()) {
                                Text("Symptoms: ${rec.symptoms}", style = MaterialTheme.typography.bodySmall)
                            }
                            rec.diagnosis?.takeIf { it.isNotBlank() }?.let {
                                Text("Diagnosis: $it", style = MaterialTheme.typography.bodySmall)
                            }
                            if (!rec.medicineName.isNullOrBlank() || !rec.treatment.isNullOrBlank()) {
                                Text(
                                    "Treatment: ${rec.treatment ?: ""} ${rec.medicineName ?: ""} ${rec.dosage?.let { "($it)" } ?: ""}".trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rec.veterinarian?.takeIf { it.isNotBlank() }?.let { "Vet: $it" } ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    IconButton(onClick = { editing = rec; showForm = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit health record")
                                    }
                                    IconButton(onClick = { deleteId = rec.id }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete health record", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    PaginationBar(
                        currentPage = currentPage,
                        totalItems = records.size,
                        pageSize = pageSize,
                        onPageChange = { currentPage = it }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        HealthFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit ->
                onSaveRecord(rec, isEdit) { showForm = false }
            }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Health Record?",
            message = "This removes the medical log entry from Firestore.",
            onConfirm = { onDeleteRecord(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun HealthFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    initial: HealthRecord?,
    onDismiss: () -> Unit,
    onSave: (HealthRecord, Boolean) -> Unit
) {
    val isEdit = initial != null
    var selectedCowId by remember { mutableStateOf(initial?.cowId ?: cows.firstOrNull()?.id.orEmpty()) }
    var recordDate by remember { mutableStateOf(initial?.recordDate ?: DateUtils.todayIso()) }
    var symptoms by remember { mutableStateOf(initial?.symptoms ?: "") }
    var problem by remember { mutableStateOf(initial?.healthProblem ?: "") }
    var diagnosis by remember { mutableStateOf(initial?.diagnosis ?: "") }
    var treatment by remember { mutableStateOf(initial?.treatment ?: "") }
    var medicine by remember { mutableStateOf(initial?.medicineName ?: "") }
    var dosage by remember { mutableStateOf(initial?.dosage ?: "") }
    var vet by remember { mutableStateOf(initial?.veterinarian ?: "") }
    var startDate by remember { mutableStateOf(initial?.treatmentStartDate ?: DateUtils.todayIso()) }
    var endDate by remember { mutableStateOf(initial?.treatmentEndDate ?: "") }
    var recoveryStatus by remember { mutableStateOf(initial?.recoveryStatus ?: "Ongoing") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Health Record" else "Add Health Record") },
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
                DateInputField("Record Date", recordDate, { recordDate = it })
                OutlinedTextField(
                    value = problem,
                    onValueChange = { problem = it; errorMsg = null },
                    label = { Text("Health Problem *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("health_problem_input")
                )
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text("Symptoms") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it },
                    label = { Text("Veterinary Diagnosis") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = treatment,
                    onValueChange = { treatment = it },
                    label = { Text("Treatment") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = medicine,
                        onValueChange = { medicine = it },
                        label = { Text("Medicine") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text("Dosage") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = vet,
                    onValueChange = { vet = it },
                    label = { Text("Veterinarian") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                DateInputField("Treatment Start", startDate, { startDate = it })
                DateInputField("Treatment End", endDate, { endDate = it })
                GauMitraDropdown(
                    label = "Recovery Status",
                    selectedValue = recoveryStatus,
                    options = DairyConstants.RECOVERY_STATUSES,
                    onSelected = { recoveryStatus = it }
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
                    if (cow == null || problem.isBlank()) {
                        errorMsg = "Select a cow and enter the health problem."
                        return@Button
                    }
                    onSave(
                        HealthRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            cowId = cow.id,
                            cowCode = cow.cowCode,
                            cowName = cow.name,
                            recordDate = recordDate.trim(),
                            symptoms = symptoms.trim(),
                            healthProblem = problem.trim(),
                            diagnosis = diagnosis.trim().ifBlank { null },
                            treatment = treatment.trim().ifBlank { null },
                            medicineName = medicine.trim().ifBlank { null },
                            dosage = dosage.trim().ifBlank { null },
                            veterinarian = vet.trim().ifBlank { null },
                            treatmentStartDate = startDate.trim().ifBlank { null },
                            treatmentEndDate = endDate.trim().ifBlank { null },
                            recoveryStatus = recoveryStatus,
                            notes = notes.trim().ifBlank { null },
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_health_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
