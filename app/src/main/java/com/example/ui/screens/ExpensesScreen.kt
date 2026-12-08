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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import com.example.data.model.ExpenseRecord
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
fun ExpensesScreen(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    expenses: List<ExpenseRecord>,
    openAddDialogInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    onSaveExpense: (ExpenseRecord, Boolean, () -> Unit) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    var currentPage by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ExpenseRecord?>(null) }
    var showForm by remember(openAddDialogInitially) {
        mutableStateOf(openAddDialogInitially).also {
            if (openAddDialogInitially) onConsumeInitialDialog()
        }
    }
    var deleteId by remember { mutableStateOf<String?>(null) }

    val today = DateUtils.todayIso()
    val monthPrefix = DateUtils.currentMonthPrefix()
    val yearPrefix = DateUtils.currentYearPrefix()

    val dailySum = expenses.filter { it.expenseDate == today }.sumOf { it.amountInr }
    val monthlySum = expenses.filter { it.expenseDate.startsWith(monthPrefix) }.sumOf { it.amountInr }
    val yearlySum = expenses.filter { it.expenseDate.startsWith(yearPrefix) }.sumOf { it.amountInr }
    val categoryBreakdown = remember(expenses) {
        expenses.groupBy { it.category }.map { (cat, list) -> cat to list.sumOf { it.amountInr } }.sortedByDescending { it.second }
    }

    val pageSize = 15
    val pageItems = expenses.drop(currentPage * pageSize).take(pageSize)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiStatCard("Today", DateUtils.formatInr(dailySum), "Daily total", Icons.Default.AccountBalanceWallet, modifier = Modifier.weight(1f))
                        KpiStatCard("This Month", DateUtils.formatInr(monthlySum), "Monthly total", Icons.Default.AccountBalanceWallet, modifier = Modifier.weight(1f))
                    }
                    KpiStatCard("This Year ($yearPrefix)", DateUtils.formatInr(yearlySum), "${expenses.size} total transactions", Icons.Default.AccountBalanceWallet, modifier = Modifier.fillMaxWidth())
                }
            }

            if (categoryBreakdown.isNotEmpty()) {
                item {
                    BreakdownProgressCard(
                        title = "Expenses by Category (INR)",
                        items = categoryBreakdown,
                        isCurrency = true
                    )
                }
            }

            if (pageItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "No farm expenses recorded",
                        subtitle = "Log feed, veterinary, medicine, vaccination, labour, and equipment expenses in INR.",
                        actionLabel = "Log First Expense",
                        onAction = { editing = null; showForm = true }
                    )
                }
            } else {
                items(pageItems, key = { it.id }) { exp ->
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
                                    StatusPill(exp.category, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                    StatusPill(exp.paymentMethod, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                    exp.relatedCowCode?.let {
                                        StatusPill(it, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(exp.description, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${DateUtils.formatDisplay(exp.expenseDate)} • ${DateUtils.formatInr(exp.amountInr)} ${exp.vendor?.let { "• $it" } ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(onClick = { editing = exp; showForm = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit expense")
                            }
                            IconButton(onClick = { deleteId = exp.id }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item { PaginationBar(currentPage, expenses.size, pageSize, { currentPage = it }) }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showForm) {
        ExpenseFormDialog(
            farmId = farmId,
            userId = userId,
            cows = cows,
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { rec, isEdit -> onSaveExpense(rec, isEdit) { showForm = false } }
        )
    }

    deleteId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete Expense?",
            message = "This removes the expense transaction.",
            onConfirm = { onDeleteExpense(id); deleteId = null },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun ExpenseFormDialog(
    farmId: String,
    userId: String,
    cows: List<Cow>,
    initial: ExpenseRecord?,
    onDismiss: () -> Unit,
    onSave: (ExpenseRecord, Boolean) -> Unit
) {
    val isEdit = initial != null
    var expenseDate by remember { mutableStateOf(initial?.expenseDate ?: DateUtils.todayIso()) }
    var category by remember { mutableStateOf(initial?.category ?: "Feed") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var amountStr by remember { mutableStateOf(if ((initial?.amountInr ?: 0.0) > 0) initial?.amountInr.toString() else "") }
    var relatedCowId by remember { mutableStateOf(initial?.relatedCowId ?: "") }
    var vendor by remember { mutableStateOf(initial?.vendor ?: "") }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: "Cash") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Edit Expense" else "Log Expense (INR)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DateInputField("Expense Date", expenseDate, { expenseDate = it })
                GauMitraDropdown("Category", category, DairyConstants.EXPENSE_CATEGORIES, { category = it })
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMsg = null },
                    label = { Text("Description *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("expense_description_input")
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; errorMsg = null },
                    label = { Text("Amount (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                GauMitraDropdown("Payment Method", paymentMethod, DairyConstants.PAYMENT_METHODS, { paymentMethod = it })
                if (cows.isNotEmpty()) {
                    val cowOpts = listOf("") + cows.map { it.id }
                    GauMitraDropdown(
                        label = "Related Cow (Optional)",
                        selectedValue = relatedCowId,
                        options = cowOpts,
                        onSelected = { relatedCowId = it },
                        optionLabel = { id ->
                            if (id.isBlank()) "None (Farm-wide)"
                            else cows.firstOrNull { it.id == id }?.let { "${it.cowCode} — ${it.name}" } ?: id
                        }
                    )
                }
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Vendor / Supplier") },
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
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (description.isBlank() || amt == null || amt < 0) {
                        errorMsg = "Enter a description and valid INR amount."
                        return@Button
                    }
                    val cow = cows.firstOrNull { it.id == relatedCowId }
                    onSave(
                        ExpenseRecord(
                            id = initial?.id ?: "",
                            userId = initial?.userId?.ifBlank { userId } ?: userId,
                            farmId = initial?.farmId?.ifBlank { farmId } ?: farmId,
                            expenseDate = expenseDate.trim(),
                            category = category,
                            description = description.trim(),
                            amountInr = amt,
                            relatedCowId = cow?.id,
                            relatedCowCode = cow?.cowCode,
                            vendor = vendor.trim().ifBlank { null },
                            paymentMethod = paymentMethod,
                            notes = notes.trim().ifBlank { null },
                            sampleData = initial?.sampleData ?: false,
                            createdAt = initial?.createdAt
                        ),
                        isEdit
                    )
                },
                modifier = Modifier.testTag("save_expense_button")
            ) {
                Text(if (isEdit) "Update" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
