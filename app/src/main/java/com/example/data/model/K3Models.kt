package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorkShift(val label: String) {
    PAGI("Shift Pagi"),
    SIANG("Shift Siang"),
    MALAM("Shift Malam");

    companion object {
        fun fromRaw(raw: String?): WorkShift =
            entries.firstOrNull { it.name == raw } ?: PAGI
    }
}

enum class AdminRole(val label: String) {
    OWNER("Co-Owner"),
    ADMIN("Administrator K3");

    companion object {
        fun fromRaw(raw: String?): AdminRole =
            entries.firstOrNull { it.name == raw } ?: ADMIN
    }
}

enum class UserAccessRole(val label: String) {
    OWNER("Owner Pusat"),
    ADMIN("Administrator K3"),
    EMPLOYEE("Karyawan")
}

enum class HazardCategory(val label: String) {
    MEKANIS("Mekanis / Mesin"),
    LISTRIK("Kelistrikan"),
    KIMIA("Bahan Kimia / B3"),
    KETINGGIAN("Bekerja di Ketinggian"),
    KEBAKARAN("Kebakaran & Ledakan"),
    APD("Kepatuhan APD"),
    ERGONOMI("Ergonomi"),
    LINGKUNGAN("Lingkungan Kerja");

    companion object {
        fun fromRaw(raw: String?): HazardCategory =
            entries.firstOrNull { it.name == raw } ?: LINGKUNGAN
    }
}

enum class RiskLevel(val label: String, val priority: Int) {
    LOW("Rendah", 1),
    MEDIUM("Sedang", 2),
    HIGH("Tinggi", 3),
    CRITICAL("Kritis", 4);

    companion object {
        fun fromRaw(raw: String?): RiskLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class HazardStatus(val label: String) {
    OPEN("Terbuka"),
    IN_PROGRESS("Ditangani"),
    RESOLVED("Terselesaikan");

    companion object {
        fun fromRaw(raw: String?): HazardStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class HazardSourceType(val label: String) {
    CAMERA_AI("Kamera AI"),
    GALLERY_AI("Foto Area AI"),
    MANUAL("Input Manual");

    companion object {
        fun fromRaw(raw: String?): HazardSourceType =
            entries.firstOrNull { it.name == raw } ?: CAMERA_AI
    }
}

enum class FitStatus(val label: String) {
    FIT("Layak Kerja (FIT)"),
    OBSERVATION("Perlu Observasi"),
    UNFIT("Tidak Layak (UNFIT)");

    companion object {
        fun fromRaw(raw: String?): FitStatus =
            entries.firstOrNull { it.name == raw } ?: FIT
    }
}

@Keep
@IgnoreExtraProperties
data class EmployeeProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val employeeCode: String = "",
    val department: String = "",
    val workArea: String = "",
    val shift: String = WorkShift.PAGI.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val shiftEnum: WorkShift get() = WorkShift.fromRaw(shift)
}

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val role: String = AdminRole.ADMIN.name,
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: AdminRole get() = AdminRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class HazardReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reporterName: String = "",
    val areaName: String = "",
    val hazardTitle: String = "",
    val hazardCategory: String = HazardCategory.LINGKUNGAN.name,
    val riskLevel: String = RiskLevel.MEDIUM.name,
    val detectedHazards: List<String> = emptyList(),
    val ppeCompliance: String = "",
    val recommendedAction: String = "",
    val notes: String? = null,
    val status: String = HazardStatus.OPEN.name,
    val resolutionNote: String? = null,
    val sourceType: String = HazardSourceType.CAMERA_AI.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: HazardCategory get() = HazardCategory.fromRaw(hazardCategory)
    val riskLevelEnum: RiskLevel get() = RiskLevel.fromRaw(riskLevel)
    val statusEnum: HazardStatus get() = HazardStatus.fromRaw(status)
    val sourceTypeEnum: HazardSourceType get() = HazardSourceType.fromRaw(sourceType)
}

@Keep
@IgnoreExtraProperties
data class HealthReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeName: String = "",
    val employeeCode: String = "",
    val workArea: String = "",
    val shift: String = WorkShift.PAGI.name,
    val fitStatus: String = FitStatus.FIT.name,
    val bodyTempCelsius: Double = 36.5,
    val fatigueLevel: Long = 1L,
    val heartRateBpm: Long = 75L,
    val symptoms: List<String> = emptyList(),
    val notes: String? = null,
    val aiGuidance: String? = null,
    val reviewed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val shiftEnum: WorkShift get() = WorkShift.fromRaw(shift)
    val fitStatusEnum: FitStatus get() = FitStatus.fromRaw(fitStatus)
}

data class HazardAiAnalysis(
    val hazardTitle: String,
    val hazardCategory: HazardCategory,
    val riskLevel: RiskLevel,
    val detectedHazards: List<String>,
    val ppeCompliance: String,
    val recommendedAction: String,
    val summary: String
)
