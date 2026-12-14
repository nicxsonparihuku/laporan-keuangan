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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.FinancialCalculator
import com.example.ui.WorkspaceState
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionCard
import com.example.ui.theme.LocalFinancialColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.TabularMoneyStyle

@Composable
fun DashboardScreen(
    state: WorkspaceState.Ready,
    onExportExcel: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onLoadSampleData: () -> Unit,
    onSaveGeneralNote: (String) -> Unit
) {
    val finColors = LocalFinancialColors.current
    var noteDraft by remember(state.settings.catatanUmum) {
        mutableStateOf(state.settings.catatanUmum)
    }
    LaunchedEffect(state.settings.catatanUmum) {
        noteDraft = state.settings.catatanUmum
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Export banner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary, SlateBlue)))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Unduh Laporan Lengkap",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Excel (9 sheet) • CSV Buku Kas • PDF Ringkasan",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportExcel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_excel_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = NavyPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Excel", maxLines = 1)
                    }
                    Button(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.92f),
                            contentColor = NavyPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV", maxLines = 1)
                    }
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.92f),
                            contentColor = NavyPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF", maxLines = 1)
                    }
                }
            }
        }

        if (state.rawTransactions.isEmpty() && state.debtsAll.isEmpty()) {
            item {
                SectionCard(
                    title = "Mulai Cepat",
                    modifier = Modifier.widthIn(max = 840.dp)
                ) {
                    Text(
                        text = "Buku kas masih kosong. Anda dapat langsung mencatat transaksi di tab Kas atau memuat data contoh untuk melihat semua laporan terisi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = onLoadSampleData,
                        enabled = !state.isBusy,
                        modifier = Modifier.testTag("load_sample_data_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Muat Data Contoh (14 Transaksi + 5 Hutang/Piutang)")
                    }
                }
            }
        }

        // Row 1 KPIs: Saldo Awal & Saldo Akhir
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
                        label = "Saldo Awal",
                        value = FinancialCalculator.formatRupiah(state.settings.saldoAwal),
                        subtitle = "Kas + bank awal",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Saldo Akhir",
                        value = FinancialCalculator.formatRupiah(state.cashTotals.saldoAkhir),
                        subtitle = if (state.cashTotals.saldoAkhir >= 0) "Posisi kas sehat" else "Kas minus",
                        accentColor = finColors.gold,
                        valueColor = if (state.cashTotals.saldoAkhir >= 0) MaterialTheme.colorScheme.primary else finColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Total Uang Masuk",
                        value = FinancialCalculator.formatRupiah(state.cashTotals.totalMasuk),
                        subtitle = "${state.cashTotals.countMasuk} transaksi",
                        accentColor = finColors.income,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Total Uang Keluar",
                        value = FinancialCalculator.formatRupiah(state.cashTotals.totalKeluar),
                        subtitle = "${state.cashTotals.countKeluar} transaksi",
                        accentColor = finColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val curYr = FinancialCalculator.currentYear()
                    KpiMetricCard(
                        label = "Laba Bersih ($curYr)",
                        value = FinancialCalculator.formatRupiah(state.currentYearNetProfit.labaBersih),
                        subtitle = "Margin ${String.format("%.1f", state.currentYearNetProfit.marginBersih * 100)}%",
                        accentColor = finColors.profit,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Jatuh Tempo / Lewat",
                        value = "${state.debtSummary.perluTindakCount}",
                        subtitle = "${state.debtSummary.terlambatCount} terlambat",
                        accentColor = finColors.gold,
                        valueColor = if (state.debtSummary.terlambatCount > 0) finColors.expense else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        label = "Piutang Aktif",
                        value = FinancialCalculator.formatRupiah(state.debtSummary.totalPiutangSisa),
                        subtitle = "${state.debtSummary.activePiutangCount} pihak",
                        accentColor = finColors.income,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = "Hutang Aktif",
                        value = FinancialCalculator.formatRupiah(state.debtSummary.totalHutangSisa),
                        subtitle = "${state.debtSummary.activeHutangCount} pihak",
                        accentColor = finColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Period Summary Card
        item {
            SectionCard(
                title = "Ringkasan Per Periode",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                state.periodSummaryRows.forEachIndexed { idx, row ->
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.count} trx",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Masuk: ${FinancialCalculator.formatRupiah(row.masuk)}",
                                style = TabularMoneyStyle.copy(fontSize = 12.sp),
                                color = finColors.income
                            )
                            Text(
                                text = "Keluar: ${FinancialCalculator.formatRupiah(row.keluar)}",
                                style = TabularMoneyStyle.copy(fontSize = 12.sp),
                                color = finColors.expense
                            )
                        }
                        Text(
                            text = "Selisih: ${FinancialCalculator.formatRupiah(row.selisih)}",
                            style = TabularMoneyStyle.copy(fontSize = 12.5.sp),
                            color = if (row.selisih >= 0) finColors.income else finColors.expense
                        )
                    }
                    if (idx < state.periodSummaryRows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // 6-month Bar Chart
        item {
            SectionCard(
                title = "Grafik 6 Bulan Terakhir",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                CashFlowBarChart(points = state.last6MonthsChart)
            }
        }

        // Top 5 Expenses
        item {
            SectionCard(
                title = "5 Pengeluaran Terbesar",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                if (state.topExpenses.isEmpty()) {
                    Text(
                        text = "Belum ada pengeluaran tercatat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val totalKeluar = state.cashTotals.totalKeluar
                    state.topExpenses.forEachIndexed { idx, cat ->
                        val pct = if (totalKeluar > 0) (cat.keluar * 100.0 / totalKeluar) else 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. ${cat.kategori}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FinancialCalculator.formatRupiah(cat.keluar),
                                    style = TabularMoneyStyle.copy(fontSize = 13.sp),
                                    color = finColors.expense
                                )
                                Text(
                                    text = "${String.format("%.1f", pct)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < state.topExpenses.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }

        // General Evaluation Note
        item {
            SectionCard(
                title = "Catatan Umum / Evaluasi Keuangan",
                modifier = Modifier.widthIn(max = 840.dp)
            ) {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    placeholder = {
                        Text("Contoh: Laba bulan ini naik, tetapi piutang menumpuk — perlu penagihan.")
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = finColors.goldContainer.copy(alpha = 0.6f),
                        unfocusedContainerColor = finColors.goldContainer.copy(alpha = 0.45f),
                        focusedBorderColor = finColors.noteBorder,
                        unfocusedBorderColor = finColors.noteBorder
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = { onSaveGeneralNote(noteDraft) },
                        enabled = !state.isBusy && noteDraft != state.settings.catatanUmum,
                        modifier = Modifier.testTag("save_general_note_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan Catatan")
                    }
                }
            }
        }
    }
}
