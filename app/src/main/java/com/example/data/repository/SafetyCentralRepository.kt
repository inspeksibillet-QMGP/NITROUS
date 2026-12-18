package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminMember
import com.example.data.model.AdminRole
import com.example.data.model.EmployeeProfile
import com.example.data.model.FitStatus
import com.example.data.model.HazardCategory
import com.example.data.model.HazardReport
import com.example.data.model.HazardSourceType
import com.example.data.model.HazardStatus
import com.example.data.model.HealthReport
import com.example.data.model.RiskLevel
import com.example.data.model.WorkShift
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SafetyCentralRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val ROOT_OWNER_EMAIL = "nirwaniryansah@gmail.com"
        val DESIGNATED_ADMIN_EMAILS = listOf(
            "inspeksibillet@gmail.com",
            "nirwaniriyansyah015@gmail.com"
        )
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun observeProfile(userId: String): Flow<EmployeeProfile?> = flow {
        require(userId.isNotBlank()) { "userId tidak boleh kosong" }
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            EmployeeProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureInitialProfile(userId: String, displayName: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val cleanName = displayName.trim().ifBlank { "Karyawan K3" }.take(80)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "employeeCode" to "EMP-${uid.take(6).uppercase()}",
                        "department" to "Produksi & HSE",
                        "workArea" to "Area Produksi Utama",
                        "shift" to WorkShift.PAGI.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        userId: String,
        fullName: String,
        employeeCode: String,
        department: String,
        workArea: String,
        shift: WorkShift
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Tidak diizinkan mengubah profil pengguna lain." }

            val cleanName = fullName.trim().ifBlank { "Karyawan K3" }.take(80)
            val cleanCode = employeeCode.trim().ifBlank { "EMP-${uid.take(6).uppercase()}" }.take(30)
            val cleanDept = department.trim().ifBlank { "Operasional Industri" }.take(60)
            val cleanArea = workArea.trim().ifBlank { "Area Produksi Utama" }.take(80)

            val docRef = db.collection("users").document(uid)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "employeeCode" to cleanCode,
                        "department" to cleanDept,
                        "workArea" to cleanArea,
                        "shift" to shift.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "employeeCode" to cleanCode,
                        "department" to cleanDept,
                        "workArea" to cleanArea,
                        "shift" to shift.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyAdminRecord(userId: String): Flow<AdminMember?> = flow {
        require(userId.isNotBlank()) { "userId tidak boleh kosong" }
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AdminMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllAdmins(): Flow<List<AdminMember>> = flow {
        val uid = requireUserId()
        val path = "admins"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllEmployees(): Flow<List<EmployeeProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EmployeeProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addAdminMember(
        targetUid: String,
        displayName: String,
        email: String?,
        role: AdminRole
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val docPath = "admins/$cleanUid"
        return try {
            val ownerUid = requireUserId()
            require(cleanUid.isNotBlank() && cleanUid.length <= 128 && VALID_ID_REGEX.matches(cleanUid)) {
                "ID Pengguna (UID) tidak valid. Hanya huruf, angka, '-' atau '_' yang diperbolehkan."
            }
            val cleanName = displayName.trim().ifBlank { "Administrator K3" }.take(80)
            val cleanEmail = email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }

            val docRef = db.collection("admins").document(cleanUid)
            val exists = docRef.get().await().exists()
            if (exists) {
                val rawUpdate = mapOf(
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "role" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                val updatePayload = rawUpdate.filterValues { it != null } as Map<String, Any>
                docRef.update(updatePayload).await()
            } else {
                val rawCreate = mapOf(
                    "uid" to cleanUid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "role" to role.name,
                    "addedByUid" to ownerUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                val createPayload = rawCreate.filterValues { it != null } as Map<String, Any>
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeAdminMember(targetUid: String): Result<Unit> {
        val docPath = "admins/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank()) { "UID tidak boleh kosong." }
            db.collection("admins").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeHazardReports(userId: String, hasCentralAccess: Boolean): Flow<List<HazardReport>> = flow {
        require(userId.isNotBlank()) { "userId tidak boleh kosong" }
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "hazard_reports"
        val query = if (hasCentralAccess) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HazardReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createHazardReport(
        reporterName: String,
        areaName: String,
        hazardTitle: String,
        hazardCategory: HazardCategory,
        riskLevel: RiskLevel,
        detectedHazards: List<String>,
        ppeCompliance: String,
        recommendedAction: String,
        notes: String?,
        sourceType: HazardSourceType
    ): Result<String> {
        var docPath = "hazard_reports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("hazard_reports").document()
            docPath = docRef.path

            val cleanReporter = reporterName.trim().ifBlank { "Petugas K3" }.take(80)
            val cleanArea = areaName.trim().ifBlank { "Area Industri" }.take(80)
            val cleanTitle = hazardTitle.trim().ifBlank { "Temuan Bahaya Kerja" }.take(120)
            val cleanFindings = detectedHazards.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(10)
            val cleanPpe = ppeCompliance.trim().ifBlank { "Perlu verifikasi kepatuhan APD di lokasi." }.take(300)
            val cleanAction = recommendedAction.trim().ifBlank { "Amankan area dan laporkan ke pengawas K3." }.take(600)
            val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            val rawPayload = mapOf(
                "userId" to uid,
                "reporterName" to cleanReporter,
                "areaName" to cleanArea,
                "hazardTitle" to cleanTitle,
                "hazardCategory" to hazardCategory.name,
                "riskLevel" to riskLevel.name,
                "detectedHazards" to cleanFindings,
                "ppeCompliance" to cleanPpe,
                "recommendedAction" to cleanAction,
                "notes" to cleanNotes,
                "status" to HazardStatus.OPEN.name,
                "sourceType" to sourceType.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHazardStatus(
        reportId: String,
        currentStatus: HazardStatus,
        newStatus: HazardStatus,
        resolutionNote: String?,
        allowPrivilegedOverride: Boolean = false
    ): Result<Unit> {
        val docPath = "hazard_reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "ID laporan tidak boleh kosong." }
            if (!allowPrivilegedOverride) {
                require(currentStatus != HazardStatus.RESOLVED) {
                    "Laporan yang sudah selesai tidak dapat diubah lagi."
                }
                require(
                    (currentStatus == HazardStatus.OPEN && (newStatus == HazardStatus.IN_PROGRESS || newStatus == HazardStatus.RESOLVED)) ||
                        (currentStatus == HazardStatus.IN_PROGRESS && newStatus == HazardStatus.RESOLVED)
                ) { "Transisi status tidak valid." }
            }

            val cleanResolution = resolutionNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val rawUpdate = mapOf(
                "status" to newStatus.name,
                "resolutionNote" to cleanResolution,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val updatePayload = rawUpdate.filterValues { it != null } as Map<String, Any>
            db.collection("hazard_reports").document(reportId).update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHazardReport(reportId: String): Result<Unit> {
        val docPath = "hazard_reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "ID laporan tidak boleh kosong." }
            db.collection("hazard_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeHealthReports(userId: String, hasCentralAccess: Boolean): Flow<List<HealthReport>> = flow {
        require(userId.isNotBlank()) { "userId tidak boleh kosong" }
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val path = "health_reports"
        val query = if (hasCentralAccess) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HealthReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createHealthReport(
        employeeName: String,
        employeeCode: String,
        workArea: String,
        shift: WorkShift,
        fitStatus: FitStatus,
        bodyTempCelsius: Double,
        fatigueLevel: Int,
        heartRateBpm: Int,
        symptoms: List<String>,
        notes: String?,
        aiGuidance: String?
    ): Result<String> {
        var docPath = "health_reports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("health_reports").document()
            docPath = docRef.path

            val cleanName = employeeName.trim().ifBlank { "Karyawan" }.take(80)
            val cleanCode = employeeCode.trim().ifBlank { "EMP-${uid.take(6).uppercase()}" }.take(30)
            val cleanArea = workArea.trim().ifBlank { "Area Produksi" }.take(80)
            val safeTemp = ((bodyTempCelsius.coerceIn(34.0, 43.0)) * 10).toInt() / 10.0
            val safeFatigue = fatigueLevel.coerceIn(1, 5)
            val safeHeartRate = heartRateBpm.coerceIn(40, 220)
            val cleanSymptoms = symptoms.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(12)
            val cleanNotes = notes?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
            val cleanGuidance = aiGuidance?.trim()?.take(800)?.takeIf { it.isNotEmpty() }

            val rawPayload = mapOf(
                "userId" to uid,
                "employeeName" to cleanName,
                "employeeCode" to cleanCode,
                "workArea" to cleanArea,
                "shift" to shift.name,
                "fitStatus" to fitStatus.name,
                "bodyTempCelsius" to safeTemp,
                "fatigueLevel" to safeFatigue,
                "heartRateBpm" to safeHeartRate,
                "symptoms" to cleanSymptoms,
                "notes" to cleanNotes,
                "aiGuidance" to cleanGuidance,
                "reviewed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markHealthReviewed(reportId: String): Result<Unit> {
        val docPath = "health_reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "ID laporan kesehatan tidak boleh kosong." }
            db.collection("health_reports").document(reportId).update(
                mapOf(
                    "reviewed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
