package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FitStatus
import com.example.data.model.HealthReport
import com.example.data.model.WorkShift
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorNoticeCard
import com.example.ui.components.FitStatusBadge
import com.example.ui.components.formatTimestampId
import com.example.ui.theme.OnSafetyEmeraldContainer
import com.example.ui.theme.SafetyEmerald
import com.example.ui.theme.SafetyEmeraldContainer
import com.example.ui.viewmodel.HealthActionState
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

private val COMMON_SYMPTOMS = listOf(
    "Demam",
    "Pusing / Vertigo",
    "Sesak Napas",
    "Batuk / Pilek",
    "Nyeri Otot / Sendi",
    "Kelelahan Berat",
    "Mual / Gangguan Pencernaan",
    "Cedera Ringan"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthReportScreen(
    defaultWorkArea: String,
    defaultShift: WorkShift,
    healthState: UiState<List<HealthReport>>,
    actionState: HealthActionState,
    onRequestAiGuidance: (
        fitStatus: FitStatus,
        bodyTemp: Double,
        fatigue: Int,
        heartRate: Int,
        symptoms: List<String>,
        notes: String
    ) -> Unit,
    onSubmitHealthReport: (
        workArea: String,
        shift: WorkShift,
        fitStatus: FitStatus,
        bodyTemp: Double,
        fatigue: Int,
        heartRate: Int,
        symptoms: List<String>,
        notes: String?
    ) -> Unit,
    onMarkReviewed: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var workArea by remember(defaultWorkArea) {
        mutableStateOf(defaultWorkArea.ifBlank { "Area Produksi Utama" })
    }
    var shift by remember(defaultShift) { mutableStateOf(defaultShift) }
    var fitStatus by remember { mutableStateOf(FitStatus.FIT) }
    var bodyTemp by remember { mutableDoubleStateOf(36.5) }
    var fatigueLevel by remember { mutableIntStateOf(1) }
    var heartRateText by remember { mutableStateOf("76") }
    var selectedSymptoms by remember { mutableStateOf<Set<String>>(emptySet()) }
    var notes by remember { mutableStateOf("") }

    val parsedHeartRate = heartRateText.toIntOrNull()?.coerceIn(40, 220) ?: 75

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
                    Image(
                        painter = painterResource(id = R.drawable.img_health_check_banner_1797564254944),
                        contentDescription = "Ilustrasi pemeriksaan kesehatan kerja",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Pelaporan Kesehatan Karyawan Real-Time",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Laporkan kesiapan Fit-to-Work sebelum atau selama bertugas. Data langsung tersinkronisasi ke database pusat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = workArea,
                        onValueChange = { workArea = it.take(80) },
                        label = { Text("Area Kerja Saat Ini") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("health_area_input")
                    )

                    Text(
                        text = "Shift Kerja",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkShift.entries.forEach { item ->
                            FilterChip(
                                selected = shift == item,
                                onClick = { shift = item },
                                label = { Text(item.label) }
                            )
                        }
                    }

                    Text(
                        text = "Status Kelayakan Kerja (Fit-to-Work)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitStatus.entries.forEach { status ->
                            FilterChip(
                                selected = fitStatus == status,
                                onClick = { fitStatus = status },
                                label = { Text(status.label) },
                                modifier = Modifier.testTag("fit_status_${status.name.lowercase()}")
                            )
                        }
                    }

                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Suhu Tubuh",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${String.format("%.1f", bodyTemp)} °C",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (bodyTemp >= 37.5) MaterialTheme.colorScheme.error else SafetyEmerald
                            )
                        }
                        Slider(
                            value = bodyTemp.toFloat(),
                            onValueChange = { bodyTemp = (it * 10).roundToInt() / 10.0 },
                            valueRange = 35.0f..41.0f,
                            modifier = Modifier.testTag("health_temp_slider")
                        )
                    }

                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Tingkat Kelelahan (1 = Bugar, 5 = Sangat Lelah)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$fatigueLevel / 5",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            (1..5).forEach { level ->
                                FilterChip(
                                    selected = fatigueLevel == level,
                                    onClick = { fatigueLevel = level },
                                    label = { Text("$level") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = heartRateText,
                        onValueChange = { input ->
                            heartRateText = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Denyut Nadi (BPM)") },
                        leadingIcon = {
                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = null)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Keluhan / Gejala (Pilih jika ada)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        COMMON_SYMPTOMS.forEach { symptom ->
                            val selected = symptom in selectedSymptoms
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedSymptoms = if (selected) {
                                        selectedSymptoms - symptom
                                    } else {
                                        selectedSymptoms + symptom
                                    }
                                },
                                label = { Text(symptom) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(500) },
                        label = { Text("Catatan Kondisi Tambahan (Opsional)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (actionState.aiGuidance != null) {
                        Surface(
                            color = SafetyEmeraldContainer,
                            contentColor = OnSafetyEmeraldContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Panduan AI",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Rekomendasi Triase K3 AI",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = actionState.aiGuidance,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (actionState.errorMessage != null) {
                        ErrorNoticeCard(message = actionState.errorMessage)
                    }

                    if (actionState.successMessage != null) {
                        Surface(
                            color = SafetyEmeraldContainer,
                            contentColor = OnSafetyEmeraldContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = actionState.successMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                onRequestAiGuidance(
                                    fitStatus,
                                    bodyTemp,
                                    fatigueLevel,
                                    parsedHeartRate,
                                    selectedSymptoms.toList(),
                                    notes
                                )
                            },
                            enabled = !actionState.isGeneratingGuidance && !actionState.isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("request_ai_health_guidance_button")
                        ) {
                            if (actionState.isGeneratingGuidance) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.get_ai_health_guidance))
                            }
                        }

                        Button(
                            onClick = {
                                onSubmitHealthReport(
                                    workArea,
                                    shift,
                                    fitStatus,
                                    bodyTemp,
                                    fatigueLevel,
                                    parsedHeartRate,
                                    selectedSymptoms.toList(),
                                    notes.takeIf { it.isNotBlank() }
                                )
                            },
                            enabled = !actionState.isSubmitting && workArea.isNotBlank(),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("submit_health_report_button")
                        ) {
                            if (actionState.isSubmitting) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.submit_health_report))
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Text(
                    text = "Riwayat Pelaporan Kesehatan (Live)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (healthState) {
            is UiState.Loading -> {
                item {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(24.dp)) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Box(modifier = Modifier.widthIn(max = 640.dp)) {
                        ErrorNoticeCard(message = healthState.message)
                    }
                }
            }

            is UiState.Success -> {
                if (healthState.data.isEmpty()) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 640.dp)) {
                            EmptyStateCard(
                                icon = Icons.Rounded.HealthAndSafety,
                                title = "Belum Ada Riwayat Kesehatan",
                                description = "Isi formulir di atas untuk mencatat laporan kesehatan karyawan ke database pusat."
                            )
                        }
                    }
                } else {
                    items(healthState.data, key = { it.id }) { report ->
                        HealthHistoryItemCard(
                            report = report,
                            onMarkReviewed = { onMarkReviewed(report.id) },
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun HealthHistoryItemCard(
    report: HealthReport,
    onMarkReviewed: () -> Unit,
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
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${report.workArea} • ${report.shiftEnum.label}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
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
            if (!report.aiGuidance.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Saran K3 AI: ${report.aiGuidance}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (report.reviewed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Sudah ditinjau",
                        tint = SafetyEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Dikonfirmasi & Tersimpan Permanen",
                        style = MaterialTheme.typography.labelSmall,
                        color = SafetyEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onMarkReviewed,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Tandai Sudah Ditinjau")
                }
            }
        }
    }
}
