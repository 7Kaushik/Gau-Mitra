package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertSeverity
import com.example.data.model.ComputedReminder
import com.example.data.model.Cow
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GauMitraDropdown
import com.example.ui.components.StatusPill
import com.example.ui.theme.GauMitraThemeExtras
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    farmId: String,
    cows: List<Cow>,
    reminders: List<ComputedReminder>,
    onDismiss: () -> Unit,
    onOpenCowDetail: (String) -> Unit,
    onAddCustomReminder: (farmId: String, title: String, message: String, dueDate: String, cow: Cow?) -> Unit,
    onToggleRead: (String, Boolean) -> Unit,
    onDeleteCustomReminder: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = GauMitraThemeExtras.colors
    var showAddDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Farm Notification Center", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_custom_reminder_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reminder")
                }
            }

            Surface(
                color = extras.infoContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "In-app reminders only — SMS, WhatsApp, and Email notifications are not active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (reminders.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "All caught up",
                    subtitle = "No overdue vaccinations, pending health follow-ups, or upcoming calving alerts."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(reminders, key = { it.id }) { rem ->
                        val (bg, fg) = when (rem.severity) {
                            AlertSeverity.CRITICAL -> extras.criticalContainer to extras.critical
                            AlertSeverity.WARNING -> extras.warningContainer to extras.warning
                            AlertSeverity.INFO -> extras.infoContainer to extras.info
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (rem.isRead) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                .then(
                                    if (!rem.cowId.isNullOrBlank()) {
                                        Modifier.clickable {
                                            onDismiss()
                                            onOpenCowDetail(rem.cowId)
                                        }
                                    } else Modifier
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(rem.category, bg, fg)
                                        rem.cowCode?.let {
                                            StatusPill(it, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                    Text(
                                        text = rem.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = rem.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Date: ${DateUtils.formatDisplay(rem.dueDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (rem.isCustomPersistent) {
                                    IconButton(onClick = { onToggleRead(rem.id, !rem.isRead) }) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = if (rem.isRead) "Mark unread" else "Mark done",
                                            tint = if (rem.isRead) extras.healthy else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCustomReminder(rem.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete reminder",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var dueDate by remember { mutableStateOf(DateUtils.todayIso()) }
        var selectedCowId by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Farm Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder Title *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("custom_reminder_title")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Details") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DateInputField("Due Date", dueDate, { dueDate = it })
                    if (cows.isNotEmpty()) {
                        GauMitraDropdown(
                            label = "Related Cow (Optional)",
                            selectedValue = selectedCowId,
                            options = listOf("") + cows.map { it.id },
                            onSelected = { selectedCowId = it },
                            optionLabel = { id ->
                                if (id.isBlank()) "Farm-wide"
                                else cows.firstOrNull { it.id == id }?.let { "${it.cowCode} — ${it.name}" } ?: id
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        val cow = cows.firstOrNull { it.id == selectedCowId }
                        onAddCustomReminder(farmId, title.trim(), message.trim().ifBlank { title.trim() }, dueDate.trim(), cow)
                        showAddDialog = false
                    },
                    modifier = Modifier.testTag("save_custom_reminder_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
