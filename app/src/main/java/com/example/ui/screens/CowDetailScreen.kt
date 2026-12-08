package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.SensorReading
import com.example.data.model.UiState
import com.example.data.model.VaccinationDueBucket
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CowAvatar
import com.example.ui.components.Esp32SensorMonitoringSection
import com.example.ui.components.HealthStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.FarmSnapshotBundle
import com.example.util.DateUtils
import com.example.util.ExportAndPrintUtils
import com.example.util.QrCodeUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CowDetailScreen(
    cowId: String,
    bundle: FarmSnapshotBundle,
    sensorReadingsState: UiState<List<SensorReading>> = UiState.Success(emptyList()),
    onRefreshSensorReadings: () -> Unit = {},
    onBack: () -> Unit,
    onSaveCow: (Cow, Boolean, () -> Unit) -> Unit,
    onDeleteCow: (Cow, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }

    val cow = bundle.cows.firstOrNull { it.id == cowId }
    if (cow == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Cow profile not found.", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack) { Text("Back to Herd") }
        }
        return
    }

    val context = LocalContext.current
    val farmName = bundle.farm?.name ?: "Gau Mitra Dairy"
    val leadDays = bundle.farm?.reminderLeadDays ?: listOf(7, 3, 1)
    val extras = GauMitraThemeExtras.colors

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var historyTab by remember { mutableIntStateOf(0) }

    val cowMilk = remember(bundle.milkRecords, cow.id) { bundle.milkRecords.filter { it.cowId == cow.id } }
    val cowVacs = remember(bundle.vaccinations, cow.id) { bundle.vaccinations.filter { it.cowId == cow.id } }
    val cowHealth = remember(bundle.healthRecords, cow.id) { bundle.healthRecords.filter { it.cowId == cow.id } }
    val cowBreeding = remember(bundle.breedingRecords, cow.id) { bundle.breedingRecords.filter { it.cowId == cow.id } }
    val cowCalving = remember(bundle.calvingRecords, cow.id) { bundle.calvingRecords.filter { it.motherCowId == cow.id } }

    val nextPendingVac = remember(cowVacs) {
        cowVacs.filter { !it.completed }.minByOrNull { it.nextDueDate }
    }
    val qrPayload = remember(cow.id, cow.cowCode) { QrCodeUtils.buildCowQrPayload(cow) }
    val qrBitmap = remember(qrPayload) { QrCodeUtils.generateQrBitmap(qrPayload, 480) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CowAvatar(photoBase64 = cow.photoBase64, contentDescription = cow.name, size = 80.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(
                                    text = cow.cowCode,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (cow.sampleData) {
                                    StatusPill(
                                        text = "SAMPLE DATA",
                                        containerColor = extras.infoContainer,
                                        contentColor = extras.info
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(cow.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("${cow.breed} • ${cow.gender} • ${cow.ageOrDob ?: "Age N/A"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            HealthStatusPill(status = cow.healthStatus)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailFactChip("Weight", "${cow.weightKg} kg")
                        DetailFactChip("Lactation", "#${cow.lactationNumber}")
                        DetailFactChip("Pregnancy", cow.pregnancyStatus)
                        DetailFactChip("Acquired", DateUtils.formatDisplay(cow.dateAcquired))
                        if (cow.purchasePrice > 0) DetailFactChip("Price", DateUtils.formatInr(cow.purchasePrice))
                        if (!cow.motherCowCode.isNullOrBlank()) DetailFactChip("Mother", cow.motherCowCode)
                        if (!cow.assignedDeviceId.isNullOrBlank()) DetailFactChip("ESP32 Device", cow.assignedDeviceId)
                    }

                    if (!cow.colorMarks.isNullOrBlank() || !cow.sourceOfPurchase.isNullOrBlank() || !cow.notes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        cow.colorMarks?.let { Text("Marks: $it", style = MaterialTheme.typography.bodySmall) }
                        cow.sourceOfPurchase?.let { Text("Source: $it", style = MaterialTheme.typography.bodySmall) }
                        cow.notes?.let { Text("Notes: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("edit_cow_detail_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Profile")
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("delete_cow_detail_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Next Vaccination Due Banner (Prominent on Cow Profile)
        item {
            val bucket = nextPendingVac?.let { DateUtils.classifyVaccination(it.nextDueDate, false, leadDays) }
            val (bg, fg) = when (bucket) {
                VaccinationDueBucket.OVERDUE -> extras.criticalContainer to extras.critical
                VaccinationDueBucket.DUE_TODAY, VaccinationDueBucket.UPCOMING -> extras.warningContainer to extras.warning
                else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Vaccines, contentDescription = null, tint = fg, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (nextPendingVac != null) "Next Vaccination Due: ${DateUtils.formatDisplay(nextPendingVac.nextDueDate)}" else "No Pending Vaccinations",
                            style = MaterialTheme.typography.titleSmall,
                            color = fg,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = nextPendingVac?.let { "${it.vaccineName} (${it.category})" } ?: "Add a vaccination schedule in the Vaccination module.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // ESP32 IoT Collar Telemetry & Historical Charts
        item {
            Esp32SensorMonitoringSection(
                cow = cow,
                sensorReadingsState = sensorReadingsState,
                onRefresh = onRefreshSensorReadings
            )
        }

        // Unique Collar QR Code Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Cow Collar QR Tag", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Contains only cow ID & profile link (no private medical or financial data).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (qrBitmap != null) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR code for ${cow.cowCode}",
                                    modifier = Modifier
                                        .size(180.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${cow.cowCode} • ${cow.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF1B5E20)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val tagBitmap = QrCodeUtils.createPrintableCollarTagBitmap(cow, farmName)
                                val res = ExportAndPrintUtils.saveBitmapToGalleryOrShare(context, tagBitmap, "GauMitra_${cow.cowCode}_QR")
                                res.onSuccess { onShowMessage(it) }
                                    .onFailure { onShowMessage("Could not save QR tag: ${it.message}") }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("download_qr_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download QR")
                        }
                        OutlinedButton(
                            onClick = {
                                val tagBitmap = QrCodeUtils.createPrintableCollarTagBitmap(cow, farmName)
                                ExportAndPrintUtils.printBitmapLabel(context, tagBitmap, "GauMitra_${cow.cowCode}_CollarTag")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("print_qr_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print Tag")
                        }
                        OutlinedButton(
                            onClick = {
                                val tagBitmap = QrCodeUtils.createPrintableCollarTagBitmap(cow, farmName)
                                ExportAndPrintUtils.shareBitmap(context, tagBitmap, "GauMitra_${cow.cowCode}_QR")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        // Individual Cow History Tabs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Individual Cow History", style = MaterialTheme.typography.titleMedium)
                val tabs = listOf("Milk (${cowMilk.size})", "Vaccine (${cowVacs.size})", "Health (${cowHealth.size})", "Breeding (${cowBreeding.size})", "Calving (${cowCalving.size})")
                TabRow(selectedTabIndex = historyTab) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = historyTab == idx,
                            onClick = { historyTab = idx },
                            text = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }
                when (historyTab) {
                    0 -> HistoryListBox(
                        cowMilk.map { "${DateUtils.formatDisplay(it.recordDate)} — ${DateUtils.formatLitres(it.totalLitres)} (M:${it.morningLitres}L / E:${it.eveningLitres}L)" },
                        "No milk records for ${cow.name}."
                    )
                    1 -> HistoryListBox(
                        cowVacs.map { "${it.vaccineName} • Administered ${DateUtils.formatDisplay(it.dateAdministered)} • Due ${DateUtils.formatDisplay(it.nextDueDate)} (${if (it.completed) "Completed" else "Pending"})" },
                        "No vaccination records for ${cow.name}."
                    )
                    2 -> HistoryListBox(
                        cowHealth.map { "${DateUtils.formatDisplay(it.recordDate)} — ${it.healthProblem} (${it.recoveryStatus}) ${it.treatment ?: ""}" },
                        "No health records for ${cow.name}."
                    )
                    3 -> HistoryListBox(
                        cowBreeding.map { "Insem: ${DateUtils.formatDisplay(it.inseminationDate)} (${it.inseminationMethod}) • Result: ${it.pregnancyResult} • Exp Calving: ${DateUtils.formatDisplay(it.expectedCalvingDate)}" },
                        "No breeding records for ${cow.name}."
                    )
                    else -> HistoryListBox(
                        cowCalving.map { "${DateUtils.formatDisplay(it.calvingDate)} — Calf ${it.calfName} (${it.calfCode}, ${it.calfGender}, ${it.birthCondition})" },
                        "No calving records for ${cow.name}."
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        CowFormDialog(
            farmId = cow.farmId,
            userId = cow.userId,
            initialCow = cow,
            suggestedCode = cow.cowCode,
            onDismiss = { showEditDialog = false },
            onSave = { updated, isEdit ->
                onSaveCow(updated, isEdit) { showEditDialog = false }
            }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete ${cow.name} (${cow.cowCode})?",
            message = "This permanently deletes this cow profile from Firestore.",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteCow(cow, onBack)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun DetailFactChip(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HistoryListBox(items: List<String>, emptyText: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty()) {
                Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                items.forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
