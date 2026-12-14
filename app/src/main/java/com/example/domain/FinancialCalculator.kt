package com.example.domain

import com.example.data.model.CategoryItem
import com.example.data.model.DebtPayment
import com.example.data.model.DebtReceivable
import com.example.data.model.FinancialConstants
import com.example.data.model.FinancialTransaction
import com.example.data.model.PeriodNote
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class TransactionWithBalance(
    val transaction: FinancialTransaction,
    val runningBalance: Long
)

data class CashTotals(
    val totalMasuk: Long = 0L,
    val totalKeluar: Long = 0L,
    val countMasuk: Int = 0,
    val countKeluar: Int = 0,
    val saldoAkhir: Long = 0L
)

data class PeriodSummaryRow(
    val label: String,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val count: Int
)

data class MonthlyChartPoint(
    val label: String,
    val masuk: Long,
    val keluar: Long
)

data class ProfitLossReport(
    val pendapatanUsaha: Long,
    val pendapatanLain: Long,
    val totalPendapatan: Long,
    val hpp: Long,
    val labaKotor: Long,
    val biayaOperasional: Long,
    val labaBersih: Long,
    val bukanPendapatan: Long,
    val bukanBiaya: Long,
    val marginKotor: Double,
    val marginBersih: Double,
    val rincianPendapatan: List<Pair<String, Long>>,
    val rincianHpp: List<Pair<String, Long>>,
    val rincianBiaya: List<Pair<String, Long>>,
    val transactionCount: Int
)

data class MonthlyProfitLossRow(
    val monthIndex: Int,
    val monthName: String,
    val pendapatan: Long,
    val hpp: Long,
    val labaKotor: Long,
    val biayaOperasional: Long,
    val labaBersih: Long,
    val marginBersih: Double
)

enum class DebtStatus(val label: String) {
    LUNAS("Lunas"),
    TERLAMBAT("Terlambat"),
    SEGERA("Segera"),
    BELUM_LUNAS("Belum Lunas")
}

data class DebtWithStatus(
    val debt: DebtReceivable,
    val payments: List<DebtPayment>,
    val sudahBayar: Long,
    val sisa: Long,
    val progressPercent: Int,
    val status: DebtStatus,
    val dueDaysDiff: Int?
)

data class DebtSummary(
    val totalPiutangSisa: Long,
    val totalHutangSisa: Long,
    val activePiutangCount: Int,
    val activeHutangCount: Int,
    val perluTindakCount: Int,
    val terlambatCount: Int
)

data class DailyReportRow(
    val isoDate: String,
    val formattedDate: String,
    val dayName: String,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val saldoKumulatif: Long,
    val count: Int,
    val note: String
)

data class WeeklyReportRow(
    val week: Int,
    val startIso: String,
    val endIso: String,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val count: Int,
    val note: String
)

data class MonthlyReportRow(
    val monthIndex: Int,
    val monthName: String,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val saldoKumulatif: Long,
    val count: Int,
    val pctMasuk: Double,
    val pctKeluar: Double,
    val note: String
)

data class AnnualReportRow(
    val year: Int,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val saldoAkhir: Long,
    val labaBersih: Long,
    val count: Int,
    val growth: Double?,
    val note: String
)

data class CategorySummaryRow(
    val kategori: String,
    val kelompok: String,
    val masuk: Long,
    val keluar: Long,
    val selisih: Long,
    val count: Int
)

object FinancialCalculator {

    private val idLocale = Locale("in", "ID")
    private val integerFormatter = NumberFormat.getIntegerInstance(idLocale)

    fun formatRupiah(amount: Long): String {
        val absFormatted = integerFormatter.format(abs(amount))
        return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
    }

    fun formatCompactIdr(amount: Long): String {
        val sign = if (amount < 0) "-" else ""
        val v = abs(amount).toDouble()
        return when {
            v >= 1_000_000_000.0 -> "${sign}${String.format(idLocale, "%.1f", v / 1_000_000_000.0)} M"
            v >= 1_000_000.0 -> "${sign}${String.format(idLocale, "%.1f", v / 1_000_000.0)} jt"
            v >= 1_000.0 -> "${sign}${((v / 1_000.0).roundToInt())} rb"
            else -> "${sign}${v.roundToInt()}"
        }
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return calendarToIso(cal)
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun currentMonth1Based(): Int = Calendar.getInstance().get(Calendar.MONTH) + 1

    fun calendarToIso(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    fun parseIsoToCalendar(iso: String): Calendar {
        val parts = iso.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val d = parts.getOrNull(2)?.toIntOrNull() ?: 1
        return Calendar.getInstance().apply {
            clear()
            set(y, m, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun formatTanggalIndo(iso: String?): String {
        if (iso.isNullOrBlank() || iso.length < 10) return "—"
        val cal = parseIsoToCalendar(iso)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val m = FinancialConstants.BULAN_INDONESIA.getOrElse(cal.get(Calendar.MONTH)) { "" }.take(3)
        val y = cal.get(Calendar.YEAR)
        return "%02d %s %04d".format(d, m, y)
    }

    fun namaHari(iso: String): String {
        val cal = parseIsoToCalendar(iso)
        val dow = cal.get(Calendar.DAY_OF_WEEK) // 1 = Sunday .. 7 = Saturday
        return FinancialConstants.HARI_INDONESIA.getOrElse(dow - 1) { "" }
    }

    fun daysBetween(fromIso: String, toIso: String): Int {
        val c1 = parseIsoToCalendar(fromIso)
        val c2 = parseIsoToCalendar(toIso)
        val diffMs = c1.timeInMillis - c2.timeInMillis
        return (diffMs / 86_400_000.0).roundToInt()
    }

    fun isoWeekOf(iso: String): Pair<Int, Int> {
        val cal = parseIsoToCalendar(iso)
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val month = cal.get(Calendar.MONTH)
        var year = cal.get(Calendar.YEAR)
        if (month == Calendar.DECEMBER && week == 1) year += 1
        else if (month == Calendar.JANUARY && week >= 52) year -= 1
        return week to year
    }

    fun mondayOfIsoWeek(year: Int, week: Int): Calendar {
        val cal = Calendar.getInstance().apply {
            clear()
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(Calendar.YEAR, year)
            set(Calendar.WEEK_OF_YEAR, week)
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        return cal
    }

    fun sortChronological(list: List<FinancialTransaction>): List<FinancialTransaction> {
        return list.sortedWith(
            compareBy<FinancialTransaction> { it.tanggal }
                .thenBy { it.clientTs }
                .thenBy { it.id }
        )
    }

    fun withRunningBalance(
        sortedTransactions: List<FinancialTransaction>,
        saldoAwal: Long
    ): List<TransactionWithBalance> {
        var balance = saldoAwal
        return sortedTransactions.map { tx ->
            balance += tx.masukAmount - tx.keluarAmount
            TransactionWithBalance(tx, balance)
        }
    }

    fun computeTotals(
        transactions: List<FinancialTransaction>,
        saldoAwal: Long
    ): CashTotals {
        var masuk = 0L
        var keluar = 0L
        var cm = 0
        var ck = 0
        for (tx in transactions) {
            if (tx.jenis == "Masuk") {
                masuk += tx.nominal
                cm++
            } else {
                keluar += tx.nominal
                ck++
            }
        }
        return CashTotals(
            totalMasuk = masuk,
            totalKeluar = keluar,
            countMasuk = cm,
            countKeluar = ck,
            saldoAkhir = saldoAwal + masuk - keluar
        )
    }

    fun computePeriodSummaryRows(
        transactions: List<FinancialTransaction>,
        todayIso: String = todayIso()
    ): List<PeriodSummaryRow> {
        val nowCal = parseIsoToCalendar(todayIso)
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH)
        val (curWeek, curWeekYear) = isoWeekOf(todayIso)

        fun agg(predicate: (FinancialTransaction) -> Boolean): Triple<Long, Long, Int> {
            var m = 0L
            var k = 0L
            var c = 0
            for (t in transactions) {
                if (predicate(t)) {
                    m += t.masukAmount
                    k += t.keluarAmount
                    c++
                }
            }
            return Triple(m, k, c)
        }

        val rToday = agg { it.tanggal == todayIso }
        val rWeek = agg {
            val (w, wy) = isoWeekOf(it.tanggal)
            w == curWeek && wy == curWeekYear
        }
        val rMonth = agg {
            val cal = parseIsoToCalendar(it.tanggal)
            cal.get(Calendar.YEAR) == curYear && cal.get(Calendar.MONTH) == curMonth
        }
        val rYear = agg { parseIsoToCalendar(it.tanggal).get(Calendar.YEAR) == curYear }
        val rAll = agg { true }

        val curMonthName = FinancialConstants.BULAN_INDONESIA.getOrElse(curMonth) { "" }
        return listOf(
            PeriodSummaryRow("Hari ini (${formatTanggalIndo(todayIso)})", rToday.first, rToday.second, rToday.first - rToday.second, rToday.third),
            PeriodSummaryRow("Minggu ini (minggu ke-$curWeek)", rWeek.first, rWeek.second, rWeek.first - rWeek.second, rWeek.third),
            PeriodSummaryRow("Bulan ini ($curMonthName $curYear)", rMonth.first, rMonth.second, rMonth.first - rMonth.second, rMonth.third),
            PeriodSummaryRow("Tahun ini ($curYear)", rYear.first, rYear.second, rYear.first - rYear.second, rYear.third),
            PeriodSummaryRow("Seluruh periode", rAll.first, rAll.second, rAll.first - rAll.second, rAll.third)
        )
    }

    fun computeLast6MonthsChart(
        transactions: List<FinancialTransaction>,
        todayIso: String = todayIso()
    ): List<MonthlyChartPoint> {
        val base = parseIsoToCalendar(todayIso)
        val result = mutableListOf<MonthlyChartPoint>()
        for (offset in 5 downTo 0) {
            val cal = (base.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -offset)
            }
            val targetYear = cal.get(Calendar.YEAR)
            val targetMonth = cal.get(Calendar.MONTH)
            var m = 0L
            var k = 0L
            for (t in transactions) {
                val tc = parseIsoToCalendar(t.tanggal)
                if (tc.get(Calendar.YEAR) == targetYear && tc.get(Calendar.MONTH) == targetMonth) {
                    m += t.masukAmount
                    k += t.keluarAmount
                }
            }
            val mShort = FinancialConstants.BULAN_INDONESIA[targetMonth].take(3)
            val yShort = (targetYear % 100).toString().padStart(2, '0')
            result.add(MonthlyChartPoint("$mShort $yShort", m, k))
        }
        return result
    }

    fun resolveKelompok(
        categories: List<CategoryItem>,
        jenis: String,
        kategoriNama: String
    ): String {
        val found = categories.firstOrNull { it.jenis == jenis && it.nama == kategoriNama }
        if (found != null) return found.kelompok
        val def = if (jenis == "Masuk") {
            FinancialConstants.DEFAULT_KATEGORI_MASUK.firstOrNull { it.first == kategoriNama }?.second
        } else {
            FinancialConstants.DEFAULT_KATEGORI_KELUAR.firstOrNull { it.first == kategoriNama }?.second
        }
        return def ?: if (jenis == "Masuk") "Pendapatan Usaha" else "Biaya Operasional"
    }

    fun computeProfitLoss(
        transactions: List<FinancialTransaction>,
        categories: List<CategoryItem>,
        startIso: String,
        endIso: String
    ): ProfitLossReport {
        var pendUsaha = 0L
        var pendLain = 0L
        var hpp = 0L
        var biaya = 0L
        var bukanPend = 0L
        var bukanBiaya = 0L
        var count = 0
        val rincPend = linkedMapOf<String, Long>()
        val rincHpp = linkedMapOf<String, Long>()
        val rincBiaya = linkedMapOf<String, Long>()

        for (t in transactions) {
            if (t.tanggal < startIso || t.tanggal > endIso) continue
            val kel = resolveKelompok(categories, t.jenis, t.kategori)
            val n = t.nominal
            count++
            if (t.jenis == "Masuk") {
                when (kel) {
                    "Pendapatan Usaha" -> {
                        pendUsaha += n
                        rincPend[t.kategori] = (rincPend[t.kategori] ?: 0L) + n
                    }
                    "Pendapatan Lain" -> {
                        pendLain += n
                        rincPend[t.kategori] = (rincPend[t.kategori] ?: 0L) + n
                    }
                    else -> bukanPend += n
                }
            } else {
                when (kel) {
                    "HPP (Harga Pokok)" -> {
                        hpp += n
                        rincHpp[t.kategori] = (rincHpp[t.kategori] ?: 0L) + n
                    }
                    "Biaya Operasional" -> {
                        biaya += n
                        rincBiaya[t.kategori] = (rincBiaya[t.kategori] ?: 0L) + n
                    }
                    else -> bukanBiaya += n
                }
            }
        }
        val totalPend = pendUsaha + pendLain
        val kotor = pendUsaha - hpp
        val bersih = totalPend - hpp - biaya
        return ProfitLossReport(
            pendapatanUsaha = pendUsaha,
            pendapatanLain = pendLain,
            totalPendapatan = totalPend,
            hpp = hpp,
            labaKotor = kotor,
            biayaOperasional = biaya,
            labaBersih = bersih,
            bukanPendapatan = bukanPend,
            bukanBiaya = bukanBiaya,
            marginKotor = if (pendUsaha > 0L) kotor.toDouble() / pendUsaha else 0.0,
            marginBersih = if (totalPend > 0L) bersih.toDouble() / totalPend else 0.0,
            rincianPendapatan = rincPend.entries.sortedByDescending { it.value }.map { it.key to it.value },
            rincianHpp = rincHpp.entries.sortedByDescending { it.value }.map { it.key to it.value },
            rincianBiaya = rincBiaya.entries.sortedByDescending { it.value }.map { it.key to it.value },
            transactionCount = count
        )
    }

    fun computeMonthlyProfitLoss(
        transactions: List<FinancialTransaction>,
        categories: List<CategoryItem>,
        year: Int
    ): List<MonthlyProfitLossRow> {
        return (0 until 12).map { monthIdx ->
            val month1 = monthIdx + 1
            val daysInMonth = Calendar.getInstance().apply {
                clear()
                set(year, monthIdx, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
            val startIso = "%04d-%02d-01".format(year, month1)
            val endIso = "%04d-%02d-%02d".format(year, month1, daysInMonth)
            val lr = computeProfitLoss(transactions, categories, startIso, endIso)
            MonthlyProfitLossRow(
                monthIndex = monthIdx,
                monthName = FinancialConstants.BULAN_INDONESIA[monthIdx],
                pendapatan = lr.totalPendapatan,
                hpp = lr.hpp,
                labaKotor = lr.labaKotor,
                biayaOperasional = lr.biayaOperasional,
                labaBersih = lr.labaBersih,
                marginBersih = lr.marginBersih
            )
        }
    }

    fun computeDailyReport(
        transactions: List<FinancialTransaction>,
        notes: Map<String, PeriodNote>,
        saldoAwal: Long,
        month1Based: Int,
        year: Int,
        showAllDays: Boolean
    ): List<DailyReportRow> {
        val sorted = sortChronological(transactions)
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1Based - 1, 1)
        }
        val daysCount = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val startIso = "%04d-%02d-01".format(year, month1Based)
        var kum = saldoAwal
        for (t in sorted) {
            if (t.tanggal < startIso) {
                kum += t.masukAmount - t.keluarAmount
            }
        }
        val out = mutableListOf<DailyReportRow>()
        for (day in 1..daysCount) {
            val iso = "%04d-%02d-%02d".format(year, month1Based, day)
            var m = 0L
            var k = 0L
            var c = 0
            for (t in sorted) {
                if (t.tanggal == iso) {
                    m += t.masukAmount
                    k += t.keluarAmount
                    c++
                }
            }
            kum += m - k
            if (showAllDays || c > 0) {
                val noteKey = "h_$iso"
                out.add(
                    DailyReportRow(
                        isoDate = iso,
                        formattedDate = formatTanggalIndo(iso),
                        dayName = namaHari(iso),
                        masuk = m,
                        keluar = k,
                        selisih = m - k,
                        saldoKumulatif = kum,
                        count = c,
                        note = notes[noteKey]?.content.orEmpty()
                    )
                )
            }
        }
        return out
    }

    fun computeWeeklyReport(
        transactions: List<FinancialTransaction>,
        notes: Map<String, PeriodNote>,
        year: Int,
        showAllWeeks: Boolean
    ): List<WeeklyReportRow> {
        val map = mutableMapOf<Int, Triple<Long, Long, Int>>()
        for (t in transactions) {
            val (w, wy) = isoWeekOf(t.tanggal)
            if (wy != year) continue
            val prev = map[w] ?: Triple(0L, 0L, 0)
            map[w] = Triple(prev.first + t.masukAmount, prev.second + t.keluarAmount, prev.third + 1)
        }
        val out = mutableListOf<WeeklyReportRow>()
        for (w in 1..53) {
            val startCal = mondayOfIsoWeek(year, w)
            val endCal = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
            if (startCal.get(Calendar.YEAR) > year || endCal.get(Calendar.YEAR) < year) continue
            val (m, k, c) = map[w] ?: Triple(0L, 0L, 0)
            if (showAllWeeks || c > 0) {
                val noteKey = "m_${year}_$w"
                out.add(
                    WeeklyReportRow(
                        week = w,
                        startIso = calendarToIso(startCal),
                        endIso = calendarToIso(endCal),
                        masuk = m,
                        keluar = k,
                        selisih = m - k,
                        count = c,
                        note = notes[noteKey]?.content.orEmpty()
                    )
                )
            }
        }
        return out
    }

    fun computeMonthlyReport(
        transactions: List<FinancialTransaction>,
        notes: Map<String, PeriodNote>,
        saldoAwal: Long,
        year: Int
    ): List<MonthlyReportRow> {
        val sorted = sortChronological(transactions)
        var kum = saldoAwal
        for (t in sorted) {
            if (parseIsoToCalendar(t.tanggal).get(Calendar.YEAR) < year) {
                kum += t.masukAmount - t.keluarAmount
            }
        }
        val raw = mutableListOf<MonthlyReportRow>()
        var totM = 0L
        var totK = 0L
        for (b in 0 until 12) {
            var m = 0L
            var k = 0L
            var c = 0
            for (t in sorted) {
                val tc = parseIsoToCalendar(t.tanggal)
                if (tc.get(Calendar.YEAR) == year && tc.get(Calendar.MONTH) == b) {
                    m += t.masukAmount
                    k += t.keluarAmount
                    c++
                }
            }
            kum += m - k
            totM += m
            totK += k
            val noteKey = "b_${year}_$b"
            raw.add(
                MonthlyReportRow(
                    monthIndex = b,
                    monthName = FinancialConstants.BULAN_INDONESIA[b],
                    masuk = m,
                    keluar = k,
                    selisih = m - k,
                    saldoKumulatif = kum,
                    count = c,
                    pctMasuk = 0.0,
                    pctKeluar = 0.0,
                    note = notes[noteKey]?.content.orEmpty()
                )
            )
        }
        return raw.map {
            it.copy(
                pctMasuk = if (totM > 0L) it.masuk.toDouble() / totM else 0.0,
                pctKeluar = if (totK > 0L) it.keluar.toDouble() / totK else 0.0
            )
        }
    }

    fun computeAnnualReport(
        transactions: List<FinancialTransaction>,
        categories: List<CategoryItem>,
        notes: Map<String, PeriodNote>,
        saldoAwal: Long
    ): List<AnnualReportRow> {
        val sorted = sortChronological(transactions)
        val years = sorted.map { parseIsoToCalendar(it.tanggal).get(Calendar.YEAR) }
            .distinct()
            .sorted()
            .ifEmpty { listOf(currentYear()) }

        var kum = saldoAwal
        var prevMasuk: Long? = null
        val out = mutableListOf<AnnualReportRow>()
        for (yr in years) {
            var m = 0L
            var k = 0L
            var c = 0
            for (t in sorted) {
                if (parseIsoToCalendar(t.tanggal).get(Calendar.YEAR) == yr) {
                    m += t.masukAmount
                    k += t.keluarAmount
                    c++
                }
            }
            kum += m - k
            val lr = computeProfitLoss(sorted, categories, "$yr-01-01", "$yr-12-31")
            val growth = if (prevMasuk == null || prevMasuk == 0L) null else (m - prevMasuk).toDouble() / prevMasuk
            prevMasuk = m
            out.add(
                AnnualReportRow(
                    year = yr,
                    masuk = m,
                    keluar = k,
                    selisih = m - k,
                    saldoAkhir = kum,
                    labaBersih = lr.labaBersih,
                    count = c,
                    growth = growth,
                    note = notes["y_$yr"]?.content.orEmpty()
                )
            )
        }
        return out
    }

    fun computeCategorySummary(
        transactions: List<FinancialTransaction>,
        categories: List<CategoryItem>,
        yearFilter: Int?
    ): List<CategorySummaryRow> {
        val map = linkedMapOf<String, CategorySummaryRow>()
        for (t in transactions) {
            if (yearFilter != null && parseIsoToCalendar(t.tanggal).get(Calendar.YEAR) != yearFilter) continue
            val kat = t.kategori.ifBlank { "(tanpa kategori)" }
            val existing = map[kat]
            val m = (existing?.masuk ?: 0L) + t.masukAmount
            val k = (existing?.keluar ?: 0L) + t.keluarAmount
            val c = (existing?.count ?: 0) + 1
            map[kat] = CategorySummaryRow(
                kategori = kat,
                kelompok = resolveKelompok(categories, t.jenis, kat),
                masuk = m,
                keluar = k,
                selisih = m - k,
                count = c
            )
        }
        return map.values.sortedByDescending { it.masuk + it.keluar }
    }

    fun enrichDebts(
        debts: List<DebtReceivable>,
        payments: List<DebtPayment>,
        todayIso: String = todayIso()
    ): Pair<List<DebtWithStatus>, DebtSummary> {
        val groupedPayments = payments.groupBy { it.debtId }
        var totalPiutangSisa = 0L
        var totalHutangSisa = 0L
        var activePiutang = 0
        var activeHutang = 0
        var perluTindak = 0
        var terlambat = 0

        val enriched = debts.map { debt ->
            val pList = groupedPayments[debt.id].orEmpty().sortedBy { it.tanggal }
            val paid = pList.sumOf { it.nominal }
            val sisa = (debt.nominal - paid).coerceAtLeast(0L)
            val pct = if (debt.nominal > 0L) ((paid * 100.0 / debt.nominal).roundToInt()).coerceIn(0, 100) else 0
            val dueDiff = if (!debt.tempo.isNullOrBlank()) daysBetween(todayIso, debt.tempo) else null
            val status = when {
                sisa <= 0L -> DebtStatus.LUNAS
                dueDiff != null && dueDiff > 0 -> DebtStatus.TERLAMBAT
                dueDiff != null && dueDiff >= -7 -> DebtStatus.SEGERA
                else -> DebtStatus.BELUM_LUNAS
            }
            if (debt.tipe == "Piutang") {
                totalPiutangSisa += sisa
                if (sisa > 0L) activePiutang++
            } else {
                totalHutangSisa += sisa
                if (sisa > 0L) activeHutang++
            }
            if (status == DebtStatus.TERLAMBAT || status == DebtStatus.SEGERA) perluTindak++
            if (status == DebtStatus.TERLAMBAT) terlambat++
            DebtWithStatus(
                debt = debt,
                payments = pList,
                sudahBayar = paid,
                sisa = sisa,
                progressPercent = pct,
                status = status,
                dueDaysDiff = dueDiff
            )
        }.sortedWith(
            compareBy<DebtWithStatus> { if (it.status == DebtStatus.LUNAS) 1 else 0 }
                .thenBy { it.debt.tempo?.ifBlank { "9999-12-31" } ?: "9999-12-31" }
        )

        val summary = DebtSummary(
            totalPiutangSisa = totalPiutangSisa,
            totalHutangSisa = totalHutangSisa,
            activePiutangCount = activePiutang,
            activeHutangCount = activeHutang,
            perluTindakCount = perluTindak,
            terlambatCount = terlambat
        )
        return enriched to summary
    }

    fun calculateBepMonthly(report: ProfitLossReport, periodMonths: Double): Long {
        if (report.marginKotor <= 0.0) return 0L
        val safeMonths = periodMonths.coerceAtLeast(1.0)
        return ((report.biayaOperasional / safeMonths) / report.marginKotor).roundToLong()
    }
}
