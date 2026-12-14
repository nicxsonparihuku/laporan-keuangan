package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryItem
import com.example.data.model.FinancialConstants
import com.example.domain.FinancialCalculator
import com.example.ui.WorkspaceState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.InfoHintBanner
import com.example.ui.components.SectionCard
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TabularMoneyStyle
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesSubScreen(
    state: WorkspaceState.Ready,
    onBack: () -> Unit,
    onAddCategory: (nama: String, jenis: String) -> Unit,
    onUpdateCategoryGroup: (CategoryItem, String) -> Unit,
    onDeleteCategory: (CategoryItem) -> Unit
) {
    var selectedJenis by remember { mutableStateOf("Masuk") }
    var newName by remember { mutableStateOf("") }
    var deletingCat by remember { mutableStateOf<CategoryItem?>(null) }

    val activeList = if (selectedJenis == "Masuk") state.categoriesIn else state.categoriesOut
    val groupChoices = if (selectedJenis == "Masuk") FinancialConstants.KELOMPOK_MASUK else FinancialConstants.KELOMPOK_KELUAR

    val usageMap = remember(state.rawTransactions) {
        state.rawTransactions.groupBy { it.kategori }
            .mapValues { (_, list) -> list.sumOf { it.nominal } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Text("Kelola Kategori", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            InfoHintBanner(
                text = "Kelompok Laba Rugi menentukan bagaimana setiap kategori dihitung di laporan Laba Rugi.",
                modifier = Modifier.widthIn(max = 840.dp)
            )
        }

        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
            ) {
                listOf("Masuk" to "Uang Masuk (${state.categoriesIn.size})", "Keluar" to "Uang Keluar (${state.categoriesOut.size})")
                    .forEachIndexed { idx, (k, lbl) ->
                        SegmentedButton(
                            selected = selectedJenis == k,
                            onClick = { selectedJenis = k },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(lbl)
                        }
                    }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Nama kategori baru") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onAddCategory(newName.trim(), selectedJenis)
                                newName = ""
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }
            }
        }

        items(activeList, key = { it.id }) { cat ->
            CategoryRowCard(
                category = cat,
                groupChoices = groupChoices,
                totalUsed = usageMap[cat.nama] ?: 0L,
                onGroupChange = { newGroup -> onUpdateCategoryGroup(cat, newGroup) },
                onDelete = { deletingCat = cat },
                modifier = Modifier.widthIn(max = 840.dp)
            )
        }
    }

    deletingCat?.let { target ->
        ConfirmDialog(
            title = "Hapus Kategori",
            message = "Hapus kategori \"${target.nama}\"? Transaksi lama tidak terhapus.",
            confirmText = "Hapus",
            isDestructive = true,
            onConfirm = {
                onDeleteCategory(target)
                deletingCat = null
            },
            onDismiss = { deletingCat = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryRowCard(
    category: CategoryItem,
    groupChoices: List<String>,
    totalUsed: Long,
    onGroupChange: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finColors = LocalFinancialColors.current
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(category.nama, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Terpakai: ${FinancialCalculator.formatRupiah(totalUsed)}",
                        style = TabularMoneyStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Hapus kategori", tint = finColors.expense)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = category.kelompok,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kelompok Laba Rugi") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    groupChoices.forEach { g ->
                        DropdownMenuItem(
                            text = { Text(g) },
                            onClick = {
                                onGroupChange(g)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DataAndSettingsSubScreen(
    state: WorkspaceState.Ready,
    userEmail: String?,
    onBack: () -> Unit,
    onSaveSettings: (namaUsaha: String, saldoAwal: Long, catatanUmum: String, operatorName: String) -> Unit,
    onExportExcel: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportCsvText: (String) -> Unit,
    onImportBackupJsonText: (String) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val finColors = LocalFinancialColors.current

    var namaUsaha by remember(state.settings.namaUsaha) { mutableStateOf(state.settings.namaUsaha) }
    var saldoAwalText by remember(state.settings.saldoAwal) { mutableStateOf(state.settings.saldoAwal.toString()) }
    var operatorName by remember(state.settings.operatorName) { mutableStateOf(state.settings.operatorName) }

    LaunchedEffect(state.settings) {
        namaUsaha = state.settings.namaUsaha
        saldoAwalText = state.settings.saldoAwal.toString()
        operatorName = state.settings.operatorName
    }

    var confirmClear by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!text.isNullOrBlank()) onImportCsvText(text)
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!text.isNullOrBlank()) onImportBackupJsonText(text)
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("in", "ID")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Text("Data, Ekspor & Pengaturan", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            SectionCard(
                title = "Identitas & Saldo Awal",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                OutlinedTextField(
                    value = namaUsaha,
                    onValueChange = { namaUsaha = it },
                    label = { Text("Nama Usaha / Pemilik") },
                    placeholder = { Text("Usaha Saya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = saldoAwalText,
                    onValueChange = { s -> saldoAwalText = s.filter { it.isDigit() || it == '-' } },
                    label = { Text("Saldo Awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = operatorName,
                    onValueChange = { operatorName = it },
                    label = { Text("Nama Operator / Pencatat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveSettings(
                            namaUsaha.trim(),
                            saldoAwalText.toLongOrNull() ?: 0L,
                            state.settings.catatanUmum,
                            operatorName.trim().ifBlank { "Pemilik" }
                        )
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Pengaturan")
                }
            }
        }

        item {
            SectionCard(
                title = "Unduh & Bagikan Laporan",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                InfoHintBanner(
                    text = "File Excel berisi 9 sheet (Ringkasan, Transaksi, Laba Rugi, Hutang Piutang, Harian, Mingguan, Bulanan, Tahunan, Rekap Kategori)."
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportExcel,
                        colors = ButtonDefaults.buttonColors(containerColor = finColors.income),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Unduh Excel (.xlsx) — Semua Laporan")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV Kas")
                        }
                        OutlinedButton(onClick = onExportPdf, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF Laporan")
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Backup, Impor & Data Contoh",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportJsonBackup, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Unduh Backup Lengkap (.json)")
                    }
                    OutlinedButton(
                        onClick = { jsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gabungkan Transaksi dari File JSON")
                    }
                    OutlinedButton(
                        onClick = { csvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Impor Transaksi dari CSV")
                    }
                    Text(
                        text = "Format CSV: Tanggal;Jenis;Kategori;Keterangan;Metode;Uang Masuk;Uang Keluar (pemisah titik-koma, YYYY-MM-DD)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onLoadSampleData,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Muat Data Contoh")
                    }
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        enabled = !state.isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = finColors.expense),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Hapus Semua Data Transaksi")
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Riwayat Aktivitas",
                tag = "${state.activityLogs.size} terbaru",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                if (state.activityLogs.isEmpty()) {
                    Text("Belum ada aktivitas.", style = MaterialTheme.typography.bodySmall)
                } else {
                    state.activityLogs.take(25).forEachIndexed { idx, log ->
                        val timeText = log.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Baru saja"
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(log.aksi, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                "$timeText • ${log.actor}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < minOf(24, state.activityLogs.lastIndex)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Akun Cloud",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                Text(
                    text = "Masuk sebagai: ${userEmail ?: state.settings.operatorName}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = finColors.expense),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar Akun Google")
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Hapus Semua Data",
            message = "Hapus semua transaksi, hutang-piutang, pembayaran, dan catatan periode? Kategori dan akun tetap aman.",
            confirmText = "Hapus Semua",
            isDestructive = true,
            onConfirm = {
                onClearAllData()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = "Keluar Akun",
            message = "Keluar dari akun Google saat ini?",
            confirmText = "Keluar",
            isDestructive = true,
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false }
        )
    }
}
