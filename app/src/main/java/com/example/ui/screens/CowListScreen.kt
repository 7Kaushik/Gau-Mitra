package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.DairyConstants
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CowAvatar
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.HealthStatusPill
import com.example.ui.components.PaginationBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.util.DateUtils
import com.example.util.PhotoUtils

@Composable
fun CowListScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    nextAutoCode: String,
    openAddDialogInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    onOpenCowDetail: (String) -> Unit,
    onSaveCow: (Cow, Boolean, () -> Unit) -> Unit,
    onDeleteCow: (Cow) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var breedFilter by remember { mutableStateOf("All") }
    var healthFilter by remember { mutableStateOf("All") }
    var currentPage by remember { mutableIntStateOf(0) }
    var editingCow by remember { mutableStateOf<Cow?>(null) }
    var showFormDialog by remember(openAddDialogInitially) {
        mutableStateOf(openAddDialogInitially).also {
            if (openAddDialogInitially) onConsumeInitialDialog()
        }
    }
    var deleteCandidate by remember { mutableStateOf<Cow?>(null) }

    val filteredCows = remember(cows, searchQuery, breedFilter, healthFilter) {
        cows.filter { cow ->
            val matchesQuery = searchQuery.isBlank() ||
                cow.name.contains(searchQuery, ignoreCase = true) ||
                cow.cowCode.contains(searchQuery, ignoreCase = true) ||
                cow.breed.contains(searchQuery, ignoreCase = true)
            val matchesBreed = breedFilter == "All" || cow.breed == breedFilter
            val matchesHealth = healthFilter == "All" || cow.healthStatus == healthFilter
            matchesQuery && matchesBreed && matchesHealth
        }
    }

    val pageSize = 15
    val pageItems = filteredCows.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCow = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_cow_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Cow")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it; currentPage = 0 },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search by Cow ID (GM001) or Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cow_search_input")
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val healthOptions = listOf("All") + DairyConstants.HEALTH_STATUSES
                        healthOptions.forEach { status ->
                            FilterChip(
                                selected = healthFilter == status,
                                onClick = { healthFilter = status; currentPage = 0 },
                                label = { Text(status) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val breeds = (listOf("All") + DairyConstants.BREEDS).distinct()
                        breeds.forEach { b ->
                            FilterChip(
                                selected = breedFilter == b,
                                onClick = { breedFilter = b; currentPage = 0 },
                                label = { Text(b) }
                            )
                        }
                    }
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Pets,
                        title = if (cows.isEmpty()) "No cows registered yet" else "No matching cows",
                        subtitle = if (cows.isEmpty()) "Tap Add Cow to register your first animal and automatically generate its unique QR collar tag." else "Try adjusting your search query or breed/health filters.",
                        actionLabel = if (cows.isEmpty()) "Register First Cow" else null,
                        onAction = if (cows.isEmpty()) {
                            { editingCow = null; showFormDialog = true }
                        } else null
                    )
                }
            } else {
                items(pageItems, key = { it.id }) { cow ->
                    CowProfileCard(
                        cow = cow,
                        onClick = { onOpenCowDetail(cow.id) },
                        onEdit = {
                            editingCow = cow
                            showFormDialog = true
                        },
                        onDelete = { deleteCandidate = cow }
                    )
                }
                item {
                    PaginationBar(
                        currentPage = currentPage,
                        totalItems = filteredCows.size,
                        pageSize = pageSize,
                        onPageChange = { currentPage = it }
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showFormDialog) {
        CowFormDialog(
            farmId = farmId,
            userId = userId,
            initialCow = editingCow,
            suggestedCode = nextAutoCode,
            onDismiss = { showFormDialog = false },
            onSave = { cow, isEdit ->
                onSaveCow(cow, isEdit) { showFormDialog = false }
            }
        )
    }

    deleteCandidate?.let { cow ->
        ConfirmDeleteDialog(
            title = "Delete Cow Profile?",
            message = "Are you sure you want to delete ${cow.name} (${cow.cowCode})? This removes the cow profile from your herd.",
            onConfirm = {
                onDeleteCow(cow)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun CowProfileCard(
    cow: Cow,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = GauMitraThemeExtras.colors
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("cow_card_${cow.cowCode}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CowAvatar(
                photoBase64 = cow.photoBase64,
                contentDescription = "${cow.name} photo",
                size = 64.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = cow.cowCode,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (cow.sampleData) {
                        StatusPill(
                            text = "SAMPLE",
                            containerColor = extras.infoContainer,
                            contentColor = extras.info
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = cow.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${cow.breed} • ${cow.ageOrDob?.takeIf { it.isNotBlank() } ?: "Age N/A"} • ${cow.weightKg.toInt()} kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HealthStatusPill(status = cow.healthStatus)
                    StatusPill(
                        text = cow.pregnancyStatus,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val lastSeenMs = cow.lastSeen?.toDate()?.time
                        ?: cow.latestSensorReading?.recordedAt?.toDate()?.time
                    if (!cow.assignedDeviceId.isNullOrBlank() || lastSeenMs != null) {
                        val isOnline = DateUtils.isDeviceOnline(lastSeenMs)
                        StatusPill(
                            text = if (isOnline) "ESP32 Online" else "ESP32 Offline",
                            containerColor = if (isOnline) extras.healthyContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isOnline) extras.healthy else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                IconButton(onClick = onClick) {
                    Icon(Icons.Default.QrCode2, contentDescription = "View QR and profile", tint = MaterialTheme.colorScheme.primary)
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${cow.name}", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete ${cow.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CowFormDialog(
    farmId: String,
    userId: String,
    initialCow: Cow?,
    suggestedCode: String,
    onDismiss: () -> Unit,
    onSave: (Cow, Boolean) -> Unit
) {
    val isEdit = initialCow != null
    val context = LocalContext.current

    var cowCode by remember { mutableStateOf(initialCow?.cowCode ?: suggestedCode) }
    var name by remember { mutableStateOf(initialCow?.name ?: "") }
    var breed by remember { mutableStateOf(initialCow?.breed ?: "Gir") }
    var ageOrDob by remember { mutableStateOf(initialCow?.ageOrDob ?: "") }
    var gender by remember { mutableStateOf(initialCow?.gender ?: "Female") }
    var weightStr by remember { mutableStateOf(if ((initialCow?.weightKg ?: 0.0) > 0) initialCow?.weightKg.toString() else "") }
    var colorMarks by remember { mutableStateOf(initialCow?.colorMarks ?: "") }
    var dateAcquired by remember { mutableStateOf(initialCow?.dateAcquired ?: DateUtils.todayIso()) }
    var sourceOfPurchase by remember { mutableStateOf(initialCow?.sourceOfPurchase ?: "") }
    var purchasePriceStr by remember { mutableStateOf(if ((initialCow?.purchasePrice ?: 0.0) > 0) initialCow?.purchasePrice.toString() else "") }
    var lactationStr by remember { mutableStateOf((initialCow?.lactationNumber ?: 0).toString()) }
    var pregnancyStatus by remember { mutableStateOf(initialCow?.pregnancyStatus ?: "Not Pregnant") }
    var healthStatus by remember { mutableStateOf(initialCow?.healthStatus ?: "Healthy") }
    var photoBase64 by remember { mutableStateOf(initialCow?.photoBase64) }
    var assignedDeviceId by remember {
        mutableStateOf(
            initialCow?.assignedDeviceId
                ?: if (suggestedCode.equals("GM001", ignoreCase = true)) "GM-ESP32-001" else ""
        )
    }
    var notes by remember { mutableStateOf(initialCow?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = PhotoUtils.encodeUriToCompactBase64(context, uri)
            if (encoded != null) {
                photoBase64 = encoded
            } else {
                errorMsg = "Could not process selected photo."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Cow (${initialCow?.cowCode})" else "Register New Cow") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CowAvatar(photoBase64 = photoBase64, contentDescription = "Cow photo preview", size = 64.dp)
                    Column {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Select Photo")
                        }
                        if (photoBase64 != null) {
                            TextButton(onClick = { photoBase64 = null }) {
                                Text("Remove Photo")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = cowCode,
                    onValueChange = { cowCode = it; errorMsg = null },
                    label = { Text("Unique Cow ID *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("cow_code_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Cow Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("cow_name_input")
                )
                GauMitraDropdown(
                    label = "Breed",
                    selectedValue = breed,
                    options = DairyConstants.BREEDS,
                    onSelected = { breed = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GauMitraDropdown(
                        label = "Gender",
                        selectedValue = gender,
                        options = DairyConstants.GENDERS,
                        onSelected = { gender = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ageOrDob,
                        onValueChange = { ageOrDob = it },
                        label = { Text("DOB / Age") },
                        placeholder = { Text("4 years") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightStr,
                        onValueChange = { weightStr = it },
                        label = { Text("Weight (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lactationStr,
                        onValueChange = { lactationStr = it },
                        label = { Text("Lactation #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                GauMitraDropdown(
                    label = "Health Status",
                    selectedValue = healthStatus,
                    options = DairyConstants.HEALTH_STATUSES,
                    onSelected = { healthStatus = it }
                )
                GauMitraDropdown(
                    label = "Pregnancy Status",
                    selectedValue = pregnancyStatus,
                    options = DairyConstants.PREGNANCY_STATUSES,
                    onSelected = { pregnancyStatus = it }
                )
                OutlinedTextField(
                    value = colorMarks,
                    onValueChange = { colorMarks = it },
                    label = { Text("Color & Identifying Marks") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                DateInputField(
                    label = "Date Acquired",
                    value = dateAcquired,
                    onValueChange = { dateAcquired = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sourceOfPurchase,
                        onValueChange = { sourceOfPurchase = it },
                        label = { Text("Source") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = purchasePriceStr,
                        onValueChange = { purchasePriceStr = it },
                        label = { Text("Price (INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = assignedDeviceId,
                    onValueChange = { assignedDeviceId = it },
                    label = { Text("ESP32 Collar Device ID (Optional)") },
                    placeholder = { Text("e.g. GM-ESP32-001") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("cow_device_id_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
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
                onClick = {
                    if (cowCode.isBlank() || name.isBlank()) {
                        errorMsg = "Cow ID and Cow Name are required."
                        return@Button
                    }
                    val cow = Cow(
                        id = initialCow?.id ?: "",
                        userId = initialCow?.userId?.ifBlank { userId } ?: userId,
                        farmId = initialCow?.farmId?.ifBlank { farmId } ?: farmId,
                        cowCode = cowCode.trim(),
                        name = name.trim(),
                        breed = breed,
                        ageOrDob = ageOrDob.trim().ifBlank { null },
                        gender = gender,
                        weightKg = weightStr.toDoubleOrNull()?.coerceIn(0.0, 2500.0) ?: 0.0,
                        colorMarks = colorMarks.trim().ifBlank { null },
                        dateAcquired = dateAcquired.trim().ifBlank { null },
                        sourceOfPurchase = sourceOfPurchase.trim().ifBlank { null },
                        purchasePrice = purchasePriceStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        lactationNumber = lactationStr.toIntOrNull()?.coerceIn(0, 30) ?: 0,
                        pregnancyStatus = pregnancyStatus,
                        healthStatus = healthStatus,
                        motherCowId = initialCow?.motherCowId,
                        motherCowCode = initialCow?.motherCowCode,
                        photoBase64 = photoBase64,
                        notes = notes.trim().ifBlank { null },
                        assignedDeviceId = assignedDeviceId.trim().ifBlank { null },
                        latestSensorReading = initialCow?.latestSensorReading,
                        lastSeen = initialCow?.lastSeen,
                        sampleData = initialCow?.sampleData ?: false,
                        createdAt = initialCow?.createdAt
                    )
                    onSave(cow, isEdit)
                },
                modifier = Modifier.testTag("save_cow_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Register Cow")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
