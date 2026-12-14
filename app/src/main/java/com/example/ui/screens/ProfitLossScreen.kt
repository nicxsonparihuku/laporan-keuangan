package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinancialConstants
import com.example.domain.FinancialCalculator
import com.example.ui.FilterState
import com.example.ui.ProfitLossPeriodMode
import com.example.ui.WorkspaceState
import com.example.ui.components.InfoHintBanner
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionCard
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.TabularMoneyStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfitLossScreen(
    state: WorkspaceState.Ready,
    onUpdateFilters: ((FilterState) -> FilterState) -> Unit,
    onExportCsv: () -> Unit
) {
    val finColors = LocalFinancialColors.current
    val lr = state.profitLossReport
    var monthExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            SectionCard(
                title = "Laporan Laba Rugi",
                tag = state.profitLossLabel,
                modifier = Modifier.widthIn(max = 840.dp),
                action = {
                    OutlinedButton(onClick = onExportCsv) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV")
                    }
                }
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        ProfitLossPeriodMode.BULAN to "Bulanan",
                        ProfitLossPeriodMode.TAHUN to "Tahunan",
                        ProfitLossPeriodMode.RENTANG to "Rentang"
                    ).forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = state.filters.lrMode == mode,
                            onClick = { onUpdateFilters { it.copy(lrMode = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (state.filters.lrMode) {
                    ProfitLossPeriodMode.BULAN -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = monthExpanded,
                                onExpandedChange = { monthExpanded = !monthExpanded },
                                modifier = Modifier.weight(1.4f)
                            ) {
                                OutlinedTextField(
                                    value = FinancialConstants.BULAN_INDONESIA[state.filters.lrMonth - 1],
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Bulan") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor()
                                )
                                ExposedDropdownMenu(
                                    expanded = monthExpanded,
                                    onDismissRequest = { monthExpanded = false }
                                ) {
                                    FinancialConstants.BULAN_INDONESIA.forEachIndexed { idx, name ->
                                        DropdownMenuItem(
                                            text = { Text(name) },
                                            onClick = {
                                                onUpdateFilters { it.copy(lrMonth = idx + 1) }
                                                monthExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            YearStepperField(
                                year = state.filters.lrYear,
                                onYearChange = { y -> onUpdateFilters { it.copy(lrYear = y) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ProfitLossPeriodMode.TAHUN -> {
                        YearStepperField(
                            year = state.filters.lrYear,
                            onYearChange = { y -> onUpdateFilters { it.copy(lrYear = y) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ProfitLossPeriodMode.RENTANG -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IsoDatePickerField(
                                label = "Dari",
                                isoDate = state.filters.lrFromIso,
                                onDateSelected = { d -> onUpdateFilters { it.copy(lrFromIso = d) } },
                                modifier = Modifier.weight(1f)
                            )
                            IsoDatePickerField(
                                label = "Sampai",
                                isoDate = state.filters.lrToIso,
                                onDateSelected = { d -> onUpdateFilters { it.copy(lrToIso = d) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                InfoHintBanner(
                    text = "Laba rugi dihitung berbasis kas. Setoran modal, pinjaman, prive, aset, dan angsuran pokok tidak dihitung sebagai pendapatan/biaya (atur di menu Kategori)."
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Statement Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    LrHeaderRow("A. PENDAPATAN")
                    if (lr.rincianPendapatan.isEmpty()) {
                        LrItemRow("Belum ada pendapatan", 0L, isSub = true)
                    } else {
                        lr.rincianPendapatan.forEach { (k, v) -> LrItemRow(k, v, isSub = true) }
                    }
                    LrItemRow("Total Pendapatan", lr.totalPendapatan, isTotal = true, valueColor = finColors.income)

                    LrHeaderRow("B. HARGA POKOK PENJUALAN (HPP)")
                    if (lr.rincianHpp.isEmpty()) {
                        LrItemRow("Tidak ada HPP", 0L, isSub = true)
                    } else {
                        lr.rincianHpp.forEach { (k, v) -> LrItemRow(k, v, isSub = true) }
                    }
                    LrItemRow("Total HPP", lr.hpp, isTotal = true, valueColor = finColors.expense)
                    LrItemRow(
                        "LABA KOTOR (Pendapatan Usaha - HPP)",
                        lr.labaKotor,
                        isTotal = true,
                        valueColor = if (lr.labaKotor >= 0) finColors.income else finColors.expense
                    )

                    LrHeaderRow("C. BIAYA OPERASIONAL")
                    if (lr.rincianBiaya.isEmpty()) {
                        LrItemRow("Tidak ada biaya operasional", 0L, isSub = true)
                    } else {
                        lr.rincianBiaya.forEach { (k, v) -> LrItemRow(k, v, isSub = true) }
                    }
                    LrItemRow("Total Biaya Operasional", lr.biayaOperasional, isTotal = true, valueColor = finColors.expense)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lr.labaBersih >= 0) "LABA BERSIH" else "RUGI BERSIH",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = FinancialCalculator.formatRupiah(lr.labaBersih),
                            style = TabularMoneyStyle.copy(fontSize = 17.sp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    if (lr.bukanPendapatan > 0L || lr.bukanBiaya > 0L) {
                        LrHeaderRow("NON-OPERASIONAL (DI LUAR LABA RUGI)")
                        if (lr.bukanPendapatan > 0L) {
                            LrItemRow("Penerimaan bukan pendapatan (modal/pinjaman/aset)", lr.bukanPendapatan, isSub = true)
                        }
                        if (lr.bukanBiaya > 0L) {
                            LrItemRow("Pengeluaran bukan biaya (prive/aset/angsuran)", lr.bukanBiaya, isSub = true)
                        }
                    }
                }
            }
        }

        // 4 KPI Cards
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Laba Kotor",
                        value = FinancialCalculator.formatRupiah(lr.labaKotor),
                        subtitle = "Margin ${String.format("%.1f", lr.marginKotor * 100)}%",
                        accentColor = finColors.income,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Laba Bersih",
                        value = FinancialCalculator.formatRupiah(lr.labaBersih),
                        subtitle = "Margin ${String.format("%.1f", lr.marginBersih * 100)}% • ${lr.transactionCount} trx",
                        accentColor = finColors.profit,
                        valueColor = if (lr.labaBersih >= 0) finColors.profit else finColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val biayaPct = if (lr.totalPendapatan > 0) "${String.format("%.1f", lr.biayaOperasional * 100.0 / lr.totalPendapatan)}% dr pendapatan" else "—"
                    KpiMetricCard(
                        label = "Biaya Operasional",
                        value = FinancialCalculator.formatRupiah(lr.biayaOperasional),
                        subtitle = biayaPct,
                        accentColor = finColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "BEP Bulanan",
                        value = if (lr.marginKotor > 0) FinancialCalculator.formatRupiah(state.profitLossBepMonthly) else "—",
                        subtitle = "Omzet minimal impas",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Monthly Comparison
        item {
            SectionCard(
                title = "Perbandingan Laba per Bulan",
                tag = "Tahun ${state.filters.lrYear}",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                state.monthlyProfitLoss.forEachIndexed { idx, row ->
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.monthName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Laba Bersih: ${FinancialCalculator.formatRupiah(row.labaBersih)}",
                                style = TabularMoneyStyle.copy(fontSize = 13.sp),
                                color = if (row.labaBersih >= 0) finColors.income else finColors.expense
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Pend: ${FinancialCalculator.formatCompactIdr(row.pendapatan)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "HPP: ${FinancialCalculator.formatCompactIdr(row.hpp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Biaya: ${FinancialCalculator.formatCompactIdr(row.biayaOperasional)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${String.format("%.1f", row.marginBersih * 100)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = finColors.profit
                            )
                        }
                    }
                    if (idx < state.monthlyProfitLoss.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LrHeaderRow(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun LrItemRow(
    label: String,
    amount: Long,
    isSub: Boolean = false,
    isTotal: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isTotal) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(
                start = if (isSub) 24.dp else 14.dp,
                end = 14.dp,
                top = 9.dp,
                bottom = 9.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (isTotal) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = if (isSub) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = FinancialCalculator.formatRupiah(amount),
            style = TabularMoneyStyle.copy(
                fontSize = if (isTotal) 13.5.sp else 12.5.sp,
                fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Medium
            ),
            color = valueColor
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
}

@Composable
fun YearStepperField(
    year: Int,
    onYearChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onYearChange((year - 1).coerceAtLeast(2000)) }) {
                Text("-", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Tahun $year",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = { onYearChange((year + 1).coerceAtMost(2100)) }) {
                Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
