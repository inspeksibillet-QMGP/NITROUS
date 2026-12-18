package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EmployeeProfile
import com.example.data.model.FitStatus
import com.example.data.model.HazardReport
import com.example.data.model.HazardStatus
import com.example.data.model.HealthReport
import com.example.data.model.RiskLevel
import com.example.ui.components.CentralSyncBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorNoticeCard
import com.example.ui.components.FitStatusBadge
import com.example.ui.components.HazardStatusBadge
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.RiskLevelBadge
import com.example.ui.components.formatTimestampId
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.CriticalCrimson
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyEmerald
import com.example.ui.theme.SteelNavy
import com.example.ui.viewmodel.UiState

@Composable
fun DashboardScreen(
    userDisplayName: String,
    accessRole: com.example.data.model.UserAccessRole,
    profileState: UiState<EmployeeProfile?>,
    hazardsState: UiState<List<HazardReport>>,
    healthState: UiState<List<HealthReport>>,
    onOpenScanner: () -> Unit,
    onOpenHealthForm: () -> Unit,
    onOpenHistory: () -> Unit,
    onSelectHazard: (HazardReport) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val hazards = (hazardsState as? UiState.Success)?.data.orEmpty()
    val healthReports = (healthState as? UiState.Success)?.data.orEmpty()

    val activeHazards = hazards.count { it.statusEnum != HazardStatus.RESOLVED }
    val criticalHazards = hazards.count {
        it.statusEnum != HazardStatus.RESOLVED &&
            (it.riskLevelEnum == RiskLevel.CRITICAL || it.riskLevelEnum == RiskLevel.HIGH)
    }
    val latestHealth = healthReports.firstOrNull()
    val latestFitText = when (latestHealth?.fitStatusEnum) {
        FitStatus.FIT -> "FIT"
        FitStatus.OBSERVATION -> "OBSERVASI"
        FitStatus.UNFIT -> "UNFIT"
        null -> "Belum Cek"
    }
    val latestFitColor = when (latestHealth?.fitStatusEnum) {
        FitStatus.FIT -> SafetyEmerald
        FitStatus.OBSERVATION -> CautionAmber
        FitStatus.UNFIT -> CriticalCrimson
        null -> MaterialTheme.colorScheme.primary
    }

    val displayName = profile?.fullName?.takeIf { it.isNotBlank() }
        ?: userDisplayName.ifBlank { "Petugas K3" }
    val workArea = profile?.workArea?.takeIf { it.isNotBlank() } ?: "Area Produksi Utama"
    val shiftLabel = profile?.shiftEnum?.label ?: "Shift Pagi"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 640.dp)) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_safety_banner_1797564255493),
                            contentDescription = "Header pusat kendali keselamatan industri",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        )
                        Surface(
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(MaterialTheme.shapes.large)
                                    .padding(16.dp)
                            ) {
                                com.example.ui.components.UserAccessRoleBadge(
                                    role = accessRole,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                                Surface(
                                    color = SteelNavy.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.align(Alignment.BottomStart)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(
                                            text = "Halo, $displayName",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "$workArea • $shiftLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SafetyAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                CentralSyncBanner(
                    subtitle = when (accessRole) {
                        com.example.data.model.UserAccessRole.OWNER ->
                            "Mode Owner: ${hazards.size} bahaya • ${healthReports.size} kesehatan seluruh karyawan"
                        com.example.data.model.UserAccessRole.ADMIN ->
                            "Mode Administrator: ${hazards.size} bahaya • ${healthReports.size} kesehatan seluruh karyawan"
                        com.example.data.model.UserAccessRole.EMPLOYEE ->
                            "${hazards.size} laporan bahaya • ${healthReports.size} laporan kesehatan tersinkronisasi"
                    }
                )
            }
        }

        if (hazardsState is UiState.Error) {
            item {
                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                    ErrorNoticeCard(message = hazardsState.message)
                }
            }
        }

        if (healthState is UiState.Error) {
            item {
                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                    ErrorNoticeCard(message = healthState.message)
                }
            }
        }

        item {
            Column(modifier = Modifier.widthIn(max = 640.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Bahaya Aktif",
                        value = activeHazards.toString(),
                        subtitle = "$criticalHazards risiko tinggi/kritis",
                        icon = Icons.Rounded.Warning,
                        accentColor = if (criticalHazards > 0) CriticalCrimson else SafetyAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Status Kesehatan",
                        value = latestFitText,
                        subtitle = latestHealth?.let { "${it.bodyTempCelsius}°C • Lelah ${it.fatigueLevel}/5" }
                            ?: "Belum lapor hari ini",
                        icon = Icons.Rounded.HealthAndSafety,
                        accentColor = latestFitColor,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ActionTileCard(
                        title = "Pindai Bahaya",
                        subtitle = "Kamera AI K3",
                        icon = Icons.Rounded.CameraAlt,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_scan_hazard_card")
                    )
                    ActionTileCard(
                        title = "Lapor Kesehatan",
                        subtitle = "Cek Fit-to-Work",
                        icon = Icons.Rounded.MedicalServices,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onOpenHealthForm,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_health_report_card")
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "Temuan Bahaya Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenHistory)
                        .testTag("dashboard_see_all_hazards")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Lihat Semua",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Lihat semua laporan bahaya",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        when (hazardsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Success -> {
                if (hazardsState.data.isEmpty()) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 640.dp)) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Shield,
                                title = "Belum Ada Temuan Bahaya",
                                description = "Gunakan Kamera K3 untuk memindai kondisi area kerja dan langsung simpan ke database pusat."
                            )
                        }
                    }
                } else {
                    items(hazardsState.data.take(4), key = { it.id }) { report ->
                        HazardSummaryRowCard(
                            report = report,
                            onClick = { onSelectHazard(report) },
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                }
            }

            is UiState.Error -> Unit
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "Laporan Kesehatan Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (healthState) {
            is UiState.Loading -> Unit
            is UiState.Success -> {
                if (healthState.data.isEmpty()) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 640.dp)) {
                            EmptyStateCard(
                                icon = Icons.Rounded.CheckCircle,
                                title = "Belum Ada Laporan Kesehatan",
                                description = "Laporkan kondisi kesehatan dan tingkat kelelahan Anda sebelum memulai shift kerja."
                            )
                        }
                    }
                } else {
                    items(healthState.data.take(3), key = { it.id }) { health ->
                        HealthSummaryRowCard(
                            report = health,
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                }
            }

            is UiState.Error -> Unit
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ActionTileCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Surface(
                color = contentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun HazardSummaryRowCard(
    report: HazardReport,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("hazard_item_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReportProblem,
                    contentDescription = report.riskLevelEnum.label,
                    tint = com.example.ui.components.riskAccentColor(report.riskLevelEnum),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = report.hazardTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                RiskLevelBadge(riskLevel = report.riskLevelEnum)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${report.areaName} • ${report.categoryEnum.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                HazardStatusBadge(status = report.statusEnum)
                Text(
                    text = formatTimestampId(report.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HealthSummaryRowCard(
    report: HealthReport,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                FitStatusBadge(fitStatus = report.fitStatusEnum)
                Text(
                    text = formatTimestampId(report.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${report.employeeName} (${report.employeeCode})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${report.workArea} • ${report.shiftEnum.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Suhu ${report.bodyTempCelsius}°C • Nadi ${report.heartRateBpm} bpm • Kelelahan ${report.fatigueLevel}/5",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (report.symptoms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Gejala: ${report.symptoms.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
