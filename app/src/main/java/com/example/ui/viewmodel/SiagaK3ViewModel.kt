package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SafetyAiService
import com.example.data.model.AdminMember
import com.example.data.model.AdminRole
import com.example.data.model.EmployeeProfile
import com.example.data.model.FitStatus
import com.example.data.model.HazardAiAnalysis
import com.example.data.model.HazardCategory
import com.example.data.model.HazardReport
import com.example.data.model.HazardSourceType
import com.example.data.model.HazardStatus
import com.example.data.model.HealthReport
import com.example.data.model.RiskLevel
import com.example.data.model.UserAccessRole
import com.example.data.model.WorkShift
import com.example.data.repository.SafetyCentralRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SiagaK3ViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface HazardScanState {
    data object Idle : HazardScanState
    data class Analyzing(val bitmap: Bitmap) : HazardScanState
    data class Analyzed(
        val bitmap: Bitmap,
        val sourceType: HazardSourceType,
        val analysis: HazardAiAnalysis
    ) : HazardScanState
    data class Saving(val bitmap: Bitmap, val analysis: HazardAiAnalysis) : HazardScanState
    data class Saved(val reportId: String, val hazardTitle: String) : HazardScanState
    data class Error(val message: String, val bitmap: Bitmap? = null) : HazardScanState
}

data class HealthActionState(
    val isSubmitting: Boolean = false,
    val isGeneratingGuidance: Boolean = false,
    val aiGuidance: String? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

data class OperationFeedback(
    val message: String,
    val isError: Boolean = false
)

class SiagaK3ViewModel(
    private val repository: SafetyCentralRepository,
    private val aiService: SafetyAiService,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isRootOwner: Boolean = isEmailVerified &&
        userEmail.equals(SafetyCentralRepository.ROOT_OWNER_EMAIL, ignoreCase = true)

    val isDesignatedAdmin: Boolean = isEmailVerified &&
        SafetyCentralRepository.DESIGNATED_ADMIN_EMAILS.any {
            it.equals(userEmail, ignoreCase = true)
        }

    val hasCentralAdminAccess: Boolean = isRootOwner || isDesignatedAdmin

    init {
        viewModelScope.launch {
            repository.ensureInitialProfile(currentUserId, userDisplayName)
        }
    }

    private fun unwrapError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    val profileState: StateFlow<UiState<EmployeeProfile?>> =
        repository.observeProfile(currentUserId)
            .map<EmployeeProfile?, UiState<EmployeeProfile?>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapError(error)
                Log.w(TAG, "Error observing employee profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat profil karyawan."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val myAdminState: StateFlow<UiState<AdminMember?>> =
        repository.observeMyAdminRecord(currentUserId)
            .map<AdminMember?, UiState<AdminMember?>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapError(error)
                Log.w(TAG, "Error observing own admin record", rootError)
                emit(UiState.Success(null))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val accessRole: StateFlow<UserAccessRole> =
        myAdminState
            .map { state ->
                when {
                    isRootOwner -> UserAccessRole.OWNER
                    isDesignatedAdmin -> UserAccessRole.ADMIN
                    state is UiState.Success && state.data != null -> {
                        if (state.data.roleEnum == AdminRole.OWNER) UserAccessRole.OWNER
                        else UserAccessRole.ADMIN
                    }
                    else -> UserAccessRole.EMPLOYEE
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = when {
                    isRootOwner -> UserAccessRole.OWNER
                    isDesignatedAdmin -> UserAccessRole.ADMIN
                    else -> UserAccessRole.EMPLOYEE
                }
            )

    val adminMembersState: StateFlow<UiState<List<AdminMember>>> =
        if (hasCentralAdminAccess) {
            repository.observeAllAdmins()
                .map<List<AdminMember>, UiState<List<AdminMember>>> { UiState.Success(it) }
                .catch { error ->
                    val rootError = unwrapError(error)
                    Log.w(TAG, "Error observing admins", rootError)
                    emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar administrator."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf<UiState<List<AdminMember>>>(UiState.Success(emptyList()))
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        }

    val allEmployeesState: StateFlow<UiState<List<EmployeeProfile>>> =
        if (hasCentralAdminAccess) {
            repository.observeAllEmployees()
                .map<List<EmployeeProfile>, UiState<List<EmployeeProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val rootError = unwrapError(error)
                    Log.w(TAG, "Error observing all employees", rootError)
                    emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat direktori karyawan."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        } else {
            flowOf<UiState<List<EmployeeProfile>>>(UiState.Success(emptyList()))
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Success(emptyList())
                )
        }

    val hazardReportsState: StateFlow<UiState<List<HazardReport>>> =
        repository.observeHazardReports(currentUserId, hasCentralAdminAccess)
            .map<List<HazardReport>, UiState<List<HazardReport>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapError(error)
                Log.w(TAG, "Error observing hazard reports", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat laporan bahaya."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val healthReportsState: StateFlow<UiState<List<HealthReport>>> =
        repository.observeHealthReports(currentUserId, hasCentralAdminAccess)
            .map<List<HealthReport>, UiState<List<HealthReport>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapError(error)
                Log.w(TAG, "Error observing health reports", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat laporan kesehatan."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _scanState = MutableStateFlow<HazardScanState>(HazardScanState.Idle)
    val scanState: StateFlow<HazardScanState> = _scanState.asStateFlow()

    private val _healthActionState = MutableStateFlow(HealthActionState())
    val healthActionState: StateFlow<HealthActionState> = _healthActionState.asStateFlow()

    private val _feedback = MutableStateFlow<OperationFeedback?>(null)
    val feedback: StateFlow<OperationFeedback?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun resetScan() {
        _scanState.value = HazardScanState.Idle
    }

    fun analyzeImageForHazards(
        bitmap: Bitmap,
        areaHint: String,
        sourceType: HazardSourceType
    ) {
        viewModelScope.launch {
            _scanState.value = HazardScanState.Analyzing(bitmap)
            try {
                val analysis = aiService.analyzeWorkplaceHazard(bitmap, areaHint)
                _scanState.value = HazardScanState.Analyzed(
                    bitmap = bitmap,
                    sourceType = sourceType,
                    analysis = analysis
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Hazard image analysis timed out", e)
                _scanState.value = HazardScanState.Error(
                    message = "Analisis kamera melebihi batas waktu. Coba lagi dengan pencahayaan yang lebih jelas.",
                    bitmap = bitmap
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Hazard image analysis failed", e)
                _scanState.value = HazardScanState.Error(
                    message = e.localizedMessage ?: "Gagal menganalisis gambar bahaya.",
                    bitmap = bitmap
                )
            }
        }
    }

    fun saveScannedHazardReport(
        bitmap: Bitmap,
        analysis: HazardAiAnalysis,
        areaName: String,
        hazardTitle: String,
        hazardCategory: HazardCategory,
        riskLevel: RiskLevel,
        recommendedAction: String,
        notes: String?,
        sourceType: HazardSourceType
    ) {
        viewModelScope.launch {
            _scanState.value = HazardScanState.Saving(bitmap, analysis)
            val profile = (profileState.value as? UiState.Success)?.data
            val reporter = profile?.fullName?.takeIf { it.isNotBlank() }
                ?: userDisplayName.ifBlank { "Petugas K3" }

            val result = repository.createHazardReport(
                reporterName = reporter,
                areaName = areaName,
                hazardTitle = hazardTitle,
                hazardCategory = hazardCategory,
                riskLevel = riskLevel,
                detectedHazards = analysis.detectedHazards,
                ppeCompliance = analysis.ppeCompliance,
                recommendedAction = recommendedAction,
                notes = notes,
                sourceType = sourceType
            )

            result.fold(
                onSuccess = { docId ->
                    _scanState.value = HazardScanState.Saved(docId, hazardTitle)
                    _feedback.value = OperationFeedback("Laporan bahaya tersimpan ke database pusat.")
                },
                onFailure = { error ->
                    _scanState.value = HazardScanState.Error(
                        message = error.localizedMessage ?: "Gagal menyimpan laporan bahaya.",
                        bitmap = bitmap
                    )
                }
            )
        }
    }

    fun saveManualHazardReport(
        areaName: String,
        hazardTitle: String,
        hazardCategory: HazardCategory,
        riskLevel: RiskLevel,
        ppeCompliance: String,
        recommendedAction: String,
        notes: String?
    ) {
        viewModelScope.launch {
            val profile = (profileState.value as? UiState.Success)?.data
            val reporter = profile?.fullName?.takeIf { it.isNotBlank() }
                ?: userDisplayName.ifBlank { "Petugas K3" }

            val result = repository.createHazardReport(
                reporterName = reporter,
                areaName = areaName,
                hazardTitle = hazardTitle,
                hazardCategory = hazardCategory,
                riskLevel = riskLevel,
                detectedHazards = listOf(hazardTitle),
                ppeCompliance = ppeCompliance,
                recommendedAction = recommendedAction,
                notes = notes,
                sourceType = HazardSourceType.MANUAL
            )

            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Laporan manual berhasil dikirim ke database pusat.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal menyimpan laporan manual.",
                        isError = true
                    )
                }
            )
        }
    }

    fun updateHazardStatus(
        reportId: String,
        currentStatus: HazardStatus,
        newStatus: HazardStatus,
        resolutionNote: String?
    ) {
        viewModelScope.launch {
            val privileged = accessRole.value != UserAccessRole.EMPLOYEE
            val result = repository.updateHazardStatus(
                reportId = reportId,
                currentStatus = currentStatus,
                newStatus = newStatus,
                resolutionNote = resolutionNote,
                allowPrivilegedOverride = privileged
            )
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Status bahaya diperbarui ke ${newStatus.label}.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal memperbarui status bahaya.",
                        isError = true
                    )
                }
            )
        }
    }

    fun deleteHazardReport(reportId: String) {
        viewModelScope.launch {
            val result = repository.deleteHazardReport(reportId)
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Laporan bahaya dihapus dari database pusat.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal menghapus laporan.",
                        isError = true
                    )
                }
            )
        }
    }

    fun requestAiHealthGuidance(
        fitStatus: FitStatus,
        bodyTempCelsius: Double,
        fatigueLevel: Int,
        heartRateBpm: Int,
        symptoms: List<String>,
        notes: String
    ) {
        viewModelScope.launch {
            _healthActionState.value = _healthActionState.value.copy(
                isGeneratingGuidance = true,
                errorMessage = null
            )
            try {
                val guidance = aiService.generateHealthGuidance(
                    fitStatus = fitStatus,
                    bodyTempCelsius = bodyTempCelsius,
                    fatigueLevel = fatigueLevel,
                    heartRateBpm = heartRateBpm,
                    symptoms = symptoms,
                    notes = notes
                )
                _healthActionState.value = _healthActionState.value.copy(
                    isGeneratingGuidance = false,
                    aiGuidance = guidance
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Health AI guidance timed out", e)
                _healthActionState.value = _healthActionState.value.copy(
                    isGeneratingGuidance = false,
                    errorMessage = "Permintaan panduan AI melebihi batas waktu. Coba lagi."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Health AI guidance failed", e)
                _healthActionState.value = _healthActionState.value.copy(
                    isGeneratingGuidance = false,
                    errorMessage = e.localizedMessage ?: "Gagal menghasilkan panduan K3 AI."
                )
            }
        }
    }

    fun submitHealthReport(
        workArea: String,
        shift: WorkShift,
        fitStatus: FitStatus,
        bodyTempCelsius: Double,
        fatigueLevel: Int,
        heartRateBpm: Int,
        symptoms: List<String>,
        notes: String?
    ) {
        viewModelScope.launch {
            _healthActionState.value = _healthActionState.value.copy(
                isSubmitting = true,
                errorMessage = null,
                successMessage = null
            )
            val profile = (profileState.value as? UiState.Success)?.data
            val employeeName = profile?.fullName?.takeIf { it.isNotBlank() }
                ?: userDisplayName.ifBlank { "Karyawan K3" }
            val employeeCode = profile?.employeeCode?.takeIf { it.isNotBlank() }
                ?: "EMP-${currentUserId.take(6).uppercase()}"

            val result = repository.createHealthReport(
                employeeName = employeeName,
                employeeCode = employeeCode,
                workArea = workArea,
                shift = shift,
                fitStatus = fitStatus,
                bodyTempCelsius = bodyTempCelsius,
                fatigueLevel = fatigueLevel,
                heartRateBpm = heartRateBpm,
                symptoms = symptoms,
                notes = notes,
                aiGuidance = _healthActionState.value.aiGuidance
            )

            result.fold(
                onSuccess = {
                    _healthActionState.value = HealthActionState(
                        successMessage = "Laporan kesehatan real-time tersimpan ke database pusat."
                    )
                    _feedback.value = OperationFeedback("Laporan kesehatan berhasil disinkronkan.")
                },
                onFailure = { error ->
                    _healthActionState.value = _healthActionState.value.copy(
                        isSubmitting = false,
                        errorMessage = error.localizedMessage ?: "Gagal mengirim laporan kesehatan."
                    )
                }
            )
        }
    }

    fun markHealthReviewed(reportId: String) {
        viewModelScope.launch {
            val result = repository.markHealthReviewed(reportId)
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Laporan kesehatan ditandai telah ditinjau.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal menandai laporan kesehatan.",
                        isError = true
                    )
                }
            )
        }
    }

    fun saveEmployeeProfile(
        fullName: String,
        employeeCode: String,
        department: String,
        workArea: String,
        shift: WorkShift
    ) {
        viewModelScope.launch {
            val result = repository.saveProfile(
                userId = currentUserId,
                fullName = fullName,
                employeeCode = employeeCode,
                department = department,
                workArea = workArea,
                shift = shift
            )
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Profil karyawan disimpan ke database pusat.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal menyimpan profil.",
                        isError = true
                    )
                }
            )
        }
    }

    fun addAdminMember(
        targetUid: String,
        displayName: String,
        email: String?,
        role: AdminRole
    ) {
        viewModelScope.launch {
            val result = repository.addAdminMember(
                targetUid = targetUid,
                displayName = displayName,
                email = email,
                role = role
            )
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("${role.label} berhasil ditambahkan.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal menambahkan administrator.",
                        isError = true
                    )
                }
            )
        }
    }

    fun removeAdminMember(targetUid: String) {
        viewModelScope.launch {
            val result = repository.removeAdminMember(targetUid)
            result.fold(
                onSuccess = {
                    _feedback.value = OperationFeedback("Akses administrator dicabut.")
                },
                onFailure = { error ->
                    _feedback.value = OperationFeedback(
                        message = error.localizedMessage ?: "Gagal mencabut akses administrator.",
                        isError = true
                    )
                }
            )
        }
    }
}
