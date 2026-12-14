package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.BusinessSettings
import com.example.data.model.CategoryItem
import com.example.data.model.FinancialConstants
import com.example.data.model.FinancialTransaction
import com.example.data.model.PeriodNote
import com.example.domain.DebtWithStatus
import com.example.domain.FinancialCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportSnapshot(
    val settings: BusinessSettings,
    val transactions: List<FinancialTransaction>,
    val debts: List<DebtWithStatus>,
    val categories: List<CategoryItem>,
    val periodNotes: Map<String, PeriodNote>,
    val selectedMonth: Int,
    val selectedYear: Int,
    val profitLossStartIso: String,
    val profitLossEndIso: String,
    val profitLossLabel: String
)

object ReportExporter {

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun stampPrefix(namaUsaha: String): String {
        val clean = namaUsaha.ifBlank { "Laporan-Keuangan" }
            .replace(Regex("[^\\w\\- ]"), "")
            .replace(Regex("\\s+"), "-")
        val today = FinancialCalculator.todayIso().replace("-", "")
        return "${clean}_$today"
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /* ============================================================
       CSV EXPORT & IMPORT
       ============================================================ */
    private fun csvEscape(v: Any?): String {
        val s = v?.toString() ?: ""
        return if (s.contains(';') || s.contains('"') || s.contains('\n')) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else s
    }

    private fun buildCsvText(rows: List<List<Any?>>): String {
        val sb = StringBuilder("\uFEFF")
        rows.forEachIndexed { idx, row ->
            sb.append(row.joinToString(";") { csvEscape(it) })
            if (idx < rows.lastIndex) sb.append("\r\n")
        }
        return sb.toString()
    }

    fun exportCsvReport(context: Context, mode: String, snap: ExportSnapshot): File {
        val judul = snap.settings.namaUsaha.ifBlank { "Usaha Saya" }
        val sorted = FinancialCalculator.sortChronological(snap.transactions)
        val rows = mutableListOf<List<Any?>>()
        val fileName: String

        when (mode) {
            "lr" -> {
                val lr = FinancialCalculator.computeProfitLoss(
                    sorted, snap.categories, snap.profitLossStartIso, snap.profitLossEndIso
                )
                rows += listOf("LAPORAN LABA RUGI — $judul")
                rows += listOf(snap.profitLossLabel)
                rows.add(emptyList())
                rows += listOf("Pos", "Nominal")
                rows += listOf("A. PENDAPATAN", "")
                lr.rincianPendapatan.forEach { rows += listOf("   ${it.first}", it.second) }
                rows += listOf("Total Pendapatan", lr.totalPendapatan)
                rows += listOf("B. HPP", "")
                lr.rincianHpp.forEach { rows += listOf("   ${it.first}", it.second) }
                rows += listOf("Total HPP", lr.hpp)
                rows += listOf("LABA KOTOR", lr.labaKotor)
                rows += listOf("C. BIAYA OPERASIONAL", "")
                lr.rincianBiaya.forEach { rows += listOf("   ${it.first}", it.second) }
                rows += listOf("Total Biaya Operasional", lr.biayaOperasional)
                rows += listOf("LABA BERSIH", lr.labaBersih)
                rows += listOf("Margin Laba Kotor", "${String.format("%.1f", lr.marginKotor * 100)}%")
                rows += listOf("Margin Laba Bersih", "${String.format("%.1f", lr.marginBersih * 100)}%")
                fileName = "Laba-Rugi_${stampPrefix(judul)}.csv"
            }
            "hp" -> {
                rows += listOf("DAFTAR HUTANG & PIUTANG — $judul")
                rows.add(emptyList())
                rows += listOf("Jenis", "Pihak", "Keterangan", "Tanggal", "Jatuh Tempo", "Nominal", "Sudah Bayar", "Sisa", "Status")
                var totNom = 0L
                var totPaid = 0L
                snap.debts.forEach { d ->
                    totNom += d.debt.nominal
                    totPaid += d.sudahBayar
                    rows += listOf(
                        d.debt.tipe, d.debt.pihak, d.debt.keterangan, d.debt.tanggal,
                        d.debt.tempo.orEmpty(), d.debt.nominal, d.sudahBayar, d.sisa, d.status.label
                    )
                }
                rows += listOf("TOTAL", "", "", "", "", totNom, totPaid, totNom - totPaid, "")
                fileName = "Hutang-Piutang_${stampPrefix(judul)}.csv"
            }
            "harian" -> {
                val data = FinancialCalculator.computeDailyReport(
                    sorted, snap.periodNotes, snap.settings.saldoAwal, snap.selectedMonth, snap.selectedYear, true
                )
                val bName = FinancialConstants.BULAN_INDONESIA[snap.selectedMonth - 1]
                rows += listOf("LAPORAN HARIAN — $judul")
                rows += listOf("$bName ${snap.selectedYear}")
                rows.add(emptyList())
                rows += listOf("Tanggal", "Hari", "Uang Masuk", "Uang Keluar", "Selisih", "Saldo Kumulatif", "Jml Transaksi", "Catatan")
                var m = 0L
                var k = 0L
                data.forEach {
                    m += it.masuk; k += it.keluar
                    rows += listOf(it.isoDate, it.dayName, it.masuk, it.keluar, it.selisih, it.saldoKumulatif, it.count, it.note)
                }
                rows += listOf("TOTAL", "", m, k, m - k, "", "", "")
                fileName = "Harian_${bName}_${snap.selectedYear}.csv"
            }
            "mingguan" -> {
                val data = FinancialCalculator.computeWeeklyReport(sorted, snap.periodNotes, snap.selectedYear, false)
                rows += listOf("LAPORAN MINGGUAN — $judul")
                rows += listOf("Tahun ${snap.selectedYear}")
                rows.add(emptyList())
                rows += listOf("Minggu Ke-", "Mulai", "Akhir", "Uang Masuk", "Uang Keluar", "Selisih", "Jml Transaksi", "Catatan")
                var m = 0L
                var k = 0L
                data.forEach {
                    m += it.masuk; k += it.keluar
                    rows += listOf(it.week, it.startIso, it.endIso, it.masuk, it.keluar, it.selisih, it.count, it.note)
                }
                rows += listOf("TOTAL", "", "", m, k, m - k, "", "")
                fileName = "Mingguan_${snap.selectedYear}.csv"
            }
            "bulanan" -> {
                val data = FinancialCalculator.computeMonthlyReport(sorted, snap.periodNotes, snap.settings.saldoAwal, snap.selectedYear)
                rows += listOf("LAPORAN BULANAN — $judul")
                rows += listOf("Tahun ${snap.selectedYear}")
                rows.add(emptyList())
                rows += listOf("Bulan", "Uang Masuk", "Uang Keluar", "Selisih", "Saldo Kumulatif", "Jml Transaksi", "% Masuk", "% Keluar", "Catatan")
                var m = 0L
                var k = 0L
                data.forEach {
                    m += it.masuk; k += it.keluar
                    rows += listOf(
                        it.monthName, it.masuk, it.keluar, it.selisih, it.saldoKumulatif, it.count,
                        "${String.format("%.1f", it.pctMasuk * 100)}%", "${String.format("%.1f", it.pctKeluar * 100)}%", it.note
                    )
                }
                rows += listOf("TOTAL", m, k, m - k, "", "", "", "", "")
                fileName = "Bulanan_${snap.selectedYear}.csv"
            }
            "tahunan" -> {
                val data = FinancialCalculator.computeAnnualReport(sorted, snap.categories, snap.periodNotes, snap.settings.saldoAwal)
                rows += listOf("LAPORAN TAHUNAN — $judul")
                rows.add(emptyList())
                rows += listOf("Tahun", "Uang Masuk", "Uang Keluar", "Selisih", "Saldo Akhir", "Laba Bersih", "Jml Transaksi", "Pertumbuhan", "Catatan")
                var m = 0L
                var k = 0L
                data.forEach {
                    m += it.masuk; k += it.keluar
                    val gStr = if (it.growth == null) "-" else "${String.format("%.1f", it.growth * 100)}%"
                    rows += listOf(it.year, it.masuk, it.keluar, it.selisih, it.saldoAkhir, it.labaBersih, it.count, gStr, it.note)
                }
                rows += listOf("TOTAL", m, k, m - k, "", "", "", "", "")
                fileName = "Tahunan_${stampPrefix(judul)}.csv"
            }
            else -> {
                rows += listOf("LAPORAN TRANSAKSI — $judul")
                rows += listOf("Saldo Awal", snap.settings.saldoAwal)
                rows.add(emptyList())
                rows += listOf("No", "Tanggal", "Hari", "Jenis", "Kategori", "Keterangan", "Metode", "Uang Masuk", "Uang Keluar", "Saldo Berjalan", "Dicatat Oleh")
                val withBal = FinancialCalculator.withRunningBalance(sorted, snap.settings.saldoAwal)
                withBal.forEachIndexed { idx, row ->
                    val t = row.transaction
                    rows += listOf(
                        idx + 1, t.tanggal, FinancialCalculator.namaHari(t.tanggal),
                        t.jenis, t.kategori, t.keterangan, t.metode,
                        t.masukAmount, t.keluarAmount, row.runningBalance, t.oleh
                    )
                }
                val tot = FinancialCalculator.computeTotals(sorted, snap.settings.saldoAwal)
                rows += listOf("", "", "", "", "", "", "TOTAL", tot.totalMasuk, tot.totalKeluar, tot.saldoAkhir, "")
                fileName = "Transaksi_${stampPrefix(judul)}.csv"
            }
        }

        val outFile = File(ensureExportDir(context), fileName)
        outFile.writeText(buildCsvText(rows), Charsets.UTF_8)
        return outFile
    }

    fun parseTransactionsCsv(csvText: String): List<FinancialTransaction> {
        val clean = csvText.removePrefix("\uFEFF")
        val lines = clean.lines().filter { it.isNotBlank() }
        val result = mutableListOf<FinancialTransaction>()
        val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        for (line in lines) {
            val parts = line.split(';')
            if (parts.size < 6) continue
            val tgl = parts[0].trim()
            if (!dateRegex.matches(tgl)) continue
            val jenis = if (parts[1].trim().contains("keluar", ignoreCase = true)) "Keluar" else "Masuk"
            val kat = parts[2].trim().ifBlank { "Biaya Lain-lain" }
            val ket = parts[3].trim().ifBlank { "-" }
            val met = parts[4].trim().ifBlank { "Tunai" }
            val m = parts[5].replace(Regex("[^\\d]"), "").toLongOrNull() ?: 0L
            val k = parts.getOrNull(6)?.replace(Regex("[^\\d]"), "")?.toLongOrNull() ?: 0L
            val nom = if (jenis == "Masuk") (if (m > 0) m else k) else (if (k > 0) k else m)
            if (nom <= 0L) continue
            result += FinancialTransaction(
                tanggal = tgl,
                jenis = jenis,
                kategori = kat,
                keterangan = ket,
                metode = met,
                nominal = nom
            )
        }
        return result
    }

    /* ============================================================
       JSON BACKUP / IMPORT
       ============================================================ */
    fun buildBackupJson(snap: ExportSnapshot): String {
        val root = JSONObject()
        root.put("versi", 2)
        root.put("namaUsaha", snap.settings.namaUsaha)
        root.put("saldoAwal", snap.settings.saldoAwal)
        root.put("catatanUmum", snap.settings.catatanUmum)
        root.put("operatorName", snap.settings.operatorName)
        val trxArr = JSONArray()
        snap.transactions.forEach { t ->
            trxArr.put(JSONObject().apply {
                put("tanggal", t.tanggal)
                put("jenis", t.jenis)
                put("kategori", t.kategori)
                put("keterangan", t.keterangan)
                put("metode", t.metode)
                put("nominal", t.nominal)
                put("oleh", t.oleh)
            })
        }
        root.put("trx", trxArr)
        return root.toString(2)
    }

    fun exportBackupJson(context: Context, snap: ExportSnapshot): File {
        val judul = snap.settings.namaUsaha.ifBlank { "Usaha Saya" }
        val file = File(ensureExportDir(context), "Backup-Keuangan_${stampPrefix(judul)}.json")
        file.writeText(buildBackupJson(snap), Charsets.UTF_8)
        return file
    }

    fun parseBackupJsonTransactions(jsonText: String): List<FinancialTransaction> {
        val root = JSONObject(jsonText)
        val dataObj = if (root.has("data")) root.getJSONObject("data") else root
        val trxArr = dataObj.optJSONArray("trx") ?: return emptyList()
        val list = mutableListOf<FinancialTransaction>()
        for (i in 0 until trxArr.length()) {
            val obj = trxArr.optJSONObject(i) ?: continue
            if (obj.optBoolean("hapus", false)) continue
            val tgl = obj.optString("tanggal", "")
            val nom = obj.optLong("nominal", 0L)
            if (!tgl.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) || nom <= 0L) continue
            list += FinancialTransaction(
                tanggal = tgl,
                jenis = if (obj.optString("jenis") == "Keluar") "Keluar" else "Masuk",
                kategori = obj.optString("kategori", "Biaya Lain-lain"),
                keterangan = obj.optString("keterangan", "-"),
                metode = obj.optString("metode", "Tunai"),
                nominal = nom,
                oleh = obj.optString("oleh", "Impor")
            )
        }
        return list
    }

    /* ============================================================
       EXCEL (.XLSX) MULTI-SHEET GENERATOR (9 SHEETS)
       ============================================================ */
    private data class XCell(val v: Any?, val s: Int = 0)
    private data class XSheet(
        val name: String,
        val rows: List<List<XCell?>>,
        val widths: List<Int>,
        val freeze: Int = 0,
        val merges: List<String> = emptyList()
    )

    private fun xmlEsc(s: Any?): String = (s?.toString() ?: "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colName(index1Based: Int): String {
        var n = index1Based
        val sb = StringBuilder()
        while (n > 0) {
            val m = (n - 1) % 26
            sb.insert(0, ('A'.code + m).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun excelSerial(iso: String): Int {
        val cal = FinancialCalculator.parseIsoToCalendar(iso)
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        val base1899 = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(1899, Calendar.DECEMBER, 30)
        }
        return ((utcCal.timeInMillis - base1899.timeInMillis) / 86_400_000L).toInt()
    }

    private fun buildSheetXml(sh: XSheet): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (sh.freeze > 0) {
            sb.append("""<sheetViews><sheetView workbookViewId="0" showGridLines="0"><pane ySplit="${sh.freeze}" topLeftCell="A${sh.freeze + 1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        } else {
            sb.append("""<sheetViews><sheetView workbookViewId="0" showGridLines="0"/></sheetViews>""")
        }
        sb.append("<cols>")
        sh.widths.forEachIndexed { i, w ->
            sb.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
        }
        sb.append("</cols><sheetData>")
        sh.rows.forEachIndexed { rIdx, row ->
            val ht = if (rIdx == 0) """ ht="26" customHeight="1"""" else ""
            sb.append("""<row r="${rIdx + 1}"$ht>""")
            row.forEachIndexed { cIdx, cell ->
                if (cell != null) {
                    val ref = "${colName(cIdx + 1)}${rIdx + 1}"
                    when (val v = cell.v) {
                        is Number -> sb.append("""<c r="$ref" s="${cell.s}"><v>$v</v></c>""")
                        null, "" -> sb.append("""<c r="$ref" s="${cell.s}"/>""")
                        else -> sb.append("""<c r="$ref" s="${cell.s}" t="inlineStr"><is><t xml:space="preserve">${xmlEsc(v)}</t></is></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        if (sh.merges.isNotEmpty()) {
            sb.append("""<mergeCells count="${sh.merges.size}">""")
            sh.merges.forEach { sb.append("""<mergeCell ref="$it"/>""") }
            sb.append("</mergeCells>")
        }
        sb.append("""<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/><pageSetup orientation="landscape" fitToWidth="1" fitToHeight="0"/></worksheet>""")
        return sb.toString()
    }

    fun exportExcelXlsx(context: Context, snap: ExportSnapshot): File {
        val judul = snap.settings.namaUsaha.ifBlank { "Usaha Saya" }
        val sorted = FinancialCalculator.sortChronological(snap.transactions)
        val totals = FinancialCalculator.computeTotals(sorted, snap.settings.saldoAwal)
        val thn = snap.selectedYear
        val bln = snap.selectedMonth
        val sheets = mutableListOf<XSheet>()

        // 1. RINGKASAN
        val rRows = mutableListOf<List<XCell?>>()
        rRows += listOf(XCell("RINGKASAN KEUANGAN — $judul", 1))
        rRows += listOf(XCell("Dibuat: ${FinancialCalculator.formatTanggalIndo(FinancialCalculator.todayIso())} oleh ${snap.settings.operatorName}", 14))
        rRows.add(emptyList())
        rRows += listOf(XCell("POSISI KAS", 5), XCell("", 5))
        rRows += listOf(XCell("Saldo Awal", 6), XCell(snap.settings.saldoAwal, 7))
        rRows += listOf(XCell("Total Uang Masuk", 6), XCell(totals.totalMasuk, 7))
        rRows += listOf(XCell("Total Uang Keluar", 6), XCell(totals.totalKeluar, 7))
        rRows += listOf(XCell("SALDO AKHIR", 10), XCell(totals.saldoAkhir, 11))
        rRows += listOf(XCell("Jumlah Transaksi", 6), XCell(sorted.size, 9))
        val tp = snap.debts.filter { it.debt.tipe == "Piutang" }.sumOf { it.sisa }
        val thg = snap.debts.filter { it.debt.tipe == "Hutang" }.sumOf { it.sisa }
        rRows += listOf(XCell("Piutang Belum Tertagih", 6), XCell(tp, 7))
        rRows += listOf(XCell("Hutang Belum Dibayar", 6), XCell(thg, 7))
        val curYear = FinancialCalculator.currentYear()
        val lrTahun = FinancialCalculator.computeProfitLoss(sorted, snap.categories, "$curYear-01-01", "$curYear-12-31")
        rRows += listOf(XCell("Laba Bersih $curYear", 10), XCell(lrTahun.labaBersih, 11))
        rRows.add(emptyList())
        rRows += listOf(XCell("RINGKASAN PER PERIODE", 5), XCell("", 5), XCell("", 5), XCell("", 5), XCell("", 5))
        rRows += listOf(XCell("Periode", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Jml Trx", 2))
        FinancialCalculator.computePeriodSummaryRows(sorted).forEach { pr ->
            rRows += listOf(XCell(pr.label, 6), XCell(pr.masuk, 7), XCell(pr.keluar, 7), XCell(pr.selisih, 7), XCell(pr.count, 9))
        }
        rRows.add(emptyList())
        rRows += listOf(XCell("CATATAN UMUM / EVALUASI KEUANGAN", 5))
        rRows += listOf(XCell(snap.settings.catatanUmum, 13))
        sheets += XSheet("RINGKASAN", rRows, listOf(34, 20, 20, 20, 14), merges = listOf("A1:E1", "A2:E2", "A4:B4", "A14:E14", "A${rRows.size}:E${rRows.size}"))

        // 2. TRANSAKSI
        val tRows = mutableListOf<List<XCell?>>()
        tRows += listOf(XCell("BUKU KAS — TRANSAKSI ($judul)", 1))
        tRows += listOf(XCell("Saldo Awal: ${FinancialCalculator.formatRupiah(snap.settings.saldoAwal)} | Saldo Akhir: ${FinancialCalculator.formatRupiah(totals.saldoAkhir)}", 14))
        tRows.add(emptyList())
        tRows += listOf(
            XCell("No", 2), XCell("Tanggal", 2), XCell("Hari", 2), XCell("Jenis", 2),
            XCell("Kategori", 2), XCell("Keterangan / Catatan", 2), XCell("Metode", 2),
            XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Saldo Berjalan", 2), XCell("Dicatat Oleh", 2)
        )
        FinancialCalculator.withRunningBalance(sorted, snap.settings.saldoAwal).forEachIndexed { i, wb ->
            val t = wb.transaction
            tRows += listOf(
                XCell(i + 1, 9), XCell(excelSerial(t.tanggal), 8), XCell(FinancialCalculator.namaHari(t.tanggal), 9),
                XCell(t.jenis, 9), XCell(t.kategori, 6), XCell(t.keterangan, 6), XCell(t.metode, 6),
                XCell(if (t.masukAmount > 0) t.masukAmount else "", 7),
                XCell(if (t.keluarAmount > 0) t.keluarAmount else "", 7),
                XCell(wb.runningBalance, 7), XCell(t.oleh, 9)
            )
        }
        tRows += listOf(
            XCell("TOTAL", 10), XCell("", 10), XCell("", 10), XCell("", 10), XCell("", 10), XCell("", 10), XCell("", 10),
            XCell(totals.totalMasuk, 11), XCell(totals.totalKeluar, 11), XCell(totals.saldoAkhir, 11), XCell("", 10)
        )
        sheets += XSheet("TRANSAKSI", tRows, listOf(6, 14, 10, 10, 26, 44, 18, 16, 16, 18, 16), freeze = 4, merges = listOf("A1:K1", "A2:K2"))

        // 3. LABA RUGI
        val lr = FinancialCalculator.computeProfitLoss(sorted, snap.categories, snap.profitLossStartIso, snap.profitLossEndIso)
        val lRows = mutableListOf<List<XCell?>>()
        lRows += listOf(XCell("LAPORAN LABA RUGI — $judul", 1))
        lRows += listOf(XCell("Periode: ${snap.profitLossLabel} • Metode: berbasis kas", 14))
        lRows.add(emptyList())
        lRows += listOf(XCell("POS", 2), XCell("NOMINAL", 2))
        lRows += listOf(XCell("A. PENDAPATAN", 15), XCell("", 15))
        lr.rincianPendapatan.forEach { lRows += listOf(XCell("     ${it.first}", 6), XCell(it.second, 7)) }
        lRows += listOf(XCell("Total Pendapatan", 15), XCell(lr.totalPendapatan, 16))
        lRows += listOf(XCell("B. HARGA POKOK PENJUALAN (HPP)", 15), XCell("", 15))
        lr.rincianHpp.forEach { lRows += listOf(XCell("     ${it.first}", 6), XCell(it.second, 7)) }
        lRows += listOf(XCell("Total HPP", 15), XCell(lr.hpp, 16))
        lRows += listOf(XCell("LABA KOTOR", 10), XCell(lr.labaKotor, 11))
        lRows += listOf(XCell("C. BIAYA OPERASIONAL", 15), XCell("", 15))
        lr.rincianBiaya.forEach { lRows += listOf(XCell("     ${it.first}", 6), XCell(it.second, 7)) }
        lRows += listOf(XCell("Total Biaya Operasional", 15), XCell(lr.biayaOperasional, 16))
        lRows += listOf(XCell(if (lr.labaBersih >= 0) "LABA BERSIH" else "RUGI BERSIH", 10), XCell(lr.labaBersih, 11))
        lRows.add(emptyList())
        lRows += listOf(XCell("Margin Laba Kotor", 6), XCell(lr.marginKotor, 12))
        lRows += listOf(XCell("Margin Laba Bersih", 6), XCell(lr.marginBersih, 12))
        lRows += listOf(XCell("Penerimaan bukan pendapatan", 6), XCell(lr.bukanPendapatan, 7))
        lRows += listOf(XCell("Pengeluaran bukan biaya", 6), XCell(lr.bukanBiaya, 7))
        lRows.add(emptyList())
        lRows += listOf(XCell("PERBANDINGAN LABA PER BULAN — TAHUN $thn", 5), XCell("", 5), XCell("", 5), XCell("", 5), XCell("", 5), XCell("", 5))
        lRows += listOf(XCell("Bulan", 2), XCell("Pendapatan", 3), XCell("HPP", 4), XCell("Laba Kotor", 2), XCell("Biaya Operasional", 4), XCell("Laba Bersih", 2))
        val mLr = FinancialCalculator.computeMonthlyProfitLoss(sorted, snap.categories, thn)
        mLr.forEach {
            lRows += listOf(XCell(it.monthName, 6), XCell(it.pendapatan, 7), XCell(it.hpp, 7), XCell(it.labaKotor, 7), XCell(it.biayaOperasional, 7), XCell(it.labaBersih, 7))
        }
        lRows += listOf(
            XCell("TOTAL", 10),
            XCell(mLr.sumOf { it.pendapatan }, 11),
            XCell(mLr.sumOf { it.hpp }, 11),
            XCell(mLr.sumOf { it.labaKotor }, 11),
            XCell(mLr.sumOf { it.biayaOperasional }, 11),
            XCell(mLr.sumOf { it.labaBersih }, 11)
        )
        sheets += XSheet("LABA RUGI", lRows, listOf(46, 20, 18, 18, 20, 18), merges = listOf("A1:F1", "A2:F2"))

        // 4. HUTANG PIUTANG
        val hpRows = mutableListOf<List<XCell?>>()
        hpRows += listOf(XCell("DAFTAR HUTANG & PIUTANG — $judul", 1))
        hpRows += listOf(XCell("Piutang belum tertagih: ${FinancialCalculator.formatRupiah(tp)} | Hutang belum dibayar: ${FinancialCalculator.formatRupiah(thg)}", 14))
        hpRows.add(emptyList())
        hpRows += listOf(XCell("Jenis", 2), XCell("Pihak", 2), XCell("Keterangan", 2), XCell("Tanggal", 2), XCell("Jatuh Tempo", 2), XCell("Nominal", 2), XCell("Sudah Bayar", 3), XCell("Sisa", 4), XCell("Status", 2), XCell("Oleh", 2))
        snap.debts.forEach { d ->
            hpRows += listOf(
                XCell(d.debt.tipe, 9), XCell(d.debt.pihak, 6), XCell(d.debt.keterangan, 6),
                XCell(excelSerial(d.debt.tanggal), 8),
                if (!d.debt.tempo.isNullOrBlank()) XCell(excelSerial(d.debt.tempo), 8) else XCell("—", 9),
                XCell(d.debt.nominal, 7), XCell(d.sudahBayar, 7), XCell(d.sisa, 7),
                XCell(d.status.label, 9), XCell(d.debt.oleh, 9)
            )
        }
        val hpTotNom = snap.debts.sumOf { it.debt.nominal }
        val hpTotPaid = snap.debts.sumOf { it.sudahBayar }
        hpRows += listOf(XCell("TOTAL", 10), XCell("", 10), XCell("", 10), XCell("", 10), XCell("", 10), XCell(hpTotNom, 11), XCell(hpTotPaid, 11), XCell(hpTotNom - hpTotPaid, 11), XCell("", 10), XCell("", 10))
        sheets += XSheet("HUTANG PIUTANG", hpRows, listOf(12, 24, 38, 14, 14, 18, 18, 18, 14, 16), freeze = 4, merges = listOf("A1:J1", "A2:J2"))

        // 5. HARIAN
        val dData = FinancialCalculator.computeDailyReport(sorted, snap.periodNotes, snap.settings.saldoAwal, bln, thn, true)
        val hRows = mutableListOf<List<XCell?>>()
        hRows += listOf(XCell("LAPORAN KEUANGAN HARIAN — ${FinancialConstants.BULAN_INDONESIA[bln - 1]} $thn ($judul)", 1))
        hRows.add(emptyList())
        hRows += listOf(XCell("Tanggal", 2), XCell("Hari", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Saldo Kumulatif", 2), XCell("Jml Trx", 2), XCell("Catatan", 5))
        dData.forEach {
            hRows += listOf(XCell(excelSerial(it.isoDate), 8), XCell(it.dayName, 9), XCell(it.masuk, 7), XCell(it.keluar, 7), XCell(it.selisih, 7), XCell(it.saldoKumulatif, 7), XCell(it.count, 9), XCell(it.note, 13))
        }
        hRows += listOf(XCell("TOTAL", 10), XCell("", 10), XCell(dData.sumOf { it.masuk }, 11), XCell(dData.sumOf { it.keluar }, 11), XCell(dData.sumOf { it.selisih }, 11), XCell(dData.lastOrNull()?.saldoKumulatif ?: snap.settings.saldoAwal, 11), XCell(dData.sumOf { it.count }, 10), XCell("", 10))
        sheets += XSheet("HARIAN", hRows, listOf(15, 12, 17, 17, 17, 19, 10, 50), freeze = 3, merges = listOf("A1:H1"))

        // 6. MINGGUAN
        val wData = FinancialCalculator.computeWeeklyReport(sorted, snap.periodNotes, thn, true)
        val mRows = mutableListOf<List<XCell?>>()
        mRows += listOf(XCell("LAPORAN KEUANGAN MINGGUAN — TAHUN $thn ($judul)", 1))
        mRows.add(emptyList())
        mRows += listOf(XCell("Minggu Ke-", 2), XCell("Tanggal Mulai", 2), XCell("Tanggal Akhir", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Jml Trx", 2), XCell("Catatan", 5))
        wData.forEach {
            mRows += listOf(XCell(it.week, 9), XCell(excelSerial(it.startIso), 8), XCell(excelSerial(it.endIso), 8), XCell(it.masuk, 7), XCell(it.keluar, 7), XCell(it.selisih, 7), XCell(it.count, 9), XCell(it.note, 13))
        }
        mRows += listOf(XCell("TOTAL", 10), XCell("", 10), XCell("", 10), XCell(wData.sumOf { it.masuk }, 11), XCell(wData.sumOf { it.keluar }, 11), XCell(wData.sumOf { it.selisih }, 11), XCell(wData.sumOf { it.count }, 10), XCell("", 10))
        sheets += XSheet("MINGGUAN", mRows, listOf(12, 16, 16, 17, 17, 17, 10, 50), freeze = 3, merges = listOf("A1:H1"))

        // 7. BULANAN
        val bData = FinancialCalculator.computeMonthlyReport(sorted, snap.periodNotes, snap.settings.saldoAwal, thn)
        val bRows = mutableListOf<List<XCell?>>()
        bRows += listOf(XCell("LAPORAN KEUANGAN BULANAN — TAHUN $thn ($judul)", 1))
        bRows.add(emptyList())
        bRows += listOf(XCell("Bulan", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Saldo Kumulatif", 2), XCell("Jml Trx", 2), XCell("% Masuk", 2), XCell("% Keluar", 2), XCell("Catatan", 5))
        bData.forEach {
            bRows += listOf(XCell(it.monthName, 6), XCell(it.masuk, 7), XCell(it.keluar, 7), XCell(it.selisih, 7), XCell(it.saldoKumulatif, 7), XCell(it.count, 9), XCell(it.pctMasuk, 12), XCell(it.pctKeluar, 12), XCell(it.note, 13))
        }
        bRows += listOf(XCell("TOTAL", 10), XCell(bData.sumOf { it.masuk }, 11), XCell(bData.sumOf { it.keluar }, 11), XCell(bData.sumOf { it.selisih }, 11), XCell(bData.lastOrNull()?.saldoKumulatif ?: snap.settings.saldoAwal, 11), XCell(bData.sumOf { it.count }, 10), XCell("", 10), XCell("", 10), XCell("", 10))
        sheets += XSheet("BULANAN", bRows, listOf(14, 18, 18, 18, 19, 10, 11, 11, 46), freeze = 3, merges = listOf("A1:I1"))

        // 8. TAHUNAN
        val yData = FinancialCalculator.computeAnnualReport(sorted, snap.categories, snap.periodNotes, snap.settings.saldoAwal)
        val yRows = mutableListOf<List<XCell?>>()
        yRows += listOf(XCell("LAPORAN KEUANGAN TAHUNAN ($judul)", 1))
        yRows.add(emptyList())
        yRows += listOf(XCell("Tahun", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Saldo Akhir", 2), XCell("Laba Bersih", 2), XCell("Jml Trx", 2), XCell("Pertumbuhan", 2), XCell("Catatan", 5))
        yData.forEach {
            yRows += listOf(XCell(it.year, 9), XCell(it.masuk, 7), XCell(it.keluar, 7), XCell(it.selisih, 7), XCell(it.saldoAkhir, 7), XCell(it.labaBersih, 7), XCell(it.count, 9), if (it.growth == null) XCell("-", 9) else XCell(it.growth, 12), XCell(it.note, 13))
        }
        yRows += listOf(XCell("TOTAL", 10), XCell(yData.sumOf { it.masuk }, 11), XCell(yData.sumOf { it.keluar }, 11), XCell(yData.sumOf { it.selisih }, 11), XCell(yData.lastOrNull()?.saldoAkhir ?: snap.settings.saldoAwal, 11), XCell(yData.sumOf { it.labaBersih }, 11), XCell(yData.sumOf { it.count }, 10), XCell("", 10), XCell("", 10))
        sheets += XSheet("TAHUNAN", yRows, listOf(12, 19, 19, 19, 21, 19, 10, 14, 44), freeze = 3, merges = listOf("A1:I1"))

        // 9. REKAP KATEGORI
        val kData = FinancialCalculator.computeCategorySummary(sorted, snap.categories, null)
        val kRows = mutableListOf<List<XCell?>>()
        kRows += listOf(XCell("REKAP PER KATEGORI — SELURUH PERIODE ($judul)", 1))
        kRows.add(emptyList())
        kRows += listOf(XCell("Kategori", 2), XCell("Kelompok Laba Rugi", 2), XCell("Uang Masuk", 3), XCell("Uang Keluar", 4), XCell("Selisih", 2), XCell("Jml Trx", 2))
        kData.forEach {
            kRows += listOf(XCell(it.kategori, 6), XCell(it.kelompok, 6), XCell(it.masuk, 7), XCell(it.keluar, 7), XCell(it.selisih, 7), XCell(it.count, 9))
        }
        kRows += listOf(XCell("TOTAL", 10), XCell("", 10), XCell(kData.sumOf { it.masuk }, 11), XCell(kData.sumOf { it.keluar }, 11), XCell(kData.sumOf { it.selisih }, 11), XCell(kData.sumOf { it.count }, 10))
        sheets += XSheet("REKAP KATEGORI", kRows, listOf(32, 24, 18, 18, 18, 12), freeze = 3, merges = listOf("A1:F1"))

        val outFile = File(ensureExportDir(context), "Laporan-Keuangan_${stampPrefix(judul)}.xlsx")
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val sheetOverrides = sheets.indices.joinToString("") { i ->
                """<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>$sheetOverrides<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
            )
            val sheetTags = sheets.mapIndexed { i, s ->
                """<sheet name="${xmlEsc(s.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("")
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheetTags</sheets></workbook>"""
            )
            val relTags = sheets.indices.joinToString("") { i ->
                """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$relTags<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""
            )
            put("xl/styles.xml", XLSX_STYLES_XML)
            sheets.forEachIndexed { i, sh ->
                put("xl/worksheets/sheet${i + 1}.xml", buildSheetXml(sh))
            }
        }
        return outFile
    }

    /* ============================================================
       PDF REPORT GENERATOR
       ============================================================ */
    fun exportPdfReport(context: Context, snap: ExportSnapshot): File {
        val judul = snap.settings.namaUsaha.ifBlank { "Usaha Saya" }
        val sorted = FinancialCalculator.sortChronological(snap.transactions)
        val totals = FinancialCalculator.computeTotals(sorted, snap.settings.saldoAwal)
        val lr = FinancialCalculator.computeProfitLoss(sorted, snap.categories, snap.profitLossStartIso, snap.profitLossEndIso)

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 42f

        val headerBg = Paint().apply { color = Color.rgb(31, 56, 100) }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 230, 241)
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 56, 100)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 48, 63)
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 48, 63)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.rgb(215, 223, 235)
            strokeWidth = 1f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 44f
            }
        }

        // Top banner
        canvas.drawRect(32f, 28f, pageWidth - 32f, 84f, headerBg)
        canvas.drawText("LAPORAN KEUANGAN — $judul", 44f, 52f, titlePaint)
        canvas.drawText(
            "Dicetak: ${FinancialCalculator.formatTanggalIndo(FinancialCalculator.todayIso())} • Operator: ${snap.settings.operatorName}",
            44f, 70f, subTitlePaint
        )
        y = 106f

        fun drawKv(label: String, value: String, bold: Boolean = false) {
            ensureSpace(18f)
            val p = if (bold) boldBodyPaint else bodyPaint
            canvas.drawText(label, 36f, y, p)
            val w = p.measureText(value)
            canvas.drawText(value, pageWidth - 36f - w, y, p)
            y += 16f
        }

        canvas.drawText("1. RINGKASAN POSISI KAS", 36f, y, sectionPaint)
        y += 16f
        drawKv("Saldo Awal", FinancialCalculator.formatRupiah(snap.settings.saldoAwal))
        drawKv("Total Uang Masuk (${totals.countMasuk} transaksi)", FinancialCalculator.formatRupiah(totals.totalMasuk))
        drawKv("Total Uang Keluar (${totals.countKeluar} transaksi)", FinancialCalculator.formatRupiah(totals.totalKeluar))
        drawKv("Saldo Akhir", FinancialCalculator.formatRupiah(totals.saldoAkhir), bold = true)
        y += 10f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 20f

        canvas.drawText("2. LABA RUGI (${snap.profitLossLabel})", 36f, y, sectionPaint)
        y += 16f
        drawKv("Total Pendapatan", FinancialCalculator.formatRupiah(lr.totalPendapatan))
        drawKv("Total HPP", FinancialCalculator.formatRupiah(lr.hpp))
        drawKv("Laba Kotor", FinancialCalculator.formatRupiah(lr.labaKotor), bold = true)
        drawKv("Total Biaya Operasional", FinancialCalculator.formatRupiah(lr.biayaOperasional))
        drawKv(if (lr.labaBersih >= 0) "Laba Bersih" else "Rugi Bersih", FinancialCalculator.formatRupiah(lr.labaBersih), bold = true)
        y += 10f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 20f

        ensureSpace(50f)
        canvas.drawText("3. HUTANG & PIUTANG", 36f, y, sectionPaint)
        y += 16f
        val piutangSisa = snap.debts.filter { it.debt.tipe == "Piutang" }.sumOf { it.sisa }
        val hutangSisa = snap.debts.filter { it.debt.tipe == "Hutang" }.sumOf { it.sisa }
        drawKv("Piutang Belum Tertagih", FinancialCalculator.formatRupiah(piutangSisa))
        drawKv("Hutang Belum Dibayar", FinancialCalculator.formatRupiah(hutangSisa))
        drawKv("Posisi Bersih (Piutang - Hutang)", FinancialCalculator.formatRupiah(piutangSisa - hutangSisa), bold = true)
        y += 10f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 20f

        ensureSpace(40f)
        canvas.drawText("4. DAFTAR TRANSAKSI (${sorted.size} baris)", 36f, y, sectionPaint)
        y += 16f
        FinancialCalculator.withRunningBalance(sorted, snap.settings.saldoAwal).takeLast(45).forEach { wb ->
            ensureSpace(16f)
            val t = wb.transaction
            val prefix = if (t.jenis == "Masuk") "+" else "-"
            val lineText = "${t.tanggal} | ${t.kategori.take(18)} | ${t.keterangan.take(28)}"
            val amtText = "$prefix${FinancialCalculator.formatRupiah(t.nominal)}"
            canvas.drawText(lineText, 36f, y, bodyPaint)
            val aw = boldBodyPaint.measureText(amtText)
            canvas.drawText(amtText, pageWidth - 36f - aw, y, boldBodyPaint)
            y += 15f
        }

        if (snap.settings.catatanUmum.isNotBlank()) {
            ensureSpace(36f)
            y += 10f
            canvas.drawText("5. CATATAN EVALUASI", 36f, y, sectionPaint)
            y += 15f
            snap.settings.catatanUmum.chunked(80).forEach { chunk ->
                ensureSpace(15f)
                canvas.drawText(chunk, 36f, y, bodyPaint)
                y += 14f
            }
        }

        doc.finishPage(page)
        val outFile = File(ensureExportDir(context), "Laporan-Keuangan_${stampPrefix(judul)}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private val XLSX_STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2"><numFmt numFmtId="164" formatCode="&quot;Rp&quot;#,##0;[Red]-&quot;Rp&quot;#,##0"/><numFmt numFmtId="165" formatCode="DD-MMM-YYYY"/></numFmts>
<fonts count="6">
<font><sz val="11"/><name val="Calibri"/></font>
<font><b/><sz val="16"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
<font><b/><sz val="11"/><color rgb="FF1F3864"/><name val="Calibri"/></font>
<font><i/><sz val="10"/><color rgb="FF595959"/><name val="Calibri"/></font>
<font><b/><sz val="11"/><name val="Calibri"/></font>
</fonts>
<fills count="8">
<fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF1F3864"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF2E5C8A"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF1E7145"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFA4262C"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFFFF2CC"/><bgColor indexed="64"/></patternFill></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FFDCE6F1"/><bgColor indexed="64"/></patternFill></fill>
</fills>
<borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border>
<border><left style="thin"><color rgb="FFB7C4D6"/></left><right style="thin"><color rgb="FFB7C4D6"/></right><top style="thin"><color rgb="FFB7C4D6"/></top><bottom style="thin"><color rgb="FFB7C4D6"/></bottom><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="17">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
<xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="2" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="2" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="2" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
<xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="2" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
<xf numFmtId="164" fontId="2" fillId="2" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
<xf numFmtId="10" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="6" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment wrapText="1"/></xf>
<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="5" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
<xf numFmtId="164" fontId="5" fillId="7" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
}
