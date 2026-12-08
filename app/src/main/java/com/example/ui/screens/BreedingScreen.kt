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
import androidx.compose.material.icons.filled.Favorite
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
import com.example.data.model.BreedingRecord
import com.example.data.model.Cow
import com.example.data.model.DairyConstants
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.PaginationBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.util.DateUtils

@Composable
fun BreedingScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    records: List<BreedingRecord>,
    onSaveRecord: (BreedingRecord, Boolean, () -> Unit) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    val extras = GauMitraThemeExtras.colors
    var currentPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<BreedingRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val today = DateUtils.todayIso()
    val upcomingCalvings = remember(records, today) {
        records.filter { it.pregnancyResult == "Positive" && !it.expectedCalvingDate.isNullOrBlank() && it.expectedCalvingDate >= today }
            .sortedBy { it.expectedCalvingDate }
    }
    val upcomingExams = remember(records, today) {
        records.filter { it.pregnancyResult == "Pending" && !it.pregnancyExamDate.isNullOrBlank() && it.pregnancyExamDate >= today }
            .sortedBy { it.pregnancyExamDate }
    }

    val pageSize = 15
    val pageItems = records.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_breeding_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Breeding Record")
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
            if (upcomingExams.isNotEmpty() || upcomingCalvings.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Upcoming Breeding Milestones", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            upcomingExams.take(3).forEach {
                                Text("• Pregnancy Exam: ${it.cowName} (${it.cowCode}) on ${DateUtils.formatDisplay(it.pregnancyExamDate)}", style = MaterialTheme.typography.bodySmall)
                            }
                            upcomingCalvings.take(3).forEach {
                                Text("• Expected Calving: ${it.cowName} (${it.cowCode}) on ${DateUtils.formatDisplay(it.expectedCalvingDate)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Favorite,
                        title = "No breeding records yet",
                        subtitle = "Track heat detection, AI/natural insemination, pregnancy exams, and expected calving dates.",
                        actionLabel = if (cows.isNotEmpty()) "Add Breeding Record" else null,
                        onAction = if (cows.isNotEmpty()) {
                            { editing = null; showForm = true }
                        } else null
                    )
                }
            } else {
                items(pageItems, key = { it.id }) { rec ->
                    val (bg, fg) = when (rec.pregnancyResult) {
                        "Positive" -> extras.healthyContainer to extras.healthy
                        "Negative" -> extras.criticalContainer to extras.critical
                        else -> extras.warningContainer to extras.warning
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
                                    StatusPill(rec.cowCode, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(rec.cowName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                StatusPill(rec.pregnancyResult, bg, fg)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Insemination: ${DateUtils.formatDisplay(rec.inseminationDate)} (${rec.inseminationMethod}) ${rec.bullOrSemenId?.let { "• $it" } ?: ""}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Heat: ${DateUtils.formatDisplay(rec.heatDetectionDate)} • Exam: ${DateUtils.formatDisplay(rec.pregnancyExamDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            rec.expectedCalvingDate?.takeIf { it.isNotBlank() }?.let {
                                Text("Expected Calving: ${DateUtils.formatDisplay(it)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { editing = rec; showForm = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit breeding record")
                                }
                                IconButton(onClick = { deleteId = rec.id }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete breeding record", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item {
                    PaginationBar(currentPage, records.size, pageSize, { currentPage = it })
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        BreedingFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit -> onSaveRecord(rec, isEdit) { showForm = false } }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Breeding Record?",
            message = "This removes the breeding entry from Firestore.",
            onConfirm = { onDeleteRecord(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun BreedingFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    initial: BreedingRecord?,
    onDismiss: () -> Unit,
    onSave: (BreedingRecord, Boolean) -> Unit
) {
    val isEdit = initial != null
    val femaleCows = cows.filter { it.gender == "Female" }.ifEmpty { cows }
    var selectedCowId by remember { mutableStateOf(initial?.cowId ?: femaleCows.firstOrNull()?.id.orEmpty()) }
    var heatDate by remember { mutableStateOf(initial?.heatDetectionDate ?: DateUtils.todayIso()) }
    var insemDate by remember { mutableStateOf(initial?.inseminationDate ?: DateUtils.todayIso()) }
    var method by remember { mutableStateOf(initial?.inseminationMethod ?: "AI") }
    var bullId by remember { mutableStateOf(initial?.bullOrSemenId ?: "") }
    var vet by remember { mutableStateOf(initial?.veterinarian ?: "") }
    var examDate by remember { mutableStateOf(initial?.pregnancyExamDate ?: DateUtils.addDaysIso(DateUtils.todayIso(), 60)) }
    var result by remember { mutableStateOf(initial?.pregnancyResult ?: "Pending") }
    var expectedCalving by remember { mutableStateOf(initial?.expectedCalvingDate ?: DateUtils.addDaysIso(DateUtils.todayIso(), 283)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Breeding Record" else "Add Breeding Record") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (femaleCows.isNotEmpty()) {
                    GauMitraDropdown(
                        label = "Select Cow",
                        selectedValue = selectedCowId,
                        options = femaleCows.map { it.id },
                        onSelected = { selectedCowId = it },
                        optionLabel = { id ->
                            val c = femaleCows.firstOrNull { it.id == id }
                            if (c != null) "${c.cowCode} — ${c.name}" else id
                        }
                    )
                }
                DateInputField("Heat Detection Date", heatDate, { heatDate = it })
                DateInputField("Insemination Date", insemDate, {
                    insemDate = it
                    if (!isEdit) {
                        expectedCalving = DateUtils.addDaysIso(it, 283)
                        examDate = DateUtils.addDaysIso(it, 60)
                    }
                })
                GauMitraDropdown("Method", method, DairyConstants.INSEMINATION_METHODS, { method = it })
                OutlinedTextField(
                    value = bullId,
                    onValueChange = { bullId = it },
                    label = { Text("Bull / Semen Straw ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vet,
                    onValueChange = { vet = it },
                    label = { Text("Veterinarian / AI Technician") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                DateInputField("Pregnancy Exam Date", examDate, { examDate = it })
                GauMitraDropdown("Pregnancy Result", result, DairyConstants.PREGNANCY_RESULTS, { result = it })
                DateInputField("Expected Calving Date", expectedCalving, { expectedCalving = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = femaleCows.isNotEmpty(),
                onClick = {
                    val cow = femaleCows.firstOrNull { it.id == selectedCowId } ?: return@Button
                    onSave(
                        BreedingRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            cowId = cow.id,
                            cowCode = cow.cowCode,
                            cowName = cow.name,
                            heatDetectionDate = heatDate.trim().ifBlank { null },
                            inseminationDate = insemDate.trim().ifBlank { null },
                            inseminationMethod = method,
                            bullOrSemenId = bullId.trim().ifBlank { null },
                            veterinarian = vet.trim().ifBlank { null },
                            pregnancyExamDate = examDate.trim().ifBlank { null },
                            pregnancyResult = result,
                            expectedCalvingDate = expectedCalving.trim().ifBlank { null },
                            notes = notes.trim().ifBlank { null },
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_breeding_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
