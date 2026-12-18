package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.HazardCategory
import com.example.data.model.HazardSourceType
import com.example.data.model.RiskLevel
import com.example.ui.components.ErrorNoticeCard
import com.example.ui.components.RiskLevelBadge
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyEmerald
import com.example.ui.theme.SteelNavy
import com.example.ui.viewmodel.HazardScanState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "HazardScannerScreen"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HazardScannerScreen(
    defaultWorkArea: String,
    scanState: HazardScanState,
    onAnalyzeImage: (Bitmap, String, HazardSourceType) -> Unit,
    onSaveScannedReport: (
        Bitmap,
        com.example.data.model.HazardAiAnalysis,
        String,
        String,
        HazardCategory,
        RiskLevel,
        String,
        String?,
        HazardSourceType
    ) -> Unit,
    onSaveManualReport: (
        areaName: String,
        hazardTitle: String,
        hazardCategory: HazardCategory,
        riskLevel: RiskLevel,
        ppeCompliance: String,
        recommendedAction: String,
        notes: String?
    ) -> Unit,
    onResetScan: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var areaInput by remember(defaultWorkArea) {
        mutableStateOf(defaultWorkArea.ifBlank { "Area Produksi Utama" })
    }
    var showManualSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bitmap = decodeUriToBitmap(context, uri)
                if (bitmap != null) {
                    onAnalyzeImage(bitmap, areaInput, HazardSourceType.GALLERY_AI)
                }
            }
        }
    }

    BackHandler(enabled = showManualSheet || scanState !is HazardScanState.Idle) {
        if (showManualSheet) {
            showManualSheet = false
        } else {
            onResetScan()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pemindai Bahaya Kamera AI",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Arahkan kamera ke mesin, kabel, B3, atau pekerja untuk analisis K3 otomatis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showManualSheet = true },
                    modifier = Modifier.testTag("manual_hazard_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = "Catat bahaya secara manual"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = areaInput,
                onValueChange = { areaInput = it.take(80) },
                label = { Text("Lokasi / Zona Inspeksi") },
                placeholder = { Text("Contoh: Lini Produksi A, Gudang B3") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scanner_area_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            when (scanState) {
                is HazardScanState.Idle -> {
                    CameraCaptureSection(
                        hasCameraPermission = hasCameraPermission,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onImageCaptured = { bitmap ->
                            onAnalyzeImage(bitmap, areaInput, HazardSourceType.CAMERA_AI)
                        },
                        onPickFromGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                is HazardScanState.Analyzing -> {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Image(
                                bitmap = scanState.bitmap.asImageBitmap(),
                                contentDescription = "Foto area kerja yang sedang dianalisis",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Menganalisis Sumber Bahaya dengan AI...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Mengevaluasi risiko keselamatan kerja, kepatuhan APD, dan kontrol mitigasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is HazardScanState.Analyzed -> {
                    AnalyzedHazardEditor(
                        bitmap = scanState.bitmap,
                        analysis = scanState.analysis,
                        sourceType = scanState.sourceType,
                        initialAreaName = areaInput,
                        isSaving = false,
                        onSave = { finalArea, finalTitle, finalCat, finalRisk, finalAction, notes ->
                            onSaveScannedReport(
                                scanState.bitmap,
                                scanState.analysis,
                                finalArea,
                                finalTitle,
                                finalCat,
                                finalRisk,
                                finalAction,
                                notes,
                                scanState.sourceType
                            )
                        },
                        onRetake = onResetScan
                    )
                }

                is HazardScanState.Saving -> {
                    AnalyzedHazardEditor(
                        bitmap = scanState.bitmap,
                        analysis = scanState.analysis,
                        sourceType = HazardSourceType.CAMERA_AI,
                        initialAreaName = areaInput,
                        isSaving = true,
                        onSave = { _, _, _, _, _, _ -> },
                        onRetake = {}
                    )
                }

                is HazardScanState.Saved -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Tersimpan",
                                tint = SafetyEmerald,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Laporan Bahaya Tersinkronisasi",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "\"${scanState.hazardTitle}\" telah dikirim ke database pusat dengan status Terbuka.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onNavigateToHistory,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Lihat Laporan")
                                }
                                Button(
                                    onClick = onResetScan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("scan_another_button")
                                ) {
                                    Text("Pindai Lagi")
                                }
                            }
                        }
                    }
                }

                is HazardScanState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (scanState.bitmap != null) {
                            Image(
                                bitmap = scanState.bitmap.asImageBitmap(),
                                contentDescription = "Foto gagal analisis",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                        ErrorNoticeCard(message = scanState.message)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onResetScan,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ulangi")
                            }
                            if (scanState.bitmap != null) {
                                Button(
                                    onClick = {
                                        onAnalyzeImage(
                                            scanState.bitmap,
                                            areaInput,
                                            HazardSourceType.CAMERA_AI
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Analisis Ulang")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showManualSheet) {
        ManualHazardBottomSheet(
            defaultArea = areaInput,
            onDismiss = { showManualSheet = false },
            onSubmit = { area, title, category, risk, ppe, action, notes ->
                onSaveManualReport(area, title, category, risk, ppe, action, notes)
                showManualSheet = false
            }
        )
    }
}

@Composable
private fun CameraCaptureSection(
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onImageCaptured: (Bitmap) -> Unit,
    onPickFromGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var flashEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(flashEnabled) {
        imageCapture.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    if (!hasCameraPermission) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Kamera K3",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(16.dp)
                            .size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_camera_permission_button")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.grant_camera_permission))
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPickFromGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_gallery_fallback_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.pick_from_gallery))
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(SteelNavy)
            ) {
                val previewView = remember(context) {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                }

                DisposableEffect(lifecycleOwner, previewView) {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    val executor = ContextCompat.getMainExecutor(context)
                    var provider: ProcessCameraProvider? = null

                    cameraProviderFuture.addListener({
                        try {
                            provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            provider?.unbindAll()
                            provider?.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageCapture
                            )
                            cameraError = null
                        } catch (e: Exception) {
                            Log.e(TAG, "CameraX binding failed", e)
                            cameraError = "Kamera tidak tersedia di perangkat/emulator ini. Gunakan Pilih Foto Area."
                        }
                    }, executor)

                    onDispose {
                        provider?.unbindAll()
                    }
                }

                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Industrial K3 Reticle Overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 36.dp.toPx()
                    val corner = 28.dp.toPx()
                    val stroke = 3.dp.toPx()
                    val color = SafetyAmber

                    // Top-left
                    drawLine(color, Offset(pad, pad), Offset(pad + corner, pad), stroke)
                    drawLine(color, Offset(pad, pad), Offset(pad, pad + corner), stroke)
                    // Top-right
                    drawLine(color, Offset(size.width - pad, pad), Offset(size.width - pad - corner, pad), stroke)
                    drawLine(color, Offset(size.width - pad, pad), Offset(size.width - pad, pad + corner), stroke)
                    // Bottom-left
                    drawLine(color, Offset(pad, size.height - pad), Offset(pad + corner, size.height - pad), stroke)
                    drawLine(color, Offset(pad, size.height - pad), Offset(pad, size.height - pad - corner), stroke)
                    // Bottom-right
                    drawLine(color, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - corner, size.height - pad), stroke)
                    drawLine(color, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - corner), stroke)
                }

                Surface(
                    color = SteelNavy.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Mode Vision AI",
                            tint = SafetyAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Deteksi Bahaya AI Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = { flashEnabled = !flashEnabled },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(SteelNavy.copy(alpha = 0.65f), CircleShape)
                        .testTag("toggle_flash_button")
                ) {
                    Icon(
                        imageVector = if (flashEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (flashEnabled) "Matikan lampu kilat" else "Nyalakan lampu kilat",
                        tint = Color.White
                    )
                }
            }

            if (cameraError != null) {
                ErrorNoticeCard(message = cameraError!!)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onPickFromGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("pick_from_gallery_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pilih Foto")
                }

                Button(
                    onClick = {
                        if (isCapturing) return@Button
                        isCapturing = true
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bmp = imageProxyToRotatedBitmap(image)
                                    image.close()
                                    isCapturing = false
                                    if (bmp != null) {
                                        onImageCaptured(bmp)
                                    } else {
                                        cameraError = "Gagal memproses foto kamera."
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    Log.e(TAG, "Capture failed", exception)
                                    isCapturing = false
                                    cameraError = "Kamera gagal mengambil gambar: ${exception.localizedMessage}"
                                }
                            }
                        )
                    },
                    enabled = !isCapturing && cameraError == null,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("capture_hazard_button")
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.capture_hazard_photo),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyzedHazardEditor(
    bitmap: Bitmap,
    analysis: com.example.data.model.HazardAiAnalysis,
    sourceType: HazardSourceType,
    initialAreaName: String,
    isSaving: Boolean,
    onSave: (String, String, HazardCategory, RiskLevel, String, String?) -> Unit,
    onRetake: () -> Unit
) {
    var areaName by remember(initialAreaName) { mutableStateOf(initialAreaName) }
    var hazardTitle by remember(analysis) { mutableStateOf(analysis.hazardTitle) }
    var selectedCategory by remember(analysis) { mutableStateOf(analysis.hazardCategory) }
    var selectedRisk by remember(analysis) { mutableStateOf(analysis.riskLevel) }
    var recommendedAction by remember(analysis) { mutableStateOf(analysis.recommendedAction) }
    var notes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Hasil foto inspeksi bahaya",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(MaterialTheme.shapes.medium)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Hasil Identifikasi AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    RiskLevelBadge(riskLevel = selectedRisk)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = analysis.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Temuan Sumber Bahaya:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                analysis.detectedHazards.forEach { finding ->
                    Text(
                        text = "• $finding",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Evaluasi APD / PPE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = analysis.ppeCompliance,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Verifikasi & Simpan ke Database Pusat",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = hazardTitle,
                    onValueChange = { hazardTitle = it.take(120) },
                    label = { Text("Judul Temuan Bahaya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = areaName,
                    onValueChange = { areaName = it.take(80) },
                    label = { Text("Lokasi / Area Kerja") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Tingkat Risiko",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RiskLevel.entries.forEach { risk ->
                        FilterChip(
                            selected = selectedRisk == risk,
                            onClick = { selectedRisk = risk },
                            label = { Text(risk.label) }
                        )
                    }
                }

                Text(
                    text = "Kategori Bahaya",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HazardCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = recommendedAction,
                    onValueChange = { recommendedAction = it.take(600) },
                    label = { Text("Rekomendasi Tindakan K3") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Catatan Tambahan Petugas (Opsional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onRetake,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("Ulangi")
                    }
                    Button(
                        onClick = {
                            onSave(
                                areaName,
                                hazardTitle,
                                selectedCategory,
                                selectedRisk,
                                recommendedAction,
                                notes.takeIf { it.isNotBlank() }
                            )
                        },
                        enabled = !isSaving && hazardTitle.isNotBlank() && areaName.isNotBlank(),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(50.dp)
                            .testTag("save_hazard_to_central_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.save_hazard_report))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ManualHazardBottomSheet(
    defaultArea: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, HazardCategory, RiskLevel, String, String, String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var areaName by remember { mutableStateOf(defaultArea) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HazardCategory.LINGKUNGAN) }
    var riskLevel by remember { mutableStateOf(RiskLevel.MEDIUM) }
    var ppeCompliance by remember { mutableStateOf("Perlu pemeriksaan kepatuhan APD di lokasi.") }
    var action by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Catat Temuan Bahaya Manual",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Judul Sumber Bahaya *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = areaName,
                onValueChange = { areaName = it.take(80) },
                label = { Text("Area Kerja *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Tingkat Risiko", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RiskLevel.entries.forEach { risk ->
                    FilterChip(
                        selected = riskLevel == risk,
                        onClick = { riskLevel = risk },
                        label = { Text(risk.label) }
                    )
                }
            }

            Text("Kategori", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HazardCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            OutlinedTextField(
                value = ppeCompliance,
                onValueChange = { ppeCompliance = it.take(300) },
                label = { Text("Kepatuhan APD") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = action,
                onValueChange = { action = it.take(600) },
                label = { Text("Tindakan Pengendalian K3 *") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("Catatan Tambahan (Opsional)") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSubmit(
                        areaName,
                        title,
                        category,
                        riskLevel,
                        ppeCompliance,
                        action,
                        notes.takeIf { it.isNotBlank() }
                    )
                },
                enabled = title.isNotBlank() && areaName.isNotBlank() && action.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Kirim ke Database Pusat")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun imageProxyToRotatedBitmap(imageProxy: ImageProxy): Bitmap? {
    return try {
        val raw = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees
        if (rotation == 0) {
            raw
        } else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed converting ImageProxy to Bitmap", e)
        null
    }
}

private suspend fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed decoding photo picker Uri", e)
        null
    }
}
