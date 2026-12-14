package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryItem
import com.example.data.model.FinancialConstants
import com.example.domain.FinancialCalculator
import com.example.domain.MonthlyChartPoint
import com.example.ui.FilterState
import com.example.ui.WorkspaceState
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.InfoHintBanner
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TabularMoneyStyle

enum class MoreSubScreen {
    HUB, HARIAN, MINGGUAN, BULANAN, TAHUNAN, KATEGORI, DATA_SETTINGS
}

@Composable
fun MoreReportsRouterScreen(
    state: WorkspaceState.Ready,
    userEmail: String?,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onSavePeriodNote: (noteKey: String, content: String) -> Unit,
    onAddCategory: (nama: String, jenis: String) -> Unit,
    onUpdateCategoryGroup: (CategoryItem, String) -> Unit,
    onDeleteCategory: (CategoryItem) -> Unit,
    onSaveSettings: (namaUsaha: String, saldoAwal: Long, catatanUmum: String, operatorName: String) -> Unit,
    onExportExcel: () -> Unit,
    onExportCsv: (mode: String) -> Unit,
    onExportPdf: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportCsvText: (String) -> Unit,
    onImportBackupJsonText: (String) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    onSignOut: () -> Unit
) {
    var activeSub by remember { mutableStateOf(MoreSubScreen.HUB) }

    if (activeSub != MoreSubScreen.HUB) {
        BackHandler {
            activeSub = MoreSubScreen.HUB
        }
    }

    when (activeSub) {
        MoreSubScreen.HUB -> MoreHubMenu(
            onSelect = { activeSub = it },
            state = state
        )
        MoreSubScreen.HARIAN -> DailyReportSubScreen(
            state = state,
            onBack = { activeSub = MoreSubScreen.HUB },
            onUpdateFilters = onUpdateFilters,
            onSavePeriodNote = onSavePeriodNote,
            onExportCsv = { onExportCsv("harian") }
        )
        MoreSubScreen.MINGGUAN -> WeeklyReportSubScreen(
            state = state,
            onBack = { activeSub = MoreSubScreen.HUB },
            onUpdateFilters = onUpdateFilters,
            onSavePeriodNote = onSavePeriodNote,
            onExportCsv = { onExportCsv("mingguan") }
        )
        MoreSubScreen.BULANAN -> MonthlyReportSubScreen(
            state = state,
            onBack = { activeSub = MoreSubScreen.HUB },
            onUpdateFilters = onUpdateFilters,
            onSavePeriodNote = onSavePeriodNote,
            onExportCsv = { onExportCsv("bulanan") }
        )
        MoreSubScreen.TAHUNAN -> AnnualReportSubScreen(
            state = state,
            onBack = { activeSub = MoreSubScreen.HUB },
            onSavePeriodNote = onSavePeriodNote,
            onExportCsv = { onExportCsv("tahunan") }
        )
        MoreSubScreen.KATEGORI -> CategoriesSubScreen(
            state = state,
            onBack = { activeSub = MoreSubScreen.HUB },
            onAddCategory = onAddCategory,
            onUpdateCategoryGroup = onUpdateCategoryGroup,
            onDeleteCategory = onDeleteCategory
        )
        MoreSubScreen.DATA_SETTINGS -> DataAndSettingsSubScreen(
            state = state,
            userEmail = userEmail,
            onBack = { activeSub = MoreSubScreen.HUB },
            onSaveSettings = onSaveSettings,
            onExportExcel = onExportExcel,
            onExportCsv = { onExportCsv("trx") },
            onExportPdf = onExportPdf,
            onExportJsonBackup = onExportJsonBackup,
            onImportCsvText = onImportCsvText,
            onImportBackupJsonText = onImportBackupJsonText,
            onLoadSampleData = onLoadSampleData,
            onClearAllData = onClearAllData,
            onSignOut = onSignOut
        )
    }
}

@Composable
private fun MoreHubMenu(
    state: WorkspaceState.Ready,
    onSelect: (MoreSubScreen) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = "Laporan Periodik & Pengaturan",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .padding(bottom = 4.dp)
            )
        }
        val itemsList = listOf(
            Triple(MoreSubScreen.HARIAN, Icons.Filled.CalendarToday, "Laporan Harian" to "Rekap masuk/keluar per tanggal & catatan"),
            Triple(MoreSubScreen.MINGGUAN, Icons.Filled.DateRange, "Laporan Mingguan" to "Ringkasan Senin–Minggu sepanjang tahun"),
            Triple(MoreSubScreen.BULANAN, Icons.Filled.CalendarMonth, "Laporan Bulanan & Kategori" to "12 bulan, grafik & rekap per kategori"),
            Triple(MoreSubScreen.TAHUNAN, Icons.Filled.TrendingUp, "Laporan Tahunan" to "Pertumbuhan & laba bersih lintas tahun"),
            Triple(MoreSubScreen.KATEGORI, Icons.Filled.Label, "Kategori & Kelompok Laba Rugi" to "${state.categoriesIn.size + state.categoriesOut.size} kategori aktif"),
            Triple(MoreSubScreen.DATA_SETTINGS, Icons.Filled.Settings, "Data, Ekspor, Impor & Akun" to "Excel (.xlsx), CSV, PDF, JSON & riwayat aktivitas")
        )
        items(itemsList) { (target, icon, textPair) ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .clickable { onSelect(target) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(textPair.first, style = MaterialTheme.typography.titleMedium)
                        Text(
                            textPair.second,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    onExportCsv: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 840.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (onExportCsv != null) {
            OutlinedButton(onClick = onExportCsv) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSV")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyReportSubScreen(
    state: WorkspaceState.Ready,
    onBack: () -> Unit,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onSavePeriodNote: (noteKey: String, content: String) -> Unit,
    onExportCsv: () -> Unit
) {
    val finColors = LocalFinancialColors.current
    var monthExpanded by remember { mutableStateOf(false) }
    var editingNotePair by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { SubScreenTopBar("Laporan Harian", onBack, onExportCsv) }

        item {
            SectionCard(
                title = "${FinancialConstants.BULAN_INDONESIA[state.filters.harianMonth - 1]} ${state.filters.harianYear}",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExposedDropdownMenuBox(
                        expanded = monthExpanded,
                        onExpandedChange = { monthExpanded = !monthExpanded },
                        modifier = Modifier.weight(1.3f)
                    ) {
                        OutlinedTextField(
                            value = FinancialConstants.BULAN_INDONESIA[state.filters.harianMonth - 1],
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Bulan") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = monthExpanded,
                            onDismissRequest = { monthExpanded = false }
                        ) {
                            FinancialConstants.BULAN_INDONESIA.forEachIndexed { idx, name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        onUpdateFilters { it.copy(harianMonth = idx + 1) }
                                        monthExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    YearStepperField(
                        year = state.filters.harianYear,
                        onYearChange = { y -> onUpdateFilters { it.copy(harianYear = y) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !state.filters.harianShowAll,
                        onClick = { onUpdateFilters { it.copy(harianShowAll = false) } },
                        label = { Text("Berisi transaksi") }
                    )
                    FilterChip(
                        selected = state.filters.harianShowAll,
                        onClick = { onUpdateFilters { it.copy(harianShowAll = true) } },
                        label = { Text("Semua tanggal") }
                    )
                }
            }
        }

        if (state.dailyRows.isEmpty()) {
            item {
                InfoHintBanner(
                    text = "Tidak ada transaksi pada bulan ini.",
                    modifier = Modifier.widthIn(max = 840.dp)
                )
            }
        } else {
            items(state.dailyRows, key = { it.isoDate }) { row ->
                PeriodRowCard(
                    title = "${row.formattedDate} (${row.dayName})",
                    subtitle = "${row.count} trx • Saldo kumulatif: ${FinancialCalculator.formatRupiah(row.saldoKumulatif)}",
                    masuk = row.masuk,
                    keluar = row.keluar,
                    selisih = row.selisih,
                    note = row.note,
                    onEditNote = { editingNotePair = "h_${row.isoDate}" to row.note },
                    modifier = Modifier.widthIn(max = 840.dp)
                )
            }
        }
    }

    editingNotePair?.let { (key, initial) ->
        PeriodNoteDialog(
            initial = initial,
            onDismiss = { editingNotePair = null },
            onSave = { content ->
                onSavePeriodNote(key, content)
                editingNotePair = null
            }
        )
    }
}

@Composable
private fun WeeklyReportSubScreen(
    state: WorkspaceState.Ready,
    onBack: () -> Unit,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onSavePeriodNote: (noteKey: String, content: String) -> Unit,
    onExportCsv: () -> Unit
) {
    var editingNotePair by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { SubScreenTopBar("Laporan Mingguan", onBack, onExportCsv) }

        item {
            SectionCard(
                title = "Mingguan (Senin–Minggu)",
                tag = "Tahun ${state.filters.mingguanYear}",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                YearStepperField(
                    year = state.filters.mingguanYear,
                    onYearChange = { y -> onUpdateFilters { it.copy(mingguanYear = y) } }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !state.filters.mingguanShowAll,
                        onClick = { onUpdateFilters { it.copy(mingguanShowAll = false) } },
                        label = { Text("Berisi transaksi") }
                    )
                    FilterChip(
                        selected = state.filters.mingguanShowAll,
                        onClick = { onUpdateFilters { it.copy(mingguanShowAll = true) } },
                        label = { Text("Semua minggu") }
                    )
                }
            }
        }

        if (state.weeklyRows.isEmpty()) {
            item {
                InfoHintBanner(
                    text = "Tidak ada transaksi pada tahun ${state.filters.mingguanYear}.",
                    modifier = Modifier.widthIn(max = 840.dp)
                )
            }
        } else {
            items(state.weeklyRows, key = { it.week }) { row ->
                PeriodRowCard(
                    title = "Minggu ke-${row.week}",
                    subtitle = "${FinancialCalculator.formatTanggalIndo(row.startIso)} – ${FinancialCalculator.formatTanggalIndo(row.endIso)} • ${row.count} trx",
                    masuk = row.masuk,
                    keluar = row.keluar,
                    selisih = row.selisih,
                    note = row.note,
                    onEditNote = { editingNotePair = "m_${state.filters.mingguanYear}_${row.week}" to row.note },
                    modifier = Modifier.widthIn(max = 840.dp)
                )
            }
        }
    }

    editingNotePair?.let { (key, initial) ->
        PeriodNoteDialog(
            initial = initial,
            onDismiss = { editingNotePair = null },
            onSave = { content ->
                onSavePeriodNote(key, content)
                editingNotePair = null
            }
        )
    }
}

@Composable
private fun MonthlyReportSubScreen(
    state: WorkspaceState.Ready,
    onBack: () -> Unit,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onSavePeriodNote: (noteKey: String, content: String) -> Unit,
    onExportCsv: () -> Unit
) {
    val finColors = LocalFinancialColors.current
    var editingNotePair by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { SubScreenTopBar("Laporan Bulanan", onBack, onExportCsv) }

        item {
            SectionCard(
                title = "Tahun ${state.filters.bulananYear}",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                YearStepperField(
                    year = state.filters.bulananYear,
                    onYearChange = { y -> onUpdateFilters { it.copy(bulananYear = y) } }
                )
                Spacer(modifier = Modifier.height(14.dp))
                CashFlowBarChart(
                    points = state.monthlyRows.map {
                        MonthlyChartPoint(it.monthName.take(3), it.masuk, it.keluar)
                    }
                )
            }
        }

        items(state.monthlyRows, key = { it.monthIndex }) { row ->
            PeriodRowCard(
                title = row.monthName,
                subtitle = "${row.count} trx • Saldo: ${FinancialCalculator.formatRupiah(row.saldoKumulatif)} • ${String.format("%.1f", row.pctMasuk * 100)}% masuk / ${String.format("%.1f", row.pctKeluar * 100)}% keluar",
                masuk = row.masuk,
                keluar = row.keluar,
                selisih = row.selisih,
                note = row.note,
                onEditNote = { editingNotePair = "b_${state.filters.bulananYear}_${row.monthIndex}" to row.note },
                modifier = Modifier.widthIn(max = 840.dp)
            )
        }

        item {
            SectionCard(
                title = "Rekap Per Kategori (${state.filters.bulananYear})",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                if (state.categorySummaryRows.isEmpty()) {
                    Text("Belum ada transaksi tahun ini.", style = MaterialTheme.typography.bodySmall)
                } else {
                    state.categorySummaryRows.forEachIndexed { idx, c ->
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(c.kategori, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = c.kelompok,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Masuk: ${FinancialCalculator.formatRupiah(c.masuk)}", style = MaterialTheme.typography.bodySmall, color = finColors.income)
                                Text("Keluar: ${FinancialCalculator.formatRupiah(c.keluar)}", style = MaterialTheme.typography.bodySmall, color = finColors.expense)
                                Text("${c.count} trx", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (idx < state.categorySummaryRows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }

    editingNotePair?.let { (key, initial) ->
        PeriodNoteDialog(
            initial = initial,
            onDismiss = { editingNotePair = null },
            onSave = { content ->
                onSavePeriodNote(key, content)
                editingNotePair = null
            }
        )
    }
}

@Composable
private fun AnnualReportSubScreen(
    state: WorkspaceState.Ready,
    onBack: () -> Unit,
    onSavePeriodNote: (noteKey: String, content: String) -> Unit,
    onExportCsv: () -> Unit
) {
    var editingNotePair by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { SubScreenTopBar("Laporan Tahunan", onBack, onExportCsv) }

        item {
            SectionCard(
                title = "Grafik Perbandingan Tahunan",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                CashFlowBarChart(
                    points = state.annualRows.map {
                        MonthlyChartPoint(it.year.toString(), it.masuk, it.keluar)
                    }
                )
            }
        }

        items(state.annualRows, key = { it.year }) { row ->
            val gText = if (row.growth == null) "—" else "${if (row.growth >= 0) "+" else ""}${String.format("%.1f", row.growth * 100)}%"
            PeriodRowCard(
                title = "Tahun ${row.year}",
                subtitle = "${row.count} trx • Saldo akhir: ${FinancialCalculator.formatRupiah(row.saldoAkhir)} • Laba bersih: ${FinancialCalculator.formatRupiah(row.labaBersih)} • Pertumbuhan: $gText",
                masuk = row.masuk,
                keluar = row.keluar,
                selisih = row.selisih,
                note = row.note,
                onEditNote = { editingNotePair = "y_${row.year}" to row.note },
                modifier = Modifier.widthIn(max = 840.dp)
            )
        }
    }

    editingNotePair?.let { (key, initial) ->
        PeriodNoteDialog(
            initial = initial,
            onDismiss = { editingNotePair = null },
            onSave = { content ->
                onSavePeriodNote(key, content)
                editingNotePair = null
            }
        )
    }
}

@Composable
private fun PeriodRowCard(
    title: String,
    subtitle: String,
    masuk: Long,
    keluar: Long,
    selisih: Long,
    note: String,
    onEditNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finColors = LocalFinancialColors.current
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
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onEditNote) {
                    Icon(Icons.Filled.EditNote, contentDescription = "Tulis catatan", tint = finColors.gold)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Masuk: ${FinancialCalculator.formatRupiah(masuk)}", style = TabularMoneyStyle.copy(fontSize = 12.sp), color = finColors.income)
                Text("Keluar: ${FinancialCalculator.formatRupiah(keluar)}", style = TabularMoneyStyle.copy(fontSize = 12.sp), color = finColors.expense)
            }
            Text(
                text = "Selisih: ${FinancialCalculator.formatRupiah(selisih)}",
                style = TabularMoneyStyle.copy(fontSize = 12.5.sp),
                color = if (selisih >= 0) finColors.income else finColors.expense
            )
            if (note.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = finColors.goldContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Catatan: $note",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodNoteDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catatan Periode", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Catatan / Keterangan") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
