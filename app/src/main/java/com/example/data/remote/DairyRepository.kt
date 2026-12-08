package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.BreedingRecord
import com.example.data.model.CalvingRecord
import com.example.data.model.Cow
import com.example.data.model.ExpenseRecord
import com.example.data.model.Farm
import com.example.data.model.FarmNotification
import com.example.data.model.FeedRecord
import com.example.data.model.HealthRecord
import com.example.data.model.MilkRecord
import com.example.data.model.SensorReading
import com.example.data.model.UserProfile
import com.example.data.model.VaccinationRecord
import com.example.data.model.VaccineScheduleTemplate
import com.example.data.model.defaultVaccineSchedules
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DairyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private inline fun <reified T> observeUserCollection(
        collection: String,
        uid: String
    ): Flow<List<T>> = flow {
        emit(Unit)
    }.let {
        db.collection(collection)
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logStreamError(error, uid, OperationType.LIST, collection)
                throw error
            }
    }

    private fun logStreamError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                logStreamError(error, uid, OperationType.GET, "users/$uid")
                throw error
            }

    fun observeFarms(uid: String): Flow<List<Farm>> =
        db.collection("farms")
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Farm::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logStreamError(error, uid, OperationType.LIST, "farms")
                throw error
            }

    fun observeCows(uid: String): Flow<List<Cow>> =
        observeUserCollection<Cow>("cows", uid)
            .map { list -> list.sortedBy { it.cowCode } }

    fun observeCowSensorReadings(
        uid: String,
        cowDocId: String,
        farmId: String = ""
    ): Flow<List<SensorReading>> =
        db.collection("cows")
            .document(cowDocId)
            .collection("sensorReadings")
            .orderBy("recordedAt", Query.Direction.DESCENDING)
            .limit(48)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { it.toSafeSensorReading() }
                    .filter { reading ->
                        (reading.userId.isBlank() || reading.userId == uid) &&
                            (farmId.isBlank() || reading.farmId.isBlank() || reading.farmId == farmId)
                    }
                    .sortedByDescending { it.recordedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                logStreamError(error, uid, OperationType.LIST, "cows/$cowDocId/sensorReadings")
                throw error
            }

    private fun DocumentSnapshot.toSafeSensorReading(): SensorReading? {
        if (!exists()) return null
        val rawRecordedAt = get("recordedAt")
        val recordedAtTs: Timestamp? = when (rawRecordedAt) {
            is Timestamp -> rawRecordedAt
            is java.util.Date -> Timestamp(rawRecordedAt)
            is Number -> {
                val ms = rawRecordedAt.toLong()
                val sec = ms / 1000L
                val nano = ((ms % 1000L) * 1_000_000L).toInt().coerceIn(0, 999_999_999)
                Timestamp(sec, nano)
            }
            is String -> DateUtils.parseIsoTimestampMillis(rawRecordedAt)?.let { ms ->
                val sec = ms / 1000L
                val nano = ((ms % 1000L) * 1_000_000L).toInt().coerceIn(0, 999_999_999)
                Timestamp(sec, nano)
            }
            else -> null
        }
        return SensorReading(
            id = id,
            userId = getString("userId") ?: "",
            farmId = getString("farmId") ?: "",
            cowId = getString("cowId") ?: "",
            cowDocId = getString("cowDocId") ?: "",
            cowCode = getString("cowCode") ?: "",
            deviceId = getString("deviceId") ?: "",
            temperature = (get("temperature") as? Number)?.toDouble() ?: 0.0,
            humidity = (get("humidity") as? Number)?.toDouble() ?: 0.0,
            x = (get("x") as? Number)?.toDouble() ?: 0.0,
            y = (get("y") as? Number)?.toDouble() ?: 0.0,
            z = (get("z") as? Number)?.toDouble() ?: 0.0,
            activityScore = (get("activityScore") as? Number)?.toDouble() ?: 0.0,
            activityStatus = getString("activityStatus")?.takeIf { it.isNotBlank() } ?: "NORMAL",
            recordedAt = recordedAtTs
        )
    }

    fun observeMilkRecords(uid: String): Flow<List<MilkRecord>> =
        observeUserCollection<MilkRecord>("milkRecords", uid)
            .map { list -> list.sortedByDescending { it.recordDate } }

    fun observeVaccinations(uid: String): Flow<List<VaccinationRecord>> =
        observeUserCollection<VaccinationRecord>("vaccinations", uid)
            .map { list -> list.sortedBy { it.nextDueDate } }

    fun observeHealthRecords(uid: String): Flow<List<HealthRecord>> =
        observeUserCollection<HealthRecord>("healthRecords", uid)
            .map { list -> list.sortedByDescending { it.recordDate } }

    fun observeBreedingRecords(uid: String): Flow<List<BreedingRecord>> =
        observeUserCollection<BreedingRecord>("breedingRecords", uid)
            .map { list -> list.sortedByDescending { it.inseminationDate ?: it.heatDetectionDate ?: "" } }

    fun observeCalvingRecords(uid: String): Flow<List<CalvingRecord>> =
        observeUserCollection<CalvingRecord>("calvingRecords", uid)
            .map { list -> list.sortedByDescending { it.calvingDate } }

    fun observeFeedRecords(uid: String): Flow<List<FeedRecord>> =
        observeUserCollection<FeedRecord>("feedRecords", uid)
            .map { list -> list.sortedByDescending { it.feedingDate } }

    fun observeExpenses(uid: String): Flow<List<ExpenseRecord>> =
        observeUserCollection<ExpenseRecord>("expenses", uid)
            .map { list -> list.sortedByDescending { it.expenseDate } }

    fun observeNotifications(uid: String): Flow<List<FarmNotification>> =
        observeUserCollection<FarmNotification>("notifications", uid)
            .map { list -> list.sortedBy { it.dueDate } }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Farmer" }.take(100)
                val safeEmail = email.trim().ifBlank { "farmer@gaumitra.app" }.take(200)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateFarm(
        existingFarmId: String?,
        farmName: String,
        farmerName: String,
        address: String?,
        mobileNumber: String?,
        reminderLeadDays: List<Int> = listOf(7, 3, 1),
        vaccineSchedules: List<VaccineScheduleTemplate> = defaultVaccineSchedules()
    ): Result<String> {
        var path = "farms"
        return try {
            val uid = requireUserId()
            val cleanName = farmName.trim().take(120)
            val cleanFarmer = farmerName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Farm name is required" }
            require(cleanFarmer.isNotEmpty()) { "Farmer name is required" }

            val scheduleMaps = vaccineSchedules.take(30).map {
                mapOf(
                    "name" to it.name.take(100),
                    "category" to it.category.take(50),
                    "intervalDays" to it.intervalDays
                )
            }
            val cleanLeads = reminderLeadDays.distinct().sortedDescending().take(10)

            val farmId = if (existingFarmId.isNullOrBlank()) {
                val ref = db.collection("farms").document()
                path = ref.path
                val payload = mutableMapOf<String, Any>(
                    "ownerId" to uid,
                    "name" to cleanName,
                    "farmerName" to cleanFarmer,
                    "reminderLeadDays" to cleanLeads,
                    "vaccineSchedules" to scheduleMaps,
                    "sampleDataLoaded" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                address?.trim()?.takeIf { it.isNotEmpty() }?.let { payload["address"] = it.take(300) }
                mobileNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { payload["mobileNumber"] = it.take(25) }
                ref.set(payload).await()
                ref.id
            } else {
                val ref = db.collection("farms").document(existingFarmId)
                path = ref.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "farmerName" to cleanFarmer,
                    "reminderLeadDays" to cleanLeads,
                    "vaccineSchedules" to scheduleMaps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updates["address"] = (address?.trim() ?: "").take(300)
                updates["mobileNumber"] = (mobileNumber?.trim() ?: "").take(25)
                ref.update(updates).await()
                existingFarmId
            }

            // Sync user profile mobile & activeFarmId
            val userRef = db.collection("users").document(uid)
            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanFarmer,
                "activeFarmId" to farmId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            mobileNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                userUpdates["mobileNumber"] = it.take(25)
            }
            userRef.update(userUpdates).await()

            Result.success(farmId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCow(cow: Cow, isEdit: Boolean): Result<String> {
        var path = "cows"
        return try {
            val uid = requireUserId()
            require(cow.farmId.isNotBlank()) { "Farm ID is missing" }
            require(cow.cowCode.trim().isNotEmpty()) { "Cow ID is required" }
            require(cow.name.trim().isNotEmpty()) { "Cow name is required" }

            if (!isEdit || cow.id.isBlank()) {
                val ref = db.collection("cows").document()
                path = ref.path
                val payload = buildCowMap(cow, uid, includeImmutable = true)
                ref.set(payload).await()
                Result.success(ref.id)
            } else {
                val ref = db.collection("cows").document(cow.id)
                path = ref.path
                val updates = buildCowMap(cow, uid, includeImmutable = false)
                ref.update(updates).await()
                Result.success(cow.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun buildCowMap(cow: Cow, uid: String, includeImmutable: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "cowCode" to cow.cowCode.trim().take(30),
            "name" to cow.name.trim().take(100),
            "breed" to cow.breed.trim().ifBlank { "Gir" }.take(60),
            "gender" to cow.gender,
            "weightKg" to cow.weightKg.coerceIn(0.0, 2500.0),
            "purchasePrice" to cow.purchasePrice.coerceAtLeast(0.0),
            "lactationNumber" to cow.lactationNumber.coerceIn(0, 30),
            "pregnancyStatus" to cow.pregnancyStatus,
            "healthStatus" to cow.healthStatus,
            "sampleData" to cow.sampleData,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeImmutable) {
            map["userId"] = uid
            map["farmId"] = cow.farmId
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        cow.ageOrDob?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["ageOrDob"] = it.take(60) }
        cow.colorMarks?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["colorMarks"] = it.take(200) }
        cow.dateAcquired?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["dateAcquired"] = it.take(30) }
        cow.sourceOfPurchase?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["sourceOfPurchase"] = it.take(120) }
        cow.motherCowId?.trim()?.takeIf { it.isNotEmpty() }?.let { map["motherCowId"] = it.take(128) }
        cow.motherCowCode?.trim()?.takeIf { it.isNotEmpty() }?.let { map["motherCowCode"] = it.take(30) }
        cow.photoBase64?.takeIf { it.isNotEmpty() && it.length <= 150_000 }?.let { map["photoBase64"] = it }
        cow.notes?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["notes"] = it.take(1000) }
        cow.assignedDeviceId?.trim()?.takeIf { it.isNotEmpty() || !includeImmutable }?.let { map["assignedDeviceId"] = it.take(64) }
        return map
    }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> {
        val path = "$collection/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            db.collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMilkRecord(record: MilkRecord, isEdit: Boolean): Result<Unit> {
        var path = "milkRecords"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank() && record.cowId.isNotBlank()) { "Select a cow first" }
            val morning = record.morningLitres.coerceIn(0.0, 200.0)
            val evening = record.eveningLitres.coerceIn(0.0, 200.0)
            val total = morning + evening

            val payload = mutableMapOf<String, Any>(
                "cowId" to record.cowId,
                "cowCode" to record.cowCode.take(30),
                "cowName" to record.cowName.take(100),
                "recordDate" to record.recordDate.take(20),
                "morningLitres" to morning,
                "eveningLitres" to evening,
                "totalLitres" to total,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(500) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("milkRecords").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("milkRecords").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveVaccination(record: VaccinationRecord, isEdit: Boolean): Result<Unit> {
        var path = "vaccinations"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank() && record.cowId.isNotBlank()) { "Select a cow first" }
            require(record.vaccineName.trim().isNotEmpty()) { "Vaccine name is required" }

            val payload = mutableMapOf<String, Any>(
                "cowId" to record.cowId,
                "cowCode" to record.cowCode.take(30),
                "cowName" to record.cowName.take(100),
                "vaccineName" to record.vaccineName.trim().take(120),
                "category" to record.category.trim().ifBlank { "Other" }.take(60),
                "dateAdministered" to record.dateAdministered.take(20),
                "nextDueDate" to record.nextDueDate.take(20),
                "completed" to record.completed,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.veterinarian?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["veterinarian"] = it.take(100) }
            record.batchNumber?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["batchNumber"] = it.take(60) }
            record.attachmentLabel?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["attachmentLabel"] = it.take(200) }
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(500) }
            record.completedDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["completedDate"] = it.take(20) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("vaccinations").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("vaccinations").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markVaccinationCompleted(vaccinationId: String): Result<Unit> {
        val path = "vaccinations/$vaccinationId"
        return try {
            requireUserId()
            db.collection("vaccinations").document(vaccinationId).update(
                mapOf(
                    "completed" to true,
                    "completedDate" to DateUtils.todayIso(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveHealthRecord(record: HealthRecord, isEdit: Boolean): Result<Unit> {
        var path = "healthRecords"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank() && record.cowId.isNotBlank()) { "Select a cow first" }
            require(record.healthProblem.trim().isNotEmpty()) { "Health problem is required" }

            val payload = mutableMapOf<String, Any>(
                "cowId" to record.cowId,
                "cowCode" to record.cowCode.take(30),
                "cowName" to record.cowName.take(100),
                "recordDate" to record.recordDate.take(20),
                "symptoms" to record.symptoms.trim().take(500),
                "healthProblem" to record.healthProblem.trim().take(200),
                "recoveryStatus" to record.recoveryStatus,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.diagnosis?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["diagnosis"] = it.take(300) }
            record.treatment?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["treatment"] = it.take(400) }
            record.medicineName?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["medicineName"] = it.take(150) }
            record.dosage?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["dosage"] = it.take(100) }
            record.veterinarian?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["veterinarian"] = it.take(100) }
            record.treatmentStartDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["treatmentStartDate"] = it.take(20) }
            record.treatmentEndDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["treatmentEndDate"] = it.take(20) }
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(1000) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("healthRecords").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("healthRecords").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBreedingRecord(record: BreedingRecord, isEdit: Boolean): Result<Unit> {
        var path = "breedingRecords"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank() && record.cowId.isNotBlank()) { "Select a cow first" }

            val payload = mutableMapOf<String, Any>(
                "cowId" to record.cowId,
                "cowCode" to record.cowCode.take(30),
                "cowName" to record.cowName.take(100),
                "inseminationMethod" to record.inseminationMethod,
                "pregnancyResult" to record.pregnancyResult,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.heatDetectionDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["heatDetectionDate"] = it.take(20) }
            record.inseminationDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["inseminationDate"] = it.take(20) }
            record.bullOrSemenId?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["bullOrSemenId"] = it.take(100) }
            record.veterinarian?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["veterinarian"] = it.take(100) }
            record.pregnancyExamDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["pregnancyExamDate"] = it.take(20) }
            record.expectedCalvingDate?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["expectedCalvingDate"] = it.take(20) }
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(1000) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("breedingRecords").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("breedingRecords").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCalvingRecord(
        record: CalvingRecord,
        motherBreed: String,
        createCalfProfile: Boolean,
        isEdit: Boolean
    ): Result<Unit> {
        var path = "calvingRecords"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank() && record.motherCowId.isNotBlank()) { "Select mother cow" }
            require(record.calfName.trim().isNotEmpty()) { "Calf name is required" }
            require(record.calfCode.trim().isNotEmpty()) { "Calf ID is required" }

            var calfDocId = record.calfCowDocId
            var createdProfileFlag = record.calfProfileCreated

            if (createCalfProfile && calfDocId.isNullOrBlank()) {
                val calfCow = Cow(
                    userId = uid,
                    farmId = record.farmId,
                    cowCode = record.calfCode.trim(),
                    name = record.calfName.trim(),
                    breed = motherBreed.ifBlank { "Gir" },
                    ageOrDob = record.calvingDate,
                    gender = record.calfGender,
                    weightKg = record.birthWeightKg.coerceAtLeast(0.0),
                    dateAcquired = record.calvingDate,
                    sourceOfPurchase = "Farm Born (${record.motherCowCode})",
                    purchasePrice = 0.0,
                    lactationNumber = 0,
                    pregnancyStatus = if (record.calfGender == "Female") "Heifer" else "N/A",
                    healthStatus = if (record.birthCondition == "Healthy") "Healthy" else "Attention Needed",
                    motherCowId = record.motherCowId,
                    motherCowCode = record.motherCowCode,
                    notes = "Born on ${record.calvingDate} (${record.birthCondition})",
                    sampleData = record.sampleData
                )
                val cowResult = saveCow(calfCow, isEdit = false)
                if (cowResult.isSuccess) {
                    calfDocId = cowResult.getOrNull()
                    createdProfileFlag = true
                }
            }

            val payload = mutableMapOf<String, Any>(
                "motherCowId" to record.motherCowId,
                "motherCowCode" to record.motherCowCode.take(30),
                "motherCowName" to record.motherCowName.take(100),
                "calvingDate" to record.calvingDate.take(20),
                "calfName" to record.calfName.trim().take(100),
                "calfGender" to record.calfGender,
                "calfCode" to record.calfCode.trim().take(30),
                "birthWeightKg" to record.birthWeightKg.coerceIn(0.0, 200.0),
                "birthCondition" to record.birthCondition,
                "calfProfileCreated" to createdProfileFlag,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            calfDocId?.takeIf { it.isNotEmpty() }?.let { payload["calfCowDocId"] = it }
            record.deliveryNotes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["deliveryNotes"] = it.take(500) }
            record.veterinarian?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["veterinarian"] = it.take(100) }
            record.observations?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["observations"] = it.take(1000) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("calvingRecords").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("calvingRecords").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFeedRecord(record: FeedRecord, isEdit: Boolean): Result<Unit> {
        var path = "feedRecords"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank()) { "Farm ID missing" }
            require(record.feedName.trim().isNotEmpty()) { "Feed name is required" }

            val payload = mutableMapOf<String, Any>(
                "feedName" to record.feedName.trim().take(120),
                "category" to record.category.take(60),
                "quantity" to record.quantity.coerceAtLeast(0.0),
                "unit" to record.unit.take(30),
                "costInr" to record.costInr.coerceAtLeast(0.0),
                "feedingDate" to record.feedingDate.take(20),
                "targetGroup" to record.targetGroup.take(100),
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.cowId?.takeIf { it.isNotEmpty() }?.let { payload["cowId"] = it.take(128) }
            record.cowCode?.takeIf { it.isNotEmpty() }?.let { payload["cowCode"] = it.take(30) }
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(500) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("feedRecords").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("feedRecords").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExpense(record: ExpenseRecord, isEdit: Boolean): Result<Unit> {
        var path = "expenses"
        return try {
            val uid = requireUserId()
            require(record.farmId.isNotBlank()) { "Farm ID missing" }
            require(record.description.trim().isNotEmpty()) { "Description is required" }

            val payload = mutableMapOf<String, Any>(
                "expenseDate" to record.expenseDate.take(20),
                "category" to record.category,
                "description" to record.description.trim().take(250),
                "amountInr" to record.amountInr.coerceAtLeast(0.0),
                "paymentMethod" to record.paymentMethod,
                "sampleData" to record.sampleData,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.relatedCowId?.takeIf { it.isNotEmpty() }?.let { payload["relatedCowId"] = it.take(128) }
            record.relatedCowCode?.takeIf { it.isNotEmpty() }?.let { payload["relatedCowCode"] = it.take(30) }
            record.vendor?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["vendor"] = it.take(120) }
            record.notes?.trim()?.takeIf { it.isNotEmpty() || isEdit }?.let { payload["notes"] = it.take(500) }

            if (!isEdit || record.id.isBlank()) {
                val ref = db.collection("expenses").document()
                path = ref.path
                payload["userId"] = uid
                payload["farmId"] = record.farmId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                val ref = db.collection("expenses").document(record.id)
                path = ref.path
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomNotification(notification: FarmNotification): Result<Unit> {
        var path = "notifications"
        return try {
            val uid = requireUserId()
            require(notification.farmId.isNotBlank()) { "Farm ID missing" }
            require(notification.title.trim().isNotEmpty()) { "Reminder title is required" }

            val ref = db.collection("notifications").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "farmId" to notification.farmId,
                "title" to notification.title.trim().take(150),
                "message" to notification.message.trim().ifBlank { notification.title.trim() }.take(500),
                "category" to notification.category.take(50),
                "dueDate" to notification.dueDate.take(20),
                "readStatus" to notification.readStatus,
                "sampleData" to notification.sampleData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notification.relatedCowId?.takeIf { it.isNotEmpty() }?.let { payload["relatedCowId"] = it.take(128) }
            notification.relatedCowCode?.takeIf { it.isNotEmpty() }?.let { payload["relatedCowCode"] = it.take(30) }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String, read: Boolean): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf(
                    "readStatus" to read,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun loadSampleDemoData(farmId: String): Result<Unit> {
        var path = "farms/$farmId"
        return try {
            val uid = requireUserId()
            val today = DateUtils.todayIso()

            // Create Sample Cow GM001 Lakshmi (Gir, 4 years, Healthy)
            val cowRef = db.collection("cows").document()
            path = cowRef.path
            val cowId = cowRef.id
            cowRef.set(
                mapOf(
                    "userId" to uid,
                    "farmId" to farmId,
                    "cowCode" to "GM001",
                    "name" to "Lakshmi",
                    "breed" to "Gir",
                    "ageOrDob" to "4 years",
                    "gender" to "Female",
                    "weightKg" to 425.0,
                    "colorMarks" to "Deep reddish-brown with white forehead crescent",
                    "dateAcquired" to DateUtils.addDaysIso(today, -365),
                    "sourceOfPurchase" to "Anand Dairy Cooperative (Sample)",
                    "purchasePrice" to 68000.0,
                    "lactationNumber" to 2,
                    "pregnancyStatus" to "Not Pregnant",
                    "healthStatus" to "Healthy",
                    "assignedDeviceId" to "GM-ESP32-001",
                    "notes" to "Sample cow record — edit or delete anytime.",
                    "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val batch = db.batch()

            // 7 days of sample milk records for Lakshmi
            val morningYields = listOf(7.2, 7.6, 7.4, 8.0, 7.8, 8.1, 8.2)
            val eveningYields = listOf(6.1, 6.4, 6.3, 6.8, 6.7, 6.9, 7.0)
            for (i in 0 until 7) {
                val d = DateUtils.addDaysIso(today, -(6 - i))
                val m = morningYields[i]
                val e = eveningYields[i]
                val milkRef = db.collection("milkRecords").document()
                batch.set(
                    milkRef,
                    mapOf(
                        "userId" to uid,
                        "farmId" to farmId,
                        "cowId" to cowId,
                        "cowCode" to "GM001",
                        "cowName" to "Lakshmi",
                        "recordDate" to d,
                        "morningLitres" to m,
                        "eveningLitres" to e,
                        "totalLitres" to (m + e),
                        "notes" to "Sample daily yield",
                        "sampleData" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Upcoming vaccination (due in 3 days)
            val vacUpcoming = db.collection("vaccinations").document()
            batch.set(
                vacUpcoming,
                mapOf(
                    "userId" to uid,
                    "farmId" to farmId,
                    "cowId" to cowId,
                    "cowCode" to "GM001",
                    "cowName" to "Lakshmi",
                    "vaccineName" to "Foot & Mouth Disease (FMD) Booster",
                    "category" to "FMD",
                    "dateAdministered" to DateUtils.addDaysIso(today, -177),
                    "nextDueDate" to DateUtils.addDaysIso(today, 3),
                    "veterinarian" to "Dr. R. Sharma",
                    "batchNumber" to "FMD-2026-S1",
                    "notes" to "Sample upcoming booster reminder",
                    "completed" to false,
                    "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Health Check
            val healthRef = db.collection("healthRecords").document()
            batch.set(
                healthRef,
                mapOf(
                    "userId" to uid,
                    "farmId" to farmId,
                    "cowId" to cowId,
                    "cowCode" to "GM001",
                    "cowName" to "Lakshmi",
                    "recordDate" to DateUtils.addDaysIso(today, -14),
                    "symptoms" to "Routine post-monsoon checkup",
                    "healthProblem" to "Preventive wellness exam",
                    "diagnosis" to "Normal vitals & appetite",
                    "treatment" to "Mineral supplement course",
                    "medicineName" to "Chelated Mineral Mix",
                    "dosage" to "50g daily",
                    "veterinarian" to "Dr. R. Sharma",
                    "recoveryStatus" to "Recovered",
                    "notes" to "Sample medical log",
                    "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Feed Record
            val feedRef = db.collection("feedRecords").document()
            batch.set(
                feedRef,
                mapOf(
                    "userId" to uid,
                    "farmId" to farmId,
                    "feedName" to "Green Napier + Dry Jowar",
                    "category" to "Green Fodder",
                    "quantity" to 35.0,
                    "unit" to "kg",
                    "costInr" to 210.0,
                    "feedingDate" to today,
                    "targetGroup" to "Specific Cow",
                    "cowId" to cowId,
                    "cowCode" to "GM001",
                    "notes" to "Sample ration entry",
                    "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Sample Expense Record
            val expRef = db.collection("expenses").document()
            batch.set(
                expRef,
                mapOf(
                    "userId" to uid,
                    "farmId" to farmId,
                    "expenseDate" to today,
                    "category" to "Feed",
                    "description" to "Balanced cattle concentrate & mineral mix (Sample)",
                    "amountInr" to 1850.0,
                    "relatedCowId" to cowId,
                    "relatedCowCode" to "GM001",
                    "vendor" to "Kisan Agro Kendra",
                    "paymentMethod" to "UPI",
                    "notes" to "Sample farm expense",
                    "sampleData" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                db.collection("farms").document(farmId),
                mapOf("sampleDataLoaded" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSampleDemoData(farmId: String): Result<Unit> {
        var path = "farms/$farmId"
        return try {
            val uid = requireUserId()
            val collections = listOf(
                "cows", "milkRecords", "vaccinations", "healthRecords",
                "breedingRecords", "calvingRecords", "feedRecords", "expenses", "notifications"
            )
            val batch = db.batch()
            for (col in collections) {
                val snaps = db.collection(col)
                    .whereEqualTo("userId", uid)
                    .get()
                    .await()
                for (doc in snaps.documents) {
                    val isSample = doc.getBoolean("sampleData") == true
                    val docFarm = doc.getString("farmId")
                    if (isSample && docFarm == farmId) {
                        batch.delete(doc.reference)
                    }
                }
            }
            batch.update(
                db.collection("farms").document(farmId),
                mapOf("sampleDataLoaded" to false, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
