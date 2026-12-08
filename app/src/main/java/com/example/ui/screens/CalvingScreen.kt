package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CalvingRecord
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
fun CalvingScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    records: List<CalvingRecord>,
    suggestedCalfCode: String,
    onOpenCowDetail: (String) -> Unit,
    onSaveCalving: (CalvingRecord, String, Boolean, Boolean, () -> Unit) -> Unit,
    onDeleteCalving: (String) -> Unit
) {
    val extras = GauMitraThemeExtras.colors
    var currentPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<CalvingRecord?>(null) }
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
                modifier = Modifier.testTag("add_calving_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Record Calving")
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
            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.ChildCare,
                        title = "No calving records yet",
                        subtitle = "Log calf births and optionally auto-create a linked calf profile with its own QR code.",
                        actionLabel = if (cows.isNotEmpty()) "Record Calving" else null,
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
                                    StatusPill(rec.calfCode, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(rec.calfName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                StatusPill(
                                    rec.birthCondition,
                                    if (rec.birthCondition == "Healthy") extras.healthyContainer else extras.warningContainer,
                                    if (rec.birthCondition == "Healthy") extras.healthy else extras.warning
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Mother: ${rec.motherCowName} (${rec.motherCowCode}) • Born: ${DateUtils.formatDisplay(rec.calvingDate)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Gender: ${rec.calfGender} • Birth Weight: ${rec.birthWeightKg} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!rec.calfCowDocId.isNullOrBlank()) {
                                    Text(
                                        text = "Open Calf Profile →",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { onOpenCowDetail(rec.calfCowDocId) }
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(1.dp))
                                }
                                Row {
                                    IconButton(onClick = { editing = rec; showForm = true }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit calving")
                                    }
                                    IconButton(onClick = { deleteId = rec.id }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete calving", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item { PaginationBar(currentPage, records.size, pageSize, { currentPage = it }) }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        CalvingFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            suggestedCalfCode = suggestedCalfCode,
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { rec, motherBreed, createCalf, isEdit ->
                onSaveCalving(rec, motherBreed, createCalf, isEdit) { showForm = false }
            }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Calving Record?",
            message = "This removes the calving entry.",
            onConfirm = { onDeleteCalving(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun CalvingFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    suggestedCalfCode: String,
    initial: CalvingRecord?,
    onDismiss: () -> Unit,
    onSave: (CalvingRecord, String, Boolean, Boolean) -> Unit
) {
    val isEdit = initial != null
    val femaleCows = cows.filter { it.gender == "Female" }.ifEmpty { cows }
    var motherId by remember { mutableStateOf(initial?.motherCowId ?: femaleCows.firstOrNull()?.id.orEmpty()) }
    var calvingDate by remember { mutableStateOf(initial?.calvingDate ?: DateUtils.todayIso()) }
    var calfName by remember { mutableStateOf(initial?.calfName ?: "") }
    var calfGender by remember { mutableStateOf(initial?.calfGender ?: "Female") }
    var calfCode by remember { mutableStateOf(initial?.calfCode ?: suggestedCalfCode) }
    var birthWeightStr by remember { mutableStateOf(if ((initial?.birthWeightKg ?: 0.0) > 0) initial?.birthWeightKg.toString() else "") }
    var condition by remember { mutableStateOf(initial?.birthCondition ?: "Healthy") }
    var deliveryNotes by remember { mutableStateOf(initial?.deliveryNotes ?: "") }
    var vet by remember { mutableStateOf(initial?.veterinarian ?: "") }
    var observations by remember { mutableStateOf(initial?.observations ?: "") }
    var createCalfProfile by remember { mutableStateOf(!isEdit && condition != "Stillborn") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Calving Record" else "Record Calving") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (femaleCows.isNotEmpty()) {
                    GauMitraDropdown(
                        label = "Mother Cow",
                        selectedValue = motherId,
                        options = femaleCows.map { it.id },
                        onSelected = { motherId = it },
                        optionLabel = { id ->
                            val c = femaleCows.firstOrNull { it.id == id }
                            if (c != null) "${c.cowCode} — ${c.name}" else id
                        }
                    )
                }
                DateInputField("Calving Date", calvingDate, { calvingDate = it })
                OutlinedTextField(
                    value = calfName,
                    onValueChange = { calfName = it; errorMsg = null },
                    label = { Text("Calf Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("calf_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = calfCode,
                        onValueChange = { calfCode = it; errorMsg = null },
                        label = { Text("Calf ID *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    GauMitraDropdown(
                        label = "Calf Gender",
                        selectedValue = calfGender,
                        options = DairyConstants.GENDERS,
                        onSelected = { calfGender = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = birthWeightStr,
                        onValueChange = { birthWeightStr = it },
                        label = { Text("Birth Wt (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    GauMitraDropdown(
                        label = "Condition",
                        selectedValue = condition,
                        options = DairyConstants.BIRTH_CONDITIONS,
                        onSelected = { condition = it },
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
                OutlinedTextField(
                    value = deliveryNotes,
                    onValueChange = { deliveryNotes = it },
                    label = { Text("Delivery Notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = observations,
                    onValueChange = { observations = it },
                    label = { Text("Additional Observations") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (initial?.calfCowDocId.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = createCalfProfile, onCheckedChange = { createCalfProfile = it })
                        Text("Create Cow Profile for calf & link to Mother", style = MaterialTheme.typography.bodySmall)
                    }
                }
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                enabled = femaleCows.isNotEmpty(),
                onClick = {
                    val mother = femaleCows.firstOrNull { it.id == motherId }
                    if (mother == null || calfName.isBlank() || calfCode.isBlank()) {
                        errorMsg = "Mother cow, calf name, and calf ID are required."
                        return@Button
                    }
                    onSave(
                        CalvingRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            motherCowId = mother.id,
                            motherCowCode = mother.cowCode,
                            motherCowName = mother.name,
                            calvingDate = calvingDate.trim(),
                            calfName = calfName.trim(),
                            calfGender = calfGender,
                            calfCode = calfCode.trim(),
                            birthWeightKg = birthWeightStr.toDoubleOrNull()?.coerceIn(0.0, 200.0) ?: 0.0,
                            birthCondition = condition,
                            deliveryNotes = deliveryNotes.trim().ifBlank { null },
                            veterinarian = vet.trim().ifBlank { null },
                            observations = observations.trim().ifBlank { null },
                            calfProfileCreated = initial?.calfProfileCreated ?: false,
                            calfCowDocId = initial?.calfCowDocId,
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        mother.breed,
                        createCalfProfile,
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_calving_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
