package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DairyConstants
import com.example.data.model.VaccineScheduleTemplate
import com.example.data.model.defaultVaccineSchedules
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.FarmSnapshotBundle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    bundle: FarmSnapshotBundle,
    userEmail: String,
    onSaveSettings: (
        farmId: String?,
        farmName: String,
        farmerName: String,
        address: String?,
        mobile: String?,
        leadDays: List<Int>,
        templates: List<VaccineScheduleTemplate>
    ) -> Unit,
    onLoadSampleData: (String) -> Unit,
    onClearSampleData: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val farm = bundle.farm
    val extras = GauMitraThemeExtras.colors

    var farmName by remember(farm?.id) { mutableStateOf(farm?.name ?: "") }
    var farmerName by remember(farm?.id) { mutableStateOf(farm?.farmerName ?: "") }
    var address by remember(farm?.id) { mutableStateOf(farm?.address ?: "") }
    var mobile by remember(farm?.id) { mutableStateOf(farm?.mobileNumber ?: "") }
    var leadDays by remember(farm?.id) { mutableStateOf(farm?.reminderLeadDays?.ifEmpty { listOf(7, 3, 1) } ?: listOf(7, 3, 1)) }
    var templates by remember(farm?.id) { mutableStateOf(farm?.vaccineSchedules?.ifEmpty { defaultVaccineSchedules() } ?: defaultVaccineSchedules()) }

    var showAddTemplateDialog by remember { mutableStateOf(false) }
    var confirmClearSample by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Farm Profile Settings
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Farm Profile Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = farmName,
                        onValueChange = { farmName = it; validationError = null },
                        label = { Text("Farm Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_farm_name_input")
                    )
                    OutlinedTextField(
                        value = farmerName,
                        onValueChange = { farmerName = it; validationError = null },
                        label = { Text("Farmer / Owner Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settings_farmer_name_input")
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Farm Address / Village / District") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Vaccination Reminder Lead Days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Choose how many days before a due date cows appear in Upcoming Vaccinations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 3, 7, 14, 30).forEach { day ->
                            val selected = day in leadDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    leadDays = if (selected && leadDays.size > 1) {
                                        leadDays - day
                                    } else if (!selected) {
                                        (leadDays + day).sortedDescending()
                                    } else leadDays
                                },
                                label = { Text("$day day${if (day > 1) "s" else ""}") }
                            )
                        }
                    }

                    validationError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            if (farmName.isBlank() || farmerName.isBlank()) {
                                validationError = "Farm name and farmer name cannot be blank."
                                return@Button
                            }
                            onSaveSettings(
                                farm?.id,
                                farmName.trim(),
                                farmerName.trim(),
                                address.trim().ifBlank { null },
                                mobile.trim().ifBlank { null },
                                leadDays,
                                templates
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Farm Settings")
                    }
                }
            }
        }

        // Configurable Vaccination Schedule Templates
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Vaccination Schedule Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Customize regional vaccine boosters and interval days. Tap Save Farm Settings above to persist changes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { showAddTemplateDialog = true }, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    templates.forEachIndexed { idx, tpl ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${tpl.category} • Every ${tpl.intervalDays} days",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (templates.size > 1) {
                                IconButton(onClick = {
                                    templates = templates.filterIndexed { i, _ -> i != idx }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove preset", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-App Notification Notice
        item {
            Surface(
                color = extras.infoContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, extras.info.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = extras.info)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("In-App Notifications Only", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Vaccination, calving, and health alerts are shown inside the Dashboard and Notification Center. SMS, WhatsApp, and Email messaging channels are not active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Optional Sample Demo Data Controls
        if (farm != null) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Optional Sample Demo Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (farm.sampleDataLoaded || bundle.cows.any { it.sampleData }) {
                                StatusPill("SAMPLE LOADED", extras.infoContainer, extras.info)
                            }
                        }
                        Text(
                            "Sample cow GM001 (Lakshmi, Gir, 4 years, Healthy) and starter records are strictly labeled as sample data and can be edited or removed anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onLoadSampleData(farm.id) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("load_sample_data_button")
                            ) {
                                Text("Load Sample Cow")
                            }
                            OutlinedButton(
                                onClick = { confirmClearSample = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("clear_sample_data_button")
                            ) {
                                Text("Remove Sample", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account & Session", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Signed in as: $userEmail", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAddTemplateDialog) {
        var tplName by remember { mutableStateOf("") }
        var tplCategory by remember { mutableStateOf("FMD") }
        var tplInterval by remember { mutableStateOf("180") }
        AlertDialog(
            onDismissRequest = { showAddTemplateDialog = false },
            title = { Text("Add Vaccine Preset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text("Vaccine Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    GauMitraDropdown("Category", tplCategory, DairyConstants.VACCINE_CATEGORIES, { tplCategory = it })
                    OutlinedTextField(
                        value = tplInterval,
                        onValueChange = { tplInterval = it },
                        label = { Text("Booster Interval (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = tplName.isNotBlank(),
                    onClick = {
                        val days = (tplInterval.toIntOrNull() ?: 180).coerceIn(7, 1095)
                        templates = templates + VaccineScheduleTemplate(tplName.trim(), tplCategory, days)
                        if (farm != null) {
                            onSaveSettings(
                                farm.id,
                                farmName.ifBlank { farm.name },
                                farmerName.ifBlank { farm.farmerName },
                                address.trim().ifBlank { null },
                                mobile.trim().ifBlank { null },
                                leadDays,
                                templates
                            )
                        }
                        showAddTemplateDialog = false
                    }
                ) { Text("Add Preset") }
            },
            dismissButton = { TextButton(onClick = { showAddTemplateDialog = false }) { Text("Cancel") } }
        )
    }

    if (confirmClearSample && farm != null) {
        AlertDialog(
            onDismissRequest = { confirmClearSample = false },
            title = { Text("Remove Sample Data?") },
            text = { Text("Deletes all records marked as sample demo data while keeping your real farm entries untouched.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onClearSampleData(farm.id)
                        confirmClearSample = false
                    }
                ) { Text("Remove Sample") }
            },
            dismissButton = { TextButton(onClick = { confirmClearSample = false }) { Text("Cancel") } }
        )
    }
}
