package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class VaccineScheduleTemplate(
    val name: String = "",
    val category: String = "",
    val intervalDays: Int = 180
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val mobileNumber: String? = null,
    val activeFarmId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Farm(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val farmerName: String = "",
    val address: String? = null,
    val mobileNumber: String? = null,
    val reminderLeadDays: List<Int> = listOf(7, 3, 1),
    val vaccineSchedules: List<VaccineScheduleTemplate> = defaultVaccineSchedules(),
    val sampleDataLoaded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun defaultVaccineSchedules(): List<VaccineScheduleTemplate> = listOf(
    VaccineScheduleTemplate("Foot & Mouth Disease (FMD)", "FMD", 180),
    VaccineScheduleTemplate("Hemorrhagic Septicemia (HS)", "HS", 365),
    VaccineScheduleTemplate("Black Quarter (BQ)", "BQ", 365),
    VaccineScheduleTemplate("Brucellosis", "Brucellosis", 365),
    VaccineScheduleTemplate("Lumpy Skin Disease (LSD)", "Lumpy Skin", 365),
    VaccineScheduleTemplate("Broad-Spectrum Deworming", "Deworming", 90)
)

@Keep
@IgnoreExtraProperties
data class LatestSensorReading(
    val deviceId: String = "",
    val temperature: Double = 0.0,
    val humidity: Double = 0.0,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val activityScore: Double = 0.0,
    val activityStatus: String = "NORMAL",
    val recordedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SensorReading(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowId: String = "",
    val cowDocId: String = "",
    val cowCode: String = "",
    val deviceId: String = "",
    val temperature: Double = 0.0,
    val humidity: Double = 0.0,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val activityScore: Double = 0.0,
    val activityStatus: String = "NORMAL",
    val recordedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Cow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowCode: String = "",
    val name: String = "",
    val breed: String = "Gir",
    val ageOrDob: String? = null,
    val gender: String = "Female",
    val weightKg: Double = 0.0,
    val colorMarks: String? = null,
    val dateAcquired: String? = null,
    val sourceOfPurchase: String? = null,
    val purchasePrice: Double = 0.0,
    val lactationNumber: Int = 0,
    val pregnancyStatus: String = "Not Pregnant",
    val healthStatus: String = "Healthy",
    val motherCowId: String? = null,
    val motherCowCode: String? = null,
    val photoBase64: String? = null,
    val notes: String? = null,
    val assignedDeviceId: String? = null,
    val latestSensorReading: LatestSensorReading? = null,
    val lastSeen: Timestamp? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MilkRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowId: String = "",
    val cowCode: String = "",
    val cowName: String = "",
    val recordDate: String = "",
    val morningLitres: Double = 0.0,
    val eveningLitres: Double = 0.0,
    val totalLitres: Double = 0.0,
    val notes: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaccinationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowId: String = "",
    val cowCode: String = "",
    val cowName: String = "",
    val vaccineName: String = "",
    val category: String = "",
    val dateAdministered: String = "",
    val nextDueDate: String = "",
    val veterinarian: String? = null,
    val batchNumber: String? = null,
    val attachmentLabel: String? = null,
    val notes: String? = null,
    val completed: Boolean = false,
    val completedDate: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HealthRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowId: String = "",
    val cowCode: String = "",
    val cowName: String = "",
    val recordDate: String = "",
    val symptoms: String = "",
    val healthProblem: String = "",
    val diagnosis: String? = null,
    val treatment: String? = null,
    val medicineName: String? = null,
    val dosage: String? = null,
    val veterinarian: String? = null,
    val treatmentStartDate: String? = null,
    val treatmentEndDate: String? = null,
    val recoveryStatus: String = "Ongoing",
    val notes: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BreedingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val cowId: String = "",
    val cowCode: String = "",
    val cowName: String = "",
    val heatDetectionDate: String? = null,
    val inseminationDate: String? = null,
    val inseminationMethod: String = "AI",
    val bullOrSemenId: String? = null,
    val veterinarian: String? = null,
    val pregnancyExamDate: String? = null,
    val pregnancyResult: String = "Pending",
    val expectedCalvingDate: String? = null,
    val notes: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalvingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val motherCowId: String = "",
    val motherCowCode: String = "",
    val motherCowName: String = "",
    val calvingDate: String = "",
    val calfName: String = "",
    val calfGender: String = "Female",
    val calfCode: String = "",
    val birthWeightKg: Double = 0.0,
    val birthCondition: String = "Healthy",
    val deliveryNotes: String? = null,
    val veterinarian: String? = null,
    val observations: String? = null,
    val calfProfileCreated: Boolean = false,
    val calfCowDocId: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val feedName: String = "",
    val category: String = "Green Fodder",
    val quantity: Double = 0.0,
    val unit: String = "kg",
    val costInr: Double = 0.0,
    val feedingDate: String = "",
    val targetGroup: String = "All Herd",
    val cowId: String? = null,
    val cowCode: String? = null,
    val notes: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val expenseDate: String = "",
    val category: String = "Feed",
    val description: String = "",
    val amountInr: Double = 0.0,
    val relatedCowId: String? = null,
    val relatedCowCode: String? = null,
    val vendor: String? = null,
    val paymentMethod: String = "Cash",
    val notes: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FarmNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "Reminder",
    val dueDate: String = "",
    val readStatus: Boolean = false,
    val relatedCowId: String? = null,
    val relatedCowCode: String? = null,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class VaccinationDueBucket {
    UPCOMING, DUE_TODAY, OVERDUE, COMPLETED, SCHEDULED_LATER
}

enum class AlertSeverity {
    CRITICAL, WARNING, INFO
}

data class ComputedReminder(
    val id: String,
    val title: String,
    val message: String,
    val category: String,
    val dueDate: String,
    val severity: AlertSeverity,
    val cowId: String? = null,
    val cowCode: String? = null,
    val isCustomPersistent: Boolean = false,
    val isRead: Boolean = false
)

data class RecentActivityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val dateStr: String,
    val sortTimeMs: Long
)

object DairyConstants {
    val BREEDS = listOf("Gir", "Sahiwal", "Red Sindhi", "Tharparkar", "HF", "Jersey", "Murrah", "Crossbred", "Other")
    val GENDERS = listOf("Female", "Male")
    val HEALTH_STATUSES = listOf("Healthy", "Attention Needed", "Under Treatment", "Recovering")
    val PREGNANCY_STATUSES = listOf("Not Pregnant", "Pregnant", "Dry", "Heifer", "N/A")
    val VACCINE_CATEGORIES = listOf("FMD", "HS", "BQ", "Brucellosis", "Lumpy Skin", "Rabies", "Deworming", "Other")
    val RECOVERY_STATUSES = listOf("Ongoing", "Recovering", "Recovered", "Critical")
    val INSEMINATION_METHODS = listOf("AI", "Natural")
    val PREGNANCY_RESULTS = listOf("Pending", "Positive", "Negative")
    val BIRTH_CONDITIONS = listOf("Healthy", "Weak", "Assisted", "Stillborn")
    val FEED_CATEGORIES = listOf("Green Fodder", "Dry Fodder", "Concentrate", "Mineral Mix", "Silage", "Supplement")
    val FEED_UNITS = listOf("kg", "quintal", "ton", "litre", "bag")
    val FEED_GROUPS = listOf("All Herd", "Milking Cows", "Dry Cows", "Calves", "Specific Cow")
    val EXPENSE_CATEGORIES = listOf("Feed", "Veterinary", "Medicines", "Vaccination", "Labour", "Equipment", "Other")
    val PAYMENT_METHODS = listOf("Cash", "UPI", "Bank Transfer", "Credit")
}
