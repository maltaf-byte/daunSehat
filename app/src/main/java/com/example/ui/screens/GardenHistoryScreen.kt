package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.model.AnalysisMode
import com.example.data.model.BlockHealthStatus
import com.example.data.model.GardenBlock
import com.example.data.model.ScanRecord
import com.example.data.model.SeverityLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryGroupMode(val label: String) {
    BY_BLOCK("Per Blok Lahan"),
    BY_CROP("Per Komoditas"),
    ALL("Semua Riwayat")
}

@Composable
fun GardenHistoryScreen(
    gardenBlocks: List<GardenBlock>,
    scanHistory: List<ScanRecord>,
    currentLocationName: String,
    onAddBlock: (name: String, crop: String, areaHa: String, notes: String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onDeleteScan: (String) -> Unit,
    onNavigateToScanForBlock: (String?) -> Unit
) {
    var groupMode by remember { mutableStateOf(HistoryGroupMode.BY_BLOCK) }
    var showAddBlockDialog by remember { mutableStateOf(false) }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddBlockDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_garden_block_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Blok Kebun")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Catatan Kebun & Riwayat",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${gardenBlocks.size} blok lahan • ${scanHistory.size} riwayat pemindaian",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddBlockDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_block_header_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Blok")
                    }
                }
            }

            // Garden Blocks Strip
            item {
                Text(
                    text = "Daftar Blok Lahan ($currentLocationName)",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (gardenBlocks.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Yard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text("Belum ada blok kebun terdaftar", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Tambahkan blok lahan (misal: Blok Cabai Koto Tangah) untuk mengelompokkan riwayat pemindaian daun.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(gardenBlocks, key = { it.id }) { block ->
                    GardenBlockCard(
                        block = block,
                        onScanForBlock = { onNavigateToScanForBlock(block.id) },
                        onDelete = { onDeleteBlock(block.id) }
                    )
                }
            }

            // History Grouping Switch
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Riwayat Pemindaian Daun", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryGroupMode.entries.forEach { mode ->
                        FilterChip(
                            selected = groupMode == mode,
                            onClick = { groupMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            if (scanHistory.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Eco,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text("Belum ada riwayat pemindaian", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Hasil pindai kamera atau galeri akan tersimpan otomatis lengkap dengan foto thumbnail dan rekomendasi penanganan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onNavigateToScanForBlock(null) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Mulai Pindai Daun")
                            }
                        }
                    }
                }
            } else {
                when (groupMode) {
                    HistoryGroupMode.ALL -> {
                        items(scanHistory, key = { it.id }) { scan ->
                            ScanHistoryItemCard(
                                scan = scan,
                                dateFmt = dateFmt,
                                onDelete = { onDeleteScan(scan.id) }
                            )
                        }
                    }

                    HistoryGroupMode.BY_BLOCK -> {
                        val grouped = scanHistory.groupBy { it.blockName.ifBlank { "Kebun Utama" } }
                        grouped.forEach { (blockLabel, records) ->
                            item(key = "header_block_$blockLabel") {
                                GroupSectionHeader(title = blockLabel, count = records.size)
                            }
                            items(records, key = { "b_${blockLabel}_${it.id}" }) { scan ->
                                ScanHistoryItemCard(
                                    scan = scan,
                                    dateFmt = dateFmt,
                                    onDelete = { onDeleteScan(scan.id) }
                                )
                            }
                        }
                    }

                    HistoryGroupMode.BY_CROP -> {
                        val grouped = scanHistory.groupBy { it.cropName.ifBlank { "Lainnya" } }
                        grouped.forEach { (cropLabel, records) ->
                            item(key = "header_crop_$cropLabel") {
                                GroupSectionHeader(title = cropLabel, count = records.size)
                            }
                            items(records, key = { "c_${cropLabel}_${it.id}" }) { scan ->
                                ScanHistoryItemCard(
                                    scan = scan,
                                    dateFmt = dateFmt,
                                    onDelete = { onDeleteScan(scan.id) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddBlockDialog) {
        AddGardenBlockDialog(
            onConfirm = { name, crop, area, notes ->
                onAddBlock(name, crop, area, notes)
                showAddBlockDialog = false
            },
            onDismiss = { showAddBlockDialog = false }
        )
    }
}

@Composable
private fun GroupSectionHeader(title: String, count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text("$count pindai", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun GardenBlockCard(
    block: GardenBlock,
    onScanForBlock: () -> Unit,
    onDelete: () -> Unit
) {
    val status = BlockHealthStatus.fromRaw(block.healthStatus)
    val badgeColor = when (status) {
        BlockHealthStatus.SEHAT -> MaterialTheme.colorScheme.primary
        BlockHealthStatus.WASPADA -> MaterialTheme.colorScheme.tertiary
        BlockHealthStatus.TERINFEKSI -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(block.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${block.cropName} • ${block.areaHa} ha • ${block.scanCount} pindai",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = status.labelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (block.notes.isNotBlank()) {
                Text(
                    text = block.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onScanForBlock) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pindai Blok Ini")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus blok",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanHistoryItemCard(
    scan: ScanRecord,
    dateFmt: SimpleDateFormat,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val thumbBitmap = remember(scan.thumbnailBase64) {
        val raw = scan.thumbnailBase64
        if (raw.isNullOrBlank()) null
        else try {
            val bytes = Base64.decode(raw, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
    val severity = SeverityLevel.fromRaw(scan.severity)
    val sevColor = when (severity) {
        SeverityLevel.SEHAT -> MaterialTheme.colorScheme.primary
        SeverityLevel.RENDAH -> MaterialTheme.colorScheme.secondary
        SeverityLevel.SEDANG -> MaterialTheme.colorScheme.tertiary
        SeverityLevel.TINGGI -> MaterialTheme.colorScheme.error
    }
    val dateLabel = remember(scan.createdAt) {
        val d = scan.createdAt?.toDate() ?: Date()
        dateFmt.format(d)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap.asImageBitmap(),
                        contentDescription = "Thumbnail daun ${scan.cropName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Eco,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${scan.cropName} • ${scan.diseaseName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${scan.blockName} • ${scan.confidencePercent}% keyakinan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${scan.locationName} • $dateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        color = sevColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = severity.labelId,
                            style = MaterialTheme.typography.labelSmall,
                            color = sevColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Rincian"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Mode: ${AnalysisMode.fromRaw(scan.analysisMode).labelId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(scan.summary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Organik: ${scan.organicTreatment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Kimiawi: ${scan.chemicalTreatment}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Pencegahan: ${scan.preventionTips}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDelete) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddGardenBlockDialog(
    onConfirm: (name: String, crop: String, areaHa: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var crop by remember { mutableStateOf(PlantCatalogRepository.supportedCrops.first().name) }
    var areaHa by remember { mutableStateOf("1.0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Blok Kebun / Lahan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Blok (mis. Blok A - Lubuk Minturun)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Komoditas Utama:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlantCatalogRepository.supportedCrops.forEach { item ->
                        FilterChip(
                            selected = crop == item.name,
                            onClick = { crop = item.name },
                            label = { Text(item.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = areaHa,
                    onValueChange = { areaHa = it },
                    label = { Text("Luas Lahan (Hektar)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Pemupukan / Irigasi (Opsional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, crop, areaHa, notes) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Simpan Blok")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
