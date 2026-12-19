package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.model.DiagnosisOutput
import com.example.data.model.GardenBlock
import com.example.data.model.SeverityLevel
import com.example.ui.viewmodel.ScanFlowState
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val SCAN_TAG = "ScanScreen"

@Composable
fun ScanScreen(
    scanState: ScanFlowState,
    selectedCropHint: String,
    selectedBlockId: String?,
    gardenBlocks: List<GardenBlock>,
    isOfflineMode: Boolean,
    onCropHintChanged: (String) -> Unit,
    onBlockSelected: (String?) -> Unit,
    onGalleryPicked: (android.net.Uri) -> Unit,
    onCameraCaptured: (Bitmap) -> Unit,
    onRoiFractionChanged: (Float) -> Unit,
    onRunDiagnosis: (Boolean) -> Unit,
    onResetScan: () -> Unit,
    onAskExpertForum: (DiagnosisOutput) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Zero-permission Android Photo Picker per Play Policy
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onGalleryPicked(uri)
        }
    }

    val cropOptions = remember {
        listOf("Deteksi Otomatis") + PlantCatalogRepository.supportedCrops.map { it.name }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Pemindaian Daun AI",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (isOfflineMode) {
                        "Mode Luring Aktif • Analisis Visual Perangkat"
                    } else {
                        "Prapemrosesan ROI & Diagnosis Gemini AI"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (scanState !is ScanFlowState.Idle) {
                TextButton(onClick = onResetScan) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pindai Ulang")
                }
            }
        }

        // Crop Hint Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Jenis Tanaman (Opsional untuk akurasi lebih tinggi)",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cropOptions.forEach { crop ->
                    FilterChip(
                        selected = selectedCropHint == crop,
                        onClick = { onCropHintChanged(crop) },
                        label = { Text(crop) }
                    )
                }
            }
        }

        // Optional Garden Block Selector
        if (gardenBlocks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Simpan ke Blok Kebun",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBlockId == null,
                        onClick = { onBlockSelected(null) },
                        label = { Text("Kebun Utama") }
                    )
                    gardenBlocks.forEach { block ->
                        FilterChip(
                            selected = selectedBlockId == block.id,
                            onClick = { onBlockSelected(block.id) },
                            label = { Text("${block.name} (${block.cropName})") }
                        )
                    }
                }
            }
        }

        when (scanState) {
            is ScanFlowState.Idle -> {
                LiveCameraOrGalleryCard(
                    hasCameraPermission = hasCameraPermission,
                    onRequestCameraPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onCaptureBitmap = onCameraCaptured,
                    onOpenGallery = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            is ScanFlowState.Preprocessing -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Prapemrosesan ROI, penyesuaian ukuran & kontras bercak daun...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            is ScanFlowState.PreviewReady -> {
                PreprocessedPreviewCard(
                    state = scanState,
                    isOfflineMode = isOfflineMode,
                    onRoiChanged = onRoiFractionChanged,
                    onAnalyzeOnline = { onRunDiagnosis(false) },
                    onAnalyzeOffline = { onRunDiagnosis(true) },
                    onPickAnother = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            is ScanFlowState.Analyzing -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            bitmap = scanState.preprocessed.roiEnhancedBitmap.asImageBitmap(),
                            contentDescription = "Daun sedang dianalisis",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        CircularProgressIndicator()
                        Text(
                            text = scanState.statusMessage,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            is ScanFlowState.ResultReady -> {
                DiagnosisResultCard(
                    state = scanState,
                    onAskExpertForum = { onAskExpertForum(scanState.diagnosis) },
                    onScanAgain = onResetScan
                )
            }

            is ScanFlowState.Error -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Analisis AI Terkendala",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = scanState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (scanState.preprocessed != null) {
                                Button(
                                    onClick = { onRunDiagnosis(true) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gunakan Mode Luring")
                                }
                            }
                            OutlinedButton(
                                onClick = onResetScan,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Ulangi")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCameraOrGalleryCard(
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onCaptureBitmap: (Bitmap) -> Unit,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var flashEnabled by remember { mutableStateOf(false) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0E1A13))
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                try {
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val imageCapture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCaptureRef = imageCapture

                                    cameraProvider.unbindAll()
                                    val camera = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageCapture
                                    )
                                    cameraRef = camera
                                } catch (e: Exception) {
                                    Log.e(SCAN_TAG, "CameraX bind failed", e)
                                }
                            }, ContextCompat.getMainExecutor(ctx))

                            previewView.setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                    val action = FocusMeteringAction.Builder(point)
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    cameraRef?.cameraControl?.startFocusAndMetering(action)
                                    focusTapOffset = Offset(event.x, event.y)
                                    v.performClick()
                                }
                                true
                            }
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Framing ROI Guide & Tap-to-Focus Reticle
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val guideW = size.width * 0.78f
                        val guideH = size.height * 0.74f
                        val left = (size.width - guideW) / 2f
                        val top = (size.height - guideH) / 2f
                        drawRoundRect(
                            color = Color(0xCC95D5B2),
                            topLeft = Offset(left, top),
                            size = Size(guideW, guideH),
                            cornerRadius = CornerRadius(24f, 24f),
                            style = Stroke(width = 4f)
                        )
                        focusTapOffset?.let { tap ->
                            drawCircle(
                                color = Color(0xFFFBBF24),
                                radius = 36f,
                                center = tap,
                                style = Stroke(width = 4f)
                            )
                        }
                    }

                    // Flash Control & Framing Hint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0x99000000),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Ketuk layar untuk fokus • Posisikan daun di bingkai",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Surface(
                            color = Color(0x99000000),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = {
                                    flashEnabled = !flashEnabled
                                    cameraRef?.cameraControl?.enableTorch(flashEnabled)
                                },
                                modifier = Modifier.testTag("camera_flash_button")
                            ) {
                                Icon(
                                    imageVector = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = "Lampu kilat kamera",
                                    tint = if (flashEnabled) Color(0xFFFBBF24) else Color.White
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = Color(0xFF95D5B2),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Aktifkan Kamera untuk Pindai Langsung",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Gunakan panduan bingkai auto-fokus & lampu kilat, atau unggah foto dari galeri di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD8F3DC)
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRequestCameraPermission,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("grant_camera_button")
                        ) {
                            Text("Izinkan Kamera")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val capture = imageCaptureRef
                        if (!hasCameraPermission || capture == null) {
                            onRequestCameraPermission()
                            return@Button
                        }
                        isCapturing = true
                        capture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bmp = imageProxyToBitmap(image)
                                    image.close()
                                    isCapturing = false
                                    if (bmp != null) onCaptureBitmap(bmp)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    Log.e(SCAN_TAG, "Capture failed", exception)
                                    isCapturing = false
                                }
                            }
                        )
                    },
                    enabled = !isCapturing,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(52.dp)
                        .testTag("capture_leaf_button")
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ambil Foto")
                    }
                }

                OutlinedButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("upload_gallery_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Galeri")
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees.toFloat()
    if (rotation == 0f) return decoded
    val matrix = Matrix().apply { postRotate(rotation) }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
}

@Composable
private fun PreprocessedPreviewCard(
    state: ScanFlowState.PreviewReady,
    isOfflineMode: Boolean,
    onRoiChanged: (Float) -> Unit,
    onAnalyzeOnline: () -> Unit,
    onAnalyzeOffline: () -> Unit,
    onPickAnother: () -> Unit
) {
    var showEnhanced by remember { mutableStateOf(true) }
    var sliderFraction by remember(state.roiFraction) { mutableStateOf(state.roiFraction) }
    val metrics = state.preprocessed.metrics

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Prapemrosesan ROI & Kontras", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = { showEnhanced = !showEnhanced }) {
                    Text(if (showEnhanced) "Lihat Asli" else "Lihat ROI")
                }
            }

            Image(
                bitmap = (if (showEnhanced) state.preprocessed.roiEnhancedBitmap else state.preprocessed.originalPreview)
                    .asImageBitmap(),
                contentDescription = "Pratinjau daun terproses",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(16.dp))
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fokus Area ROI", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "${(sliderFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Slider(
                    value = sliderFraction,
                    onValueChange = { sliderFraction = it },
                    onValueChangeFinished = { onRoiChanged(sliderFraction) },
                    valueRange = 0.55f..1.0f
                )
            }

            // Visual Spectrum Readout
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SpectrumMiniStat("Hijau", "${(metrics.healthyGreenRatio * 100).roundToInt()}%")
                    SpectrumMiniStat("Kuning", "${(metrics.yellowChlorosisRatio * 100).roundToInt()}%")
                    SpectrumMiniStat("Cokelat", "${(metrics.brownNecroticRatio * 100).roundToInt()}%")
                    SpectrumMiniStat("Putih", "${(metrics.whitePowderyRatio * 100).roundToInt()}%")
                }
            }

            if (!isOfflineMode) {
                Button(
                    onClick = onAnalyzeOnline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("analyze_ai_button")
                ) {
                    Icon(Icons.Default.Biotech, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Diagnosis Penyakit (Gemini AI)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onAnalyzeOffline,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("analyze_offline_button")
                ) {
                    Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mode Luring")
                }

                OutlinedButton(
                    onClick = onPickAnother,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Ganti Foto")
                }
            }
        }
    }
}

@Composable
private fun SpectrumMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DiagnosisResultCard(
    state: ScanFlowState.ResultReady,
    onAskExpertForum: () -> Unit,
    onScanAgain: () -> Unit
) {
    val diag = state.diagnosis
    val sevColor = when (diag.severity) {
        SeverityLevel.SEHAT -> MaterialTheme.colorScheme.primary
        SeverityLevel.RENDAH -> MaterialTheme.colorScheme.secondary
        SeverityLevel.SEDANG -> MaterialTheme.colorScheme.tertiary
        SeverityLevel.TINGGI -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = state.preprocessed.roiEnhancedBitmap.asImageBitmap(),
                    contentDescription = "Foto daun terdiagnosis",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = sevColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${diag.cropName} • ${diag.severity.labelId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sevColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = diag.diseaseName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${diag.pathogenType.labelId} • ${diag.analysisMode.labelId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Confidence Gauge
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Skor Keyakinan Diagnosis", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${diag.confidencePercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = sevColor
                    )
                }
                LinearProgressIndicator(
                    progress = { diag.confidencePercent / 100f },
                    color = sevColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            Text(
                text = diag.summary,
                style = MaterialTheme.typography.bodyMedium
            )

            if (diag.alternatives.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Kemungkinan Penyakit Mirip:", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        diag.alternatives.forEach { alt ->
                            Text("• $alt", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            TreatmentSectionCard(
                icon = Icons.Default.Spa,
                title = "Pengendalian Organik / Nabati",
                body = diag.organicTreatment,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )

            TreatmentSectionCard(
                icon = Icons.Default.Science,
                title = "Rekomendasi Kimiawi (Bahan Aktif)",
                body = diag.chemicalTreatment,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )

            TreatmentSectionCard(
                icon = Icons.Default.CheckCircle,
                title = "Tips Pencegahan & Pemupukan",
                body = diag.preventionTips,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onAskExpertForum,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ask_expert_from_scan_button")
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tanya Pakar")
                }

                Button(
                    onClick = onScanAgain,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Pindai Baru")
                }
            }
        }
    }
}

@Composable
private fun TreatmentSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = contentColor)
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = contentColor)
        }
    }
}
