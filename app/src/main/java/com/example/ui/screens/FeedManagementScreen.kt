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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Grass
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Cow
import com.example.data.model.DairyConstants
import com.example.data.model.FeedRecord
import com.example.ui.components.BreakdownProgressCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.KpiStatCard
import com.example.ui.components.PaginationBar
import com.example.ui.components.StatusPill
import com.example.util.DateUtils

@Composable
fun FeedManagementScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    records: List<FeedRecord>,
    onSaveFeed: (FeedRecord, Boolean, () -> Unit) -> Unit,
    onDeleteFeed: (String) -> Unit
) {
    var currentPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<FeedRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val monthPrefix = DateUtils.currentMonthPrefix()
    val monthlyFeedCost = records.filter { it.feedingDate.startsWith(monthPrefix) }.sumOf { it.costInr }
    val totalFeedCost = records.sumOf { it.costInr }
    val categoryTotals = remember(records) {
        records.groupBy { it.category }.map { (cat, list) -> cat to list.sumOf { it.costInr } }.sortedByDescending { it.second }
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
                modifier = Modifier.testTag("add_feed_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Feed Record")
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiStatCard(
                        title = "This Month Feed",
                        value = DateUtils.formatInr(monthlyFeedCost),
                        subtitle = "${records.count { it.feedingDate.startsWith(monthPrefix) }} entries",
                        icon = Icons.Default.Grass,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "Total Logged Feed",
                        value = DateUtils.formatInr(totalFeedCost),
                        subtitle = "${records.size} total entries",
                        icon = Icons.Default.Grass,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (categoryTotals.isNotEmpty()) {
                item {
                    BreakdownProgressCard(
                        title = "Feed Cost by Category",
                        items = categoryTotals,
                        isCurrency = true
                    )
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Grass,
                        title = "No feed logs recorded",
                        subtitle = "Track green fodder, dry fodder, concentrates, and mineral supplements by herd group or cow.",
                        actionLabel = "Log Feed Ration",
                        onAction = { editing = null; showForm = true }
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusPill(rec.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    StatusPill(rec.cowCode ?: rec.targetGroup, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(rec.feedName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${DateUtils.formatDisplay(rec.feedingDate)} • ${rec.quantity} ${rec.unit} • ${DateUtils.formatInr(rec.costInr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                rec.notes?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { editing = rec; showForm = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit feed log")
                            }
                            IconButton(onClick = { deleteId = rec.id }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete feed log", tint = MaterialTheme.colorScheme.error)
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
        FeedFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit -> onSaveFeed(rec, isEdit) { showForm = false } }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Feed Record?",
            message = "This removes the feed consumption entry.",
            onConfirm = { onDeleteFeed(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun FeedFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    initial: FeedRecord?,
    onDismiss: () -> Unit,
    onSave: (FeedRecord, Boolean) -> Unit
) {
    val isEdit = initial != null
    var feedName by remember { mutableStateOf(initial?.feedName ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Green Fodder") }
    var quantityStr by remember { mutableStateOf(if ((initial?.quantity ?: 0.0) > 0) initial?.quantity.toString() else "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "kg") }
    var costStr by remember { mutableStateOf(if ((initial?.costInr ?: 0.0) > 0) initial?.costInr.toString() else "") }
    var feedingDate by remember { mutableStateOf(initial?.feedingDate ?: DateUtils.todayIso()) }
    var targetGroup by remember { mutableStateOf(initial?.targetGroup ?: "All Herd") }
    var selectedCowId by remember { mutableStateOf(initial?.cowId ?: cows.firstOrNull()?.id.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Feed Log" else "Add Feed Log") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = feedName,
                    onValueChange = { feedName = it; errorMsg = null },
                    label = { Text("Feed Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feed_name_input")
                )
                GauMitraDropdown("Category", category, DairyConstants.FEED_CATEGORIES, { category = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityStr,
                        onValueChange = { quantityStr = it },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    GauMitraDropdown("Unit", unit, DairyConstants.FEED_UNITS, { unit = it }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = costStr,
                    onValueChange = { costStr = it },
                    label = { Text("Cost (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                DateInputField("Feeding Date", feedingDate, { feedingDate = it })
                GauMitraDropdown("Cow / Group", targetGroup, DairyConstants.FEED_GROUPS, { targetGroup = it })
                if (targetGroup == "Specific Cow" && cows.isNotEmpty()) {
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
                onClick = {
                    if (feedName.isBlank()) {
                        errorMsg = "Feed name is required."
                        return@Button
                    }
                    val cow = if (targetGroup == "Specific Cow") cows.firstOrNull { it.id == selectedCowId } else null
                    onSave(
                        FeedRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            feedName = feedName.trim(),
                            category = category,
                            quantity = quantityStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            unit = unit,
                            costInr = costStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            feedingDate = feedingDate.trim(),
                            targetGroup = targetGroup,
                            cowId = cow?.id,
                            cowCode = cow?.cowCode,
                            notes = notes.trim().ifBlank { null },
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_feed_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
