package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.BusinessSettings
import com.example.data.model.CategoryItem
import com.example.data.model.DebtPayment
import com.example.data.model.DebtReceivable
import com.example.data.model.FinancialConstants
import com.example.data.model.FinancialTransaction
import com.example.data.model.PeriodNote
import com.example.data.remote.FinancialRepository
import com.example.domain.AnnualReportRow
import com.example.domain.CashTotals
import com.example.domain.CategorySummaryRow
import com.example.domain.DailyReportRow
import com.example.domain.DebtSummary
import com.example.domain.DebtWithStatus
import com.example.domain.FinancialCalculator
import com.example.domain.MonthlyChartPoint
import com.example.domain.MonthlyProfitLossRow
import com.example.domain.MonthlyReportRow
import com.example.domain.PeriodSummaryRow
import com.example.domain.ProfitLossReport
import com.example.domain.TransactionWithBalance
import com.example.domain.WeeklyReportRow
import com.example.export.ExportSnapshot
import com.example.export.ReportExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProfitLossPeriodMode {
    BULAN, TAHUN, RENTANG
}

data class FilterState(
    val trxQuery: String = "",
    val trxJenis: String = "",
    val trxFromIso: String = "",
    val trxToIso: String = "",
    val trxOleh: String = "",
    val lrMode: ProfitLossPeriodMode = ProfitLossPeriodMode.TAHUN,
    val lrMonth: Int = FinancialCalculator.currentMonth1Based(),
    val lrYear: Int = FinancialCalculator.currentYear(),
    val lrFromIso: String = "${FinancialCalculator.currentYear()}-01-01",
    val lrToIso: String = FinancialCalculator.todayIso(),
    val hpQuery: String = "",
    val hpJenis: String = "",
    val hpStatus: String = "",
    val harianMonth: Int = FinancialCalculator.currentMonth1Based(),
    val harianYear: Int = FinancialCalculator.currentYear(),
    val harianShowAll: Boolean = false,
    val mingguanYear: Int = FinancialCalculator.currentYear(),
    val mingguanShowAll: Boolean = false,
    val bulananYear: Int = FinancialCalculator.currentYear()
)

sealed interface WorkspaceState {
    data object Loading : WorkspaceState
    data class Ready(
        val settings: BusinessSettings,
        val rawTransactions: List<FinancialTransaction>,
        val filteredTransactions: List<TransactionWithBalance>,
        val filteredMasukTotal: Long,
        val filteredKeluarTotal: Long,
        val cashTotals: CashTotals,
        val periodSummaryRows: List<PeriodSummaryRow>,
        val last6MonthsChart: List<MonthlyChartPoint>,
        val topExpenses: List<CategorySummaryRow>,
        val currentYearNetProfit: ProfitLossReport,
        val profitLossReport: ProfitLossReport,
        val profitLossLabel: String,
        val profitLossStartIso: String,
        val profitLossEndIso: String,
        val profitLossBepMonthly: Long,
        val monthlyProfitLoss: List<MonthlyProfitLossRow>,
        val debtsAll: List<DebtWithStatus>,
        val debtsFiltered: List<DebtWithStatus>,
        val debtSummary: DebtSummary,
        val dailyRows: List<DailyReportRow>,
        val weeklyRows: List<WeeklyReportRow>,
        val monthlyRows: List<MonthlyReportRow>,
        val annualRows: List<AnnualReportRow>,
        val categorySummaryRows: List<CategorySummaryRow>,
        val categoriesIn: List<CategoryItem>,
        val categoriesOut: List<CategoryItem>,
        val periodNotes: Map<String, PeriodNote>,
        val activityLogs: List<ActivityLog>,
        val filters: FilterState,
        val isBusy: Boolean
    ) : WorkspaceState
    data class Error(val message: String) : WorkspaceState
}

private data class CoreStreamsData(
    val settings: BusinessSettings,
    val transactions: List<FinancialTransaction>,
    val debts: List<DebtReceivable>,
    val payments: List<DebtPayment>,
    val categories: List<CategoryItem>,
    val periodNotes: Map<String, PeriodNote>,
    val logs: List<ActivityLog>
)

class FinancialViewModel(
    private val repository: FinancialRepository,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _filters = MutableStateFlow(FilterState())
    private val _isBusy = MutableStateFlow(false)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialWorkspace(currentUserId, userDisplayName)
                .onFailure { e -> _events.tryEmit("Gagal menyiapkan ruang kerja: ${e.localizedMessage}") }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<Result<T>> =
        this.map { Result.success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(Result.failure(rootError))
            }

    private val combinedCoreFlow: Flow<Result<CoreStreamsData>> = combine(
        repository.observeSettings(currentUserId).unwrapFirestoreErrors("settings"),
        repository.observeTransactions(currentUserId).unwrapFirestoreErrors("transactions"),
        repository.observeDebts(currentUserId).unwrapFirestoreErrors("debts"),
        repository.observeDebtPayments(currentUserId).unwrapFirestoreErrors("debt_payments"),
        repository.observeCategories(currentUserId).unwrapFirestoreErrors("categories"),
        repository.observePeriodNotes(currentUserId).unwrapFirestoreErrors("period_notes"),
        repository.observeActivityLogs(currentUserId).unwrapFirestoreErrors("activity_logs")
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val sRes = array[0] as Result<BusinessSettings>
        @Suppress("UNCHECKED_CAST")
        val tRes = array[1] as Result<List<FinancialTransaction>>
        @Suppress("UNCHECKED_CAST")
        val dRes = array[2] as Result<List<DebtReceivable>>
        @Suppress("UNCHECKED_CAST")
        val pRes = array[3] as Result<List<DebtPayment>>
        @Suppress("UNCHECKED_CAST")
        val cRes = array[4] as Result<List<CategoryItem>>
        @Suppress("UNCHECKED_CAST")
        val nRes = array[5] as Result<Map<String, PeriodNote>>
        @Suppress("UNCHECKED_CAST")
        val lRes = array[6] as Result<List<ActivityLog>>

        val firstFailure = listOf(sRes, tRes, dRes, pRes, cRes, nRes, lRes).firstOrNull { it.isFailure }
        if (firstFailure != null) {
            Result.failure(firstFailure.exceptionOrNull() ?: IllegalStateException("Gagal memuat data"))
        } else {
            Result.success(
                CoreStreamsData(
                    settings = sRes.getOrThrow(),
                    transactions = tRes.getOrThrow(),
                    debts = dRes.getOrThrow(),
                    payments = pRes.getOrThrow(),
                    categories = cRes.getOrThrow(),
                    periodNotes = nRes.getOrThrow(),
                    logs = lRes.getOrThrow()
                )
            )
        }
    }

    val uiState: StateFlow<WorkspaceState> = combine(
        combinedCoreFlow,
        _filters,
        _isBusy
    ) { coreRes, filters, busy ->
        coreRes.fold(
            onFailure = { err ->
                WorkspaceState.Error(err.localizedMessage ?: "Gagal terhubung ke cloud database.")
            },
            onSuccess = { core ->
                buildReadyState(core, filters, busy)
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WorkspaceState.Loading
    )

    private fun buildReadyState(
        core: CoreStreamsData,
        filters: FilterState,
        busy: Boolean
    ): WorkspaceState.Ready {
        val sorted = FinancialCalculator.sortChronological(core.transactions)
        val withBalance = FinancialCalculator.withRunningBalance(sorted, core.settings.saldoAwal)
        val q = filters.trxQuery.trim().lowercase()
        val filteredTrx = withBalance.filter { row ->
            val t = row.transaction
            val matchJenis = filters.trxJenis.isBlank() || t.jenis == filters.trxJenis
            val matchFrom = filters.trxFromIso.isBlank() || t.tanggal >= filters.trxFromIso
            val matchTo = filters.trxToIso.isBlank() || t.tanggal <= filters.trxToIso
            val matchOleh = filters.trxOleh.isBlank() || t.oleh == filters.trxOleh
            val matchQ = q.isEmpty() ||
                t.keterangan.lowercase().contains(q) ||
                t.kategori.lowercase().contains(q) ||
                t.metode.lowercase().contains(q)
            matchJenis && matchFrom && matchTo && matchOleh && matchQ
        }
        val filteredMasuk = filteredTrx.sumOf { it.transaction.masukAmount }
        val filteredKeluar = filteredTrx.sumOf { it.transaction.keluarAmount }

        val cashTotals = FinancialCalculator.computeTotals(sorted, core.settings.saldoAwal)
        val periodSummary = FinancialCalculator.computePeriodSummaryRows(sorted)
        val chart6 = FinancialCalculator.computeLast6MonthsChart(sorted)
        val topExpenses = FinancialCalculator.computeCategorySummary(sorted, core.categories, null)
            .filter { it.keluar > 0L }
            .sortedByDescending { it.keluar }
            .take(5)

        val thisYear = FinancialCalculator.currentYear()
        val currentYearProfit = FinancialCalculator.computeProfitLoss(
            sorted, core.categories, "$thisYear-01-01", "$thisYear-12-31"
        )

        val (lrStart, lrEnd, lrLabel, lrMonths) = resolveProfitLossWindow(filters)
        val lrReport = FinancialCalculator.computeProfitLoss(sorted, core.categories, lrStart, lrEnd)
        val lrBep = FinancialCalculator.calculateBepMonthly(lrReport, lrMonths)
        val monthlyLr = FinancialCalculator.computeMonthlyProfitLoss(sorted, core.categories, filters.lrYear)

        val (debtsEnriched, debtSummary) = FinancialCalculator.enrichDebts(core.debts, core.payments)
        val hpQ = filters.hpQuery.trim().lowercase()
        val debtsFiltered = debtsEnriched.filter { item ->
            val matchJenis = filters.hpJenis.isBlank() || item.debt.tipe == filters.hpJenis
            val matchStatus = when (filters.hpStatus) {
                "Lunas" -> item.status.label == "Lunas"
                "Belum Lunas" -> item.status.label != "Lunas"
                "Terlambat" -> item.status.label == "Terlambat"
                else -> true
            }
            val matchQ = hpQ.isEmpty() ||
                item.debt.pihak.lowercase().contains(hpQ) ||
                item.debt.keterangan.lowercase().contains(hpQ)
            matchJenis && matchStatus && matchQ
        }

        val dailyRows = FinancialCalculator.computeDailyReport(
            sorted, core.periodNotes, core.settings.saldoAwal,
            filters.harianMonth, filters.harianYear, filters.harianShowAll
        )
        val weeklyRows = FinancialCalculator.computeWeeklyReport(
            sorted, core.periodNotes, filters.mingguanYear, filters.mingguanShowAll
        )
        val monthlyRows = FinancialCalculator.computeMonthlyReport(
            sorted, core.periodNotes, core.settings.saldoAwal, filters.bulananYear
        )
        val annualRows = FinancialCalculator.computeAnnualReport(
            sorted, core.categories, core.periodNotes, core.settings.saldoAwal
        )
        val catSummary = FinancialCalculator.computeCategorySummary(
            sorted, core.categories, filters.bulananYear
        )

        val catsIn = core.categories.filter { it.jenis == "Masuk" }
        val catsOut = core.categories.filter { it.jenis == "Keluar" }

        return WorkspaceState.Ready(
            settings = core.settings,
            rawTransactions = sorted,
            filteredTransactions = filteredTrx,
            filteredMasukTotal = filteredMasuk,
            filteredKeluarTotal = filteredKeluar,
            cashTotals = cashTotals,
            periodSummaryRows = periodSummary,
            last6MonthsChart = chart6,
            topExpenses = topExpenses,
            currentYearNetProfit = currentYearProfit,
            profitLossReport = lrReport,
            profitLossLabel = lrLabel,
            profitLossStartIso = lrStart,
            profitLossEndIso = lrEnd,
            profitLossBepMonthly = lrBep,
            monthlyProfitLoss = monthlyLr,
            debtsAll = debtsEnriched,
            debtsFiltered = debtsFiltered,
            debtSummary = debtSummary,
            dailyRows = dailyRows,
            weeklyRows = weeklyRows,
            monthlyRows = monthlyRows,
            annualRows = annualRows,
            categorySummaryRows = catSummary,
            categoriesIn = catsIn,
            categoriesOut = catsOut,
            periodNotes = core.periodNotes,
            activityLogs = core.logs,
            filters = filters,
            isBusy = busy
        )
    }

    private data class PeriodWindow(val d1: String, val d2: String, val label: String, val months: Double)

    private fun resolveProfitLossWindow(filters: FilterState): PeriodWindow {
        val yr = filters.lrYear
        return when (filters.lrMode) {
            ProfitLossPeriodMode.BULAN -> {
                val m = filters.lrMonth.coerceIn(1, 12)
                val cal = java.util.Calendar.getInstance().apply {
                    clear()
                    set(yr, m - 1, 1)
                }
                val lastDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                val d1 = "%04d-%02d-01".format(yr, m)
                val d2 = "%04d-%02d-%02d".format(yr, m, lastDay)
                val label = "${FinancialConstants.BULAN_INDONESIA[m - 1]} $yr"
                PeriodWindow(d1, d2, label, 1.0)
            }
            ProfitLossPeriodMode.RENTANG -> {
                var a = filters.lrFromIso.ifBlank { "$yr-01-01" }
                var z = filters.lrToIso.ifBlank { "$yr-12-31" }
                if (z < a) {
                    val tmp = a; a = z; z = tmp
                }
                val days = FinancialCalculator.daysBetween(z, a).coerceAtLeast(1)
                val months = (days / 30.4).coerceAtLeast(1.0)
                val label = "${FinancialCalculator.formatTanggalIndo(a)} s/d ${FinancialCalculator.formatTanggalIndo(z)}"
                PeriodWindow(a, z, label, months)
            }
            ProfitLossPeriodMode.TAHUN -> {
                PeriodWindow("$yr-01-01", "$yr-12-31", "Tahun $yr", 12.0)
            }
        }
    }

    fun updateFilters(transform: (FilterState) -> FilterState) {
        _filters.update(transform)
    }

    fun resetTransactionFilters() {
        _filters.update {
            it.copy(trxQuery = "", trxJenis = "", trxFromIso = "", trxToIso = "", trxOleh = "")
        }
    }

    private fun currentOperatorName(): String {
        val st = uiState.value
        return if (st is WorkspaceState.Ready) st.settings.operatorName.ifBlank { userDisplayName } else userDisplayName
    }

    fun saveSettings(namaUsaha: String, saldoAwal: Long, catatanUmum: String, operatorName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateSettings(currentUserId, namaUsaha, saldoAwal, catatanUmum, operatorName)
            _isBusy.value = false
            res.onSuccess { _events.tryEmit("Pengaturan disimpan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan pengaturan") }
        }
    }

    fun saveTransaction(
        editingId: String?,
        tanggal: String,
        jenis: String,
        kategori: String,
        keterangan: String,
        metode: String,
        nominal: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val actor = currentOperatorName()
            val res = if (editingId == null) {
                repository.addTransaction(currentUserId, tanggal, jenis, kategori, keterangan, metode, nominal, actor)
            } else {
                repository.updateTransaction(currentUserId, editingId, tanggal, jenis, kategori, keterangan, metode, nominal, actor)
            }
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (editingId == null) "Transaksi tersimpan" else "Transaksi diperbarui")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan transaksi")
            }
        }
    }

    fun deleteTransaction(tx: FinancialTransaction) {
        viewModelScope.launch {
            val res = repository.deleteTransaction(currentUserId, tx, currentOperatorName())
            res.onSuccess { _events.tryEmit("Transaksi dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus transaksi") }
        }
    }

    fun saveDebt(
        editingDebt: DebtWithStatus?,
        tipe: String,
        pihak: String,
        tanggal: String,
        tempo: String?,
        nominal: Long,
        keterangan: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val actor = currentOperatorName()
            val res = if (editingDebt == null) {
                repository.addDebt(currentUserId, tipe, pihak, tanggal, tempo, nominal, keterangan, actor)
            } else {
                repository.updateDebt(
                    currentUserId, editingDebt.debt.id, tipe, pihak, tanggal, tempo,
                    nominal, editingDebt.sudahBayar, keterangan, actor
                )
            }
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (editingDebt == null) "$tipe tersimpan" else "Data diperbarui")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan data")
            }
        }
    }

    fun deleteDebt(item: DebtWithStatus) {
        viewModelScope.launch {
            val res = repository.deleteDebt(currentUserId, item.debt, item.payments, currentOperatorName())
            res.onSuccess { _events.tryEmit("Data ${item.debt.tipe.lowercase()} dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus data") }
        }
    }

    fun recordDebtPayment(
        item: DebtWithStatus,
        tanggal: String,
        nominal: Long,
        catatan: String,
        recordInCashBook: Boolean,
        cashCategory: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addDebtPayment(
                currentUserId, item.debt, item.sisa, tanggal, nominal, catatan,
                recordInCashBook, cashCategory, currentOperatorName()
            )
            _isBusy.value = false
            res.onSuccess {
                val sisaBaru = (item.sisa - nominal).coerceAtLeast(0L)
                _events.tryEmit(
                    if (sisaBaru <= 0L) "${item.debt.tipe} ${item.debt.pihak} LUNAS!"
                    else "Pembayaran dicatat, sisa ${FinancialCalculator.formatRupiah(sisaBaru)}"
                )
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Gagal mencatat pembayaran")
            }
        }
    }

    fun deleteDebtPayment(payment: DebtPayment) {
        viewModelScope.launch {
            val res = repository.deleteDebtPayment(currentUserId, payment, currentOperatorName())
            res.onSuccess { _events.tryEmit("Catatan pembayaran dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus pembayaran") }
        }
    }

    fun addCategory(nama: String, jenis: String) {
        val ready = uiState.value as? WorkspaceState.Ready ?: return
        val existing = (if (jenis == "Masuk") ready.categoriesIn else ready.categoriesOut)
        if (existing.any { it.nama.equals(nama.trim(), ignoreCase = true) }) {
            _events.tryEmit("Kategori sudah ada")
            return
        }
        val defaultKel = if (jenis == "Masuk") "Pendapatan Usaha" else "Biaya Operasional"
        val nextOrder = (ready.categoriesIn.size + ready.categoriesOut.size).toLong()
        viewModelScope.launch {
            val res = repository.addCategory(currentUserId, nama, jenis, defaultKel, nextOrder, currentOperatorName())
            res.onSuccess { _events.tryEmit("Kategori ditambahkan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menambah kategori") }
        }
    }

    fun updateCategoryGroup(category: CategoryItem, newKelompok: String) {
        viewModelScope.launch {
            val res = repository.updateCategoryGroup(currentUserId, category, newKelompok, currentOperatorName())
            res.onSuccess { _events.tryEmit("Kelompok laba rugi diperbarui") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mengubah kelompok") }
        }
    }

    fun deleteCategory(category: CategoryItem) {
        viewModelScope.launch {
            val res = repository.deleteCategory(currentUserId, category, currentOperatorName())
            res.onSuccess { _events.tryEmit("Kategori dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus kategori") }
        }
    }

    fun savePeriodNote(noteKey: String, content: String) {
        viewModelScope.launch {
            repository.savePeriodNote(currentUserId, noteKey, content)
                .onSuccess { _events.tryEmit("Catatan disimpan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan catatan") }
        }
    }

    fun loadSampleData() {
        val ready = uiState.value as? WorkspaceState.Ready ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.loadSampleData(currentUserId, ready.settings, currentOperatorName())
            _isBusy.value = false
            res.onSuccess { _events.tryEmit("Data contoh dimuat (14 transaksi + 5 hutang/piutang)") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memuat data contoh") }
        }
    }

    fun importCsvText(csvText: String) {
        viewModelScope.launch {
            val parsed = ReportExporter.parseTransactionsCsv(csvText)
            if (parsed.isEmpty()) {
                _events.tryEmit("Tidak ada baris transaksi CSV yang valid ditemukan")
                return@launch
            }
            _isBusy.value = true
            val res = repository.importTransactions(currentUserId, parsed, currentOperatorName())
            _isBusy.value = false
            res.onSuccess { count -> _events.tryEmit("$count transaksi berhasil diimpor dari CSV") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mengimpor CSV") }
        }
    }

    fun importBackupJsonText(jsonText: String) {
        viewModelScope.launch {
            try {
                val parsed = ReportExporter.parseBackupJsonTransactions(jsonText)
                if (parsed.isEmpty()) {
                    _events.tryEmit("File JSON tidak berisi transaksi yang valid")
                    return@launch
                }
                _isBusy.value = true
                val res = repository.importTransactions(currentUserId, parsed, currentOperatorName())
                _isBusy.value = false
                res.onSuccess { count -> _events.tryEmit("$count transaksi digabungkan dari file JSON") }
                    .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menggabungkan JSON") }
            } catch (e: Exception) {
                _isBusy.value = false
                _events.tryEmit("Format file JSON tidak valid")
            }
        }
    }

    fun clearAllFinancialData() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.clearAllFinancialData(currentUserId, currentOperatorName())
            _isBusy.value = false
            res.onSuccess { _events.tryEmit("Semua data transaksi & hutang-piutang dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus data") }
        }
    }

    private fun buildExportSnapshot(): ExportSnapshot? {
        val ready = uiState.value as? WorkspaceState.Ready ?: return null
        return ExportSnapshot(
            settings = ready.settings,
            transactions = ready.rawTransactions,
            debts = ready.debtsAll,
            categories = ready.categoriesIn + ready.categoriesOut,
            periodNotes = ready.periodNotes,
            selectedMonth = ready.filters.harianMonth,
            selectedYear = ready.filters.bulananYear,
            profitLossStartIso = ready.profitLossStartIso,
            profitLossEndIso = ready.profitLossEndIso,
            profitLossLabel = ready.profitLossLabel
        )
    }

    fun exportExcel(context: Context) {
        val snap = buildExportSnapshot() ?: return
        viewModelScope.launch {
            try {
                val file = ReportExporter.exportExcelXlsx(context, snap)
                ReportExporter.shareFile(
                    context,
                    file,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Bagikan Laporan Excel (.xlsx)"
                )
            } catch (e: Exception) {
                _events.tryEmit("Gagal membuat Excel: ${e.localizedMessage}")
            }
        }
    }

    fun exportCsv(context: Context, mode: String) {
        val snap = buildExportSnapshot() ?: return
        viewModelScope.launch {
            try {
                val file = ReportExporter.exportCsvReport(context, mode, snap)
                ReportExporter.shareFile(context, file, "text/csv", "Bagikan Laporan CSV")
            } catch (e: Exception) {
                _events.tryEmit("Gagal membuat CSV: ${e.localizedMessage}")
            }
        }
    }

    fun exportPdf(context: Context) {
        val snap = buildExportSnapshot() ?: return
        viewModelScope.launch {
            try {
                val file = ReportExporter.exportPdfReport(context, snap)
                ReportExporter.shareFile(context, file, "application/pdf", "Bagikan / Cetak Laporan PDF")
            } catch (e: Exception) {
                _events.tryEmit("Gagal membuat PDF: ${e.localizedMessage}")
            }
        }
    }

    fun exportJsonBackup(context: Context) {
        val snap = buildExportSnapshot() ?: return
        viewModelScope.launch {
            try {
                val file = ReportExporter.exportBackupJson(context, snap)
                ReportExporter.shareFile(context, file, "application/json", "Bagikan Backup JSON")
            } catch (e: Exception) {
                _events.tryEmit("Gagal membuat Backup JSON: ${e.localizedMessage}")
            }
        }
    }

    private companion object {
        const val TAG = "FinancialVM"
    }
}
