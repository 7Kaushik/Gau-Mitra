package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AlertSeverity
import com.example.data.model.BreedingRecord
import com.example.data.model.CalvingRecord
import com.example.data.model.ComputedReminder
import com.example.data.model.Cow
import com.example.data.model.ExpenseRecord
import com.example.data.model.Farm
import com.example.data.model.FarmNotification
import com.example.data.model.FeedRecord
import com.example.data.model.HealthRecord
import com.example.data.model.MilkRecord
import com.example.data.model.RecentActivityItem
import com.example.data.model.SensorReading
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VaccinationDueBucket
import com.example.data.model.VaccinationRecord
import com.example.data.model.VaccineScheduleTemplate
import com.example.data.remote.DairyRepository
import com.example.data.remote.toUserFriendlyFirestoreMessage
import com.example.util.DateUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailyMilkSeriesPoint(
    val dateIso: String,
    val label: String,
    val morningLitres: Double,
    val eveningLitres: Double
) {
    val totalLitres: Double get() = morningLitres + eveningLitres
}

data class NamedValuePoint(
    val label: String,
    val value: Double,
    val secondaryValue: Double = 0.0
)

data class DashboardMetrics(
    val totalCows: Int = 0,
    val healthyCows: Int = 0,
    val attentionCows: Int = 0,
    val underTreatmentCows: Int = 0,
    val recoveringCows: Int = 0,
    val todayMilkTotal: Double = 0.0,
    val todayMorningMilk: Double = 0.0,
    val todayEveningMilk: Double = 0.0,
    val monthlyMilkTotal: Double = 0.0,
    val monthlyExpensesTotal: Double = 0.0,
    val upcomingVaccinationsCount: Int = 0,
    val dueTodayVaccinationsCount: Int = 0,
    val overdueVaccinationsCount: Int = 0,
    val dailyMilk7Days: List<DailyMilkSeriesPoint> = emptyList(),
    val weeklyMilk4Weeks: List<NamedValuePoint> = emptyList(),
    val monthlyMilk6Months: List<NamedValuePoint> = emptyList(),
    val upcomingVaccinationItems: List<VaccinationRecord> = emptyList(),
    val overdueVaccinationItems: List<VaccinationRecord> = emptyList(),
    val recentActivities: List<RecentActivityItem> = emptyList()
)

data class FarmSnapshotBundle(
    val userProfile: UserProfile? = null,
    val farm: Farm? = null,
    val cows: List<Cow> = emptyList(),
    val milkRecords: List<MilkRecord> = emptyList(),
    val vaccinations: List<VaccinationRecord> = emptyList(),
    val healthRecords: List<HealthRecord> = emptyList(),
    val breedingRecords: List<BreedingRecord> = emptyList(),
    val calvingRecords: List<CalvingRecord> = emptyList(),
    val feedRecords: List<FeedRecord> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val customNotifications: List<FarmNotification> = emptyList(),
    val dashboard: DashboardMetrics = DashboardMetrics(),
    val reminders: List<ComputedReminder> = emptyList()
)

sealed interface SnackbarMessage {
    val text: String
    data class Success(override val text: String) : SnackbarMessage
    data class Error(override val text: String) : SnackbarMessage
}

class DairyViewModel(
    private val repository: DairyRepository,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String
) : ViewModel() {

    private val _messages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName, userEmail)
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreCatch(tag: String, fallback: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(tag, fallback, root)
                emit(UiState.Error(root.toUserFriendlyFirestoreMessage(fallback)))
            }

    private val coreFarmFlow: Flow<Triple<UserProfile?, Farm?, List<Cow>>> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeFarms(currentUserId),
        repository.observeCows(currentUserId)
    ) { profile, farms, allCows ->
        val activeFarm = farms.firstOrNull { it.id == profile?.activeFarmId } ?: farms.firstOrNull()
        val farmId = activeFarm?.id
        val scopedCows = if (farmId == null) emptyList() else allCows.filter { it.farmId == farmId }
        Triple(profile, activeFarm, scopedCows)
    }

    private val productionFlow = combine(
        repository.observeMilkRecords(currentUserId),
        repository.observeVaccinations(currentUserId),
        repository.observeHealthRecords(currentUserId)
    ) { milk, vacs, health -> Triple(milk, vacs, health) }

    private val reproductionAndFinanceFlow = combine(
        repository.observeBreedingRecords(currentUserId),
        repository.observeCalvingRecords(currentUserId),
        repository.observeFeedRecords(currentUserId),
        repository.observeExpenses(currentUserId),
        repository.observeNotifications(currentUserId)
    ) { breeding, calving, feed, expenses, notifs ->
        Tuple5(breeding, calving, feed, expenses, notifs)
    }

    val farmState: StateFlow<UiState<FarmSnapshotBundle>> = combine(
        coreFarmFlow,
        productionFlow,
        reproductionAndFinanceFlow
    ) { (profile, farm, cows), (milkAll, vacsAll, healthAll), extra ->
        val farmId = farm?.id
        val milk = if (farmId == null) emptyList() else milkAll.filter { it.farmId == farmId }
        val vacs = if (farmId == null) emptyList() else vacsAll.filter { it.farmId == farmId }
        val health = if (farmId == null) emptyList() else healthAll.filter { it.farmId == farmId }
        val breeding = if (farmId == null) emptyList() else extra.first.filter { it.farmId == farmId }
        val calving = if (farmId == null) emptyList() else extra.second.filter { it.farmId == farmId }
        val feed = if (farmId == null) emptyList() else extra.third.filter { it.farmId == farmId }
        val expenses = if (farmId == null) emptyList() else extra.fourth.filter { it.farmId == farmId }
        val notifs = if (farmId == null) emptyList() else extra.fifth.filter { it.farmId == farmId }

        val leadDays = farm?.reminderLeadDays ?: listOf(7, 3, 1)
        val dashboard = computeDashboardMetrics(
            cows = cows,
            milk = milk,
            vaccinations = vacs,
            health = health,
            calving = calving,
            expenses = expenses,
            leadDays = leadDays
        )
        val reminders = computeReminders(
            vaccinations = vacs,
            breeding = breeding,
            health = health,
            customNotifications = notifs,
            leadDays = leadDays
        )

        FarmSnapshotBundle(
            userProfile = profile,
            farm = farm,
            cows = cows,
            milkRecords = milk,
            vaccinations = vacs,
            healthRecords = health,
            breedingRecords = breeding,
            calvingRecords = calving,
            feedRecords = feed,
            expenses = expenses,
            customNotifications = notifs,
            dashboard = dashboard,
            reminders = reminders
        )
    }
        .unwrapFirestoreCatch("DairyVM", "Failed to load farm records")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun nextCowCode(existingCows: List<Cow>): String {
        val maxNum = existingCows.mapNotNull { cow ->
            val match = Regex("GM(\\d+)", RegexOption.IGNORE_CASE).find(cow.cowCode.trim())
            match?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull() ?: 0
        val next = maxNum + 1
        return "GM" + next.toString().padStart(3, '0')
    }

    fun observeSensorReadingsForCow(cowDocId: String, farmId: String = ""): Flow<UiState<List<SensorReading>>> =
        repository.observeCowSensorReadings(currentUserId, cowDocId, farmId)
            .unwrapFirestoreCatch("DairyVM", "Failed to load ESP32 sensor readings")
            .onStart { emit(UiState.Loading) }

    fun saveFarmSettings(
        existingFarmId: String?,
        farmName: String,
        farmerName: String,
        address: String?,
        mobileNumber: String?,
        leadDays: List<Int>,
        vaccineSchedules: List<VaccineScheduleTemplate>,
        loadDemoData: Boolean = false
    ) {
        viewModelScope.launch {
            val res = repository.createOrUpdateFarm(
                existingFarmId = existingFarmId,
                farmName = farmName,
                farmerName = farmerName,
                address = address,
                mobileNumber = mobileNumber,
                reminderLeadDays = leadDays,
                vaccineSchedules = vaccineSchedules
            )
            res.onSuccess { farmId ->
                if (loadDemoData) {
                    val sampleRes = repository.loadSampleDemoData(farmId)
                    sampleRes.onSuccess {
                        _messages.tryEmit(SnackbarMessage.Success("Farm saved with sample cow GM001 (Lakshmi)"))
                    }.onFailure { e ->
                        _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Farm saved, sample load failed")))
                    }
                } else {
                    _messages.tryEmit(SnackbarMessage.Success("Farm profile saved"))
                }
            }.onFailure { e ->
                _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save farm")))
            }
        }
    }

    fun loadSampleData(farmId: String) {
        viewModelScope.launch {
            repository.loadSampleDemoData(farmId)
                .onSuccess { _messages.tryEmit(SnackbarMessage.Success("Sample farm data (GM001 Lakshmi) added")) }
                .onFailure { e -> _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to load sample data"))) }
        }
    }

    fun clearSampleData(farmId: String) {
        viewModelScope.launch {
            repository.clearSampleDemoData(farmId)
                .onSuccess { _messages.tryEmit(SnackbarMessage.Success("Sample data removed")) }
                .onFailure { e -> _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to remove sample data"))) }
        }
    }

    fun saveCow(cow: Cow, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCow(cow, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success(if (isEdit) "Cow ${cow.cowCode} updated" else "Cow ${cow.cowCode} registered with QR"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save cow")))
                }
        }
    }

    fun deleteCow(cow: Cow, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDocument("cows", cow.id)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Deleted ${cow.name} (${cow.cowCode})"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to delete cow")))
                }
        }
    }

    fun saveMilkRecord(record: MilkRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveMilkRecord(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Milk record saved (${DateUtils.formatLitres(record.morningLitres + record.eveningLitres)})"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save milk record")))
                }
        }
    }

    fun deleteMilkRecord(id: String) = deleteRecord("milkRecords", id, "Milk record deleted")

    fun saveVaccination(record: VaccinationRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveVaccination(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Vaccination record saved"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save vaccination")))
                }
        }
    }

    fun completeVaccination(id: String) {
        viewModelScope.launch {
            repository.markVaccinationCompleted(id)
                .onSuccess { _messages.tryEmit(SnackbarMessage.Success("Vaccination marked completed")) }
                .onFailure { e -> _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to update vaccination"))) }
        }
    }

    fun deleteVaccination(id: String) = deleteRecord("vaccinations", id, "Vaccination deleted")

    fun saveHealthRecord(record: HealthRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveHealthRecord(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Health record saved"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save health record")))
                }
        }
    }

    fun deleteHealthRecord(id: String) = deleteRecord("healthRecords", id, "Health record deleted")

    fun saveBreedingRecord(record: BreedingRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveBreedingRecord(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Breeding record saved"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save breeding record")))
                }
        }
    }

    fun deleteBreedingRecord(id: String) = deleteRecord("breedingRecords", id, "Breeding record deleted")

    fun saveCalvingRecord(
        record: CalvingRecord,
        motherBreed: String,
        createCalfProfile: Boolean,
        isEdit: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveCalvingRecord(record, motherBreed, createCalfProfile, isEdit)
                .onSuccess {
                    val msg = if (createCalfProfile) "Calving recorded & calf profile ${record.calfCode} created" else "Calving recorded"
                    _messages.tryEmit(SnackbarMessage.Success(msg))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save calving record")))
                }
        }
    }

    fun deleteCalvingRecord(id: String) = deleteRecord("calvingRecords", id, "Calving record deleted")

    fun saveFeedRecord(record: FeedRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveFeedRecord(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Feed log saved"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save feed log")))
                }
        }
    }

    fun deleteFeedRecord(id: String) = deleteRecord("feedRecords", id, "Feed record deleted")

    fun saveExpense(record: ExpenseRecord, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveExpense(record, isEdit)
                .onSuccess {
                    _messages.tryEmit(SnackbarMessage.Success("Expense saved"))
                    onDone()
                }
                .onFailure { e ->
                    _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save expense")))
                }
        }
    }

    fun deleteExpense(id: String) = deleteRecord("expenses", id, "Expense deleted")

    fun addCustomReminder(farmId: String, title: String, message: String, dueDate: String, cow: Cow?) {
        viewModelScope.launch {
            val notif = FarmNotification(
                userId = currentUserId,
                farmId = farmId,
                title = title,
                message = message,
                category = "Farm Reminder",
                dueDate = dueDate,
                readStatus = false,
                relatedCowId = cow?.id,
                relatedCowCode = cow?.cowCode
            )
            repository.saveCustomNotification(notif)
                .onSuccess { _messages.tryEmit(SnackbarMessage.Success("Reminder saved")) }
                .onFailure { e -> _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Failed to save reminder"))) }
        }
    }

    fun toggleReminderRead(id: String, read: Boolean) {
        viewModelScope.launch {
            repository.markNotificationRead(id, read)
        }
    }

    fun deleteReminder(id: String) = deleteRecord("notifications", id, "Reminder removed")

    private fun deleteRecord(collection: String, id: String, successMsg: String) {
        viewModelScope.launch {
            repository.deleteDocument(collection, id)
                .onSuccess { _messages.tryEmit(SnackbarMessage.Success(successMsg)) }
                .onFailure { e -> _messages.tryEmit(SnackbarMessage.Error(e.toUserFriendlyFirestoreMessage("Delete failed"))) }
        }
    }

    private fun computeDashboardMetrics(
        cows: List<Cow>,
        milk: List<MilkRecord>,
        vaccinations: List<VaccinationRecord>,
        health: List<HealthRecord>,
        calving: List<CalvingRecord>,
        expenses: List<ExpenseRecord>,
        leadDays: List<Int>
    ): DashboardMetrics {
        val today = DateUtils.todayIso()
        val monthPrefix = DateUtils.currentMonthPrefix()

        val healthyCount = cows.count { it.healthStatus == "Healthy" }
        val attentionCount = cows.count { it.healthStatus == "Attention Needed" }
        val treatmentCount = cows.count { it.healthStatus == "Under Treatment" }
        val recoveringCount = cows.count { it.healthStatus == "Recovering" }

        val todayRecords = milk.filter { it.recordDate == today }
        val todayMorning = todayRecords.sumOf { it.morningLitres }
        val todayEvening = todayRecords.sumOf { it.eveningLitres }
        val todayTotal = todayRecords.sumOf { it.totalLitres }
        val monthlyMilk = milk.filter { it.recordDate.startsWith(monthPrefix) }.sumOf { it.totalLitres }
        val monthlyExpenses = expenses.filter { it.expenseDate.startsWith(monthPrefix) }.sumOf { it.amountInr }

        val classifiedVacs = vaccinations.map { it to DateUtils.classifyVaccination(it.nextDueDate, it.completed, leadDays) }
        val upcomingVacs = classifiedVacs.filter { it.second == VaccinationDueBucket.UPCOMING || it.second == VaccinationDueBucket.DUE_TODAY }.map { it.first }
        val dueTodayCount = classifiedVacs.count { it.second == VaccinationDueBucket.DUE_TODAY }
        val overdueVacs = classifiedVacs.filter { it.second == VaccinationDueBucket.OVERDUE }.map { it.first }

        // Daily chart: last 7 days
        val daily7 = DateUtils.lastNDaysIso(7).map { dayIso ->
            val dayRecs = milk.filter { it.recordDate == dayIso }
            DailyMilkSeriesPoint(
                dateIso = dayIso,
                label = DateUtils.formatShortDay(dayIso),
                morningLitres = dayRecs.sumOf { it.morningLitres },
                eveningLitres = dayRecs.sumOf { it.eveningLitres }
            )
        }

        // Weekly chart: last 4 weeks
        val weekly4 = (3 downTo 0).map { weeksAgo ->
            val startDay = DateUtils.addDaysIso(today, -(weeksAgo * 7 + 6))
            val endDay = DateUtils.addDaysIso(today, -(weeksAgo * 7))
            val sum = milk.filter { it.recordDate in startDay..endDay }
            NamedValuePoint(
                label = if (weeksAgo == 0) "This Wk" else "W-${weeksAgo}",
                value = sum.sumOf { it.morningLitres },
                secondaryValue = sum.sumOf { it.eveningLitres }
            )
        }

        // Monthly chart: last 6 months
        val monthly6 = DateUtils.lastNMonthsPrefix(6).map { ym ->
            val sum = milk.filter { it.recordDate.startsWith(ym) }.sumOf { it.totalLitres }
            NamedValuePoint(
                label = DateUtils.formatMonthLabel(ym),
                value = sum
            )
        }

        // Recent activities
        val activities = mutableListOf<RecentActivityItem>()
        milk.take(5).forEach {
            activities.add(
                RecentActivityItem(
                    id = "m_${it.id}",
                    title = "Milk: ${it.cowName} (${it.cowCode})",
                    subtitle = "${DateUtils.formatLitres(it.totalLitres)} (M: ${it.morningLitres}L, E: ${it.eveningLitres}L)",
                    category = "Milk",
                    dateStr = it.recordDate,
                    sortTimeMs = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        health.take(4).forEach {
            activities.add(
                RecentActivityItem(
                    id = "h_${it.id}",
                    title = "Health: ${it.cowName} (${it.cowCode})",
                    subtitle = "${it.healthProblem} • ${it.recoveryStatus}",
                    category = "Health",
                    dateStr = it.recordDate,
                    sortTimeMs = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        calving.take(3).forEach {
            activities.add(
                RecentActivityItem(
                    id = "c_${it.id}",
                    title = "Calving: ${it.calfName} (${it.calfCode})",
                    subtitle = "Mother ${it.motherCowCode} • ${it.birthCondition}",
                    category = "Calving",
                    dateStr = it.calvingDate,
                    sortTimeMs = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        expenses.take(4).forEach {
            activities.add(
                RecentActivityItem(
                    id = "e_${it.id}",
                    title = "Expense: ${it.category}",
                    subtitle = "${it.description} • ${DateUtils.formatInr(it.amountInr)}",
                    category = "Expense",
                    dateStr = it.expenseDate,
                    sortTimeMs = it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }

        return DashboardMetrics(
            totalCows = cows.size,
            healthyCows = healthyCount,
            attentionCows = attentionCount + treatmentCount + recoveringCount,
            underTreatmentCows = treatmentCount,
            recoveringCows = recoveringCount,
            todayMilkTotal = todayTotal,
            todayMorningMilk = todayMorning,
            todayEveningMilk = todayEvening,
            monthlyMilkTotal = monthlyMilk,
            monthlyExpensesTotal = monthlyExpenses,
            upcomingVaccinationsCount = upcomingVacs.size,
            dueTodayVaccinationsCount = dueTodayCount,
            overdueVaccinationsCount = overdueVacs.size,
            dailyMilk7Days = daily7,
            weeklyMilk4Weeks = weekly4,
            monthlyMilk6Months = monthly6,
            upcomingVaccinationItems = upcomingVacs,
            overdueVaccinationItems = overdueVacs,
            recentActivities = activities.sortedWith(
                compareByDescending<RecentActivityItem> { it.dateStr }.thenByDescending { it.sortTimeMs }
            ).take(10)
        )
    }

    private fun computeReminders(
        vaccinations: List<VaccinationRecord>,
        breeding: List<BreedingRecord>,
        health: List<HealthRecord>,
        customNotifications: List<FarmNotification>,
        leadDays: List<Int>
    ): List<ComputedReminder> {
        val today = DateUtils.todayIso()
        val list = mutableListOf<ComputedReminder>()

        vaccinations.filter { !it.completed }.forEach { v ->
            val bucket = DateUtils.classifyVaccination(v.nextDueDate, false, leadDays)
            when (bucket) {
                VaccinationDueBucket.OVERDUE -> list.add(
                    ComputedReminder(
                        id = "vac_${v.id}",
                        title = "Overdue Vaccine: ${v.vaccineName}",
                        message = "${v.cowName} (${v.cowCode}) was due on ${DateUtils.formatDisplay(v.nextDueDate)}",
                        category = "Overdue Vaccination",
                        dueDate = v.nextDueDate,
                        severity = AlertSeverity.CRITICAL,
                        cowId = v.cowId,
                        cowCode = v.cowCode
                    )
                )
                VaccinationDueBucket.DUE_TODAY -> list.add(
                    ComputedReminder(
                        id = "vac_${v.id}",
                        title = "Due Today: ${v.vaccineName}",
                        message = "${v.cowName} (${v.cowCode}) vaccination is due today.",
                        category = "Vaccination Due",
                        dueDate = v.nextDueDate,
                        severity = AlertSeverity.WARNING,
                        cowId = v.cowId,
                        cowCode = v.cowCode
                    )
                )
                VaccinationDueBucket.UPCOMING -> list.add(
                    ComputedReminder(
                        id = "vac_${v.id}",
                        title = "Upcoming Vaccine: ${v.vaccineName}",
                        message = "${v.cowName} (${v.cowCode}) due on ${DateUtils.formatDisplay(v.nextDueDate)}",
                        category = "Vaccination Due",
                        dueDate = v.nextDueDate,
                        severity = AlertSeverity.INFO,
                        cowId = v.cowId,
                        cowCode = v.cowCode
                    )
                )
                else -> Unit
            }
        }

        // Upcoming calving reminders (expected within 14 days or overdue)
        breeding.filter { it.pregnancyResult == "Positive" && !it.expectedCalvingDate.isNullOrBlank() }.forEach { b ->
            val calvingDate = b.expectedCalvingDate!!
            val diff = DateUtils.daysBetween(today, calvingDate)
            if (diff != null && diff <= 14L) {
                list.add(
                    ComputedReminder(
                        id = "calv_${b.id}",
                        title = if (diff < 0) "Calving Overdue: ${b.cowName}" else "Upcoming Calving: ${b.cowName}",
                        message = "${b.cowName} (${b.cowCode}) expected calving ${DateUtils.formatDisplay(calvingDate)}",
                        category = "Upcoming Calving",
                        dueDate = calvingDate,
                        severity = if (diff <= 3L) AlertSeverity.WARNING else AlertSeverity.INFO,
                        cowId = b.cowId,
                        cowCode = b.cowCode
                    )
                )
            }
        }

        // Pending health follow-up
        health.filter { it.recoveryStatus != "Recovered" }.forEach { h ->
            list.add(
                ComputedReminder(
                    id = "hlth_${h.id}",
                    title = "Health Follow-up: ${h.cowName} (${h.cowCode})",
                    message = "${h.healthProblem} — status: ${h.recoveryStatus}",
                    category = "Health Follow-up",
                    dueDate = h.treatmentEndDate?.takeIf { it.isNotBlank() } ?: h.recordDate,
                    severity = if (h.recoveryStatus == "Critical") AlertSeverity.CRITICAL else AlertSeverity.WARNING,
                    cowId = h.cowId,
                    cowCode = h.cowCode
                )
            )
        }

        // Persistent custom reminders
        customNotifications.forEach { n ->
            val diff = DateUtils.daysBetween(today, n.dueDate)
            list.add(
                ComputedReminder(
                    id = n.id,
                    title = n.title,
                    message = n.message,
                    category = n.category,
                    dueDate = n.dueDate,
                    severity = if (diff != null && diff < 0 && !n.readStatus) AlertSeverity.WARNING else AlertSeverity.INFO,
                    cowId = n.relatedCowId,
                    cowCode = n.relatedCowCode,
                    isCustomPersistent = true,
                    isRead = n.readStatus
                )
            )
        }

        return list.sortedWith(
            compareBy<ComputedReminder> { it.isRead }
                .thenBy {
                    when (it.severity) {
                        AlertSeverity.CRITICAL -> 0
                        AlertSeverity.WARNING -> 1
                        AlertSeverity.INFO -> 2
                    }
                }
                .thenBy { it.dueDate }
        )
    }

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )
}
